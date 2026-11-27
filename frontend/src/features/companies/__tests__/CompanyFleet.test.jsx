import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import CompanyDetails from '../pages/CompanyDetails';
import { companyApi } from '../services/companyApi';
import { vehicleApi } from '../../vehicles/services/vehicleApi';
import { useAuth } from '../../../context/AuthContext';

vi.mock('../services/companyApi', () => ({
  companyApi: {
    getCompanyById: vi.fn(),
    listCompanyVehicles: vi.fn(),
    registerCompanyVehicle: vi.fn(),
    updateCompany: vi.fn(),
    updateCreditAccount: vi.fn(),
    initializeCreditAccount: vi.fn(),
  },
}));

vi.mock('../../vehicles/services/vehicleApi', () => ({
  vehicleApi: {
    getVehicleTypes: vi.fn(),
    searchByNumber: vi.fn(),
  },
}));

vi.mock('../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const sampleCompany = {
  id: 20,
  companyName: 'Lanka Express Fleet',
  registrationNumber: 'PV-888',
  customerName: 'Saman Perera',
  phone: '0775556666',
  status: 'active',
  vehicleCount: 1,
  creditAccount: null,
};

const sampleFleetPage = {
  content: [
    {
      id: 101,
      customerId: 20,
      vehicleTypeId: 2,
      vehicleTypeName: 'Van / MPV',
      vehicleNumber: 'CAB-1234',
      vehicleNumberNormalized: 'CAB1234',
      brand: 'Toyota',
      model: 'Hiace',
      makeModel: 'Toyota Hiace',
      driverName: 'Kamal Driver',
      driverMobile: '0771112222',
      currentMileage: 85000,
    },
  ],
  page: { totalPages: 1, totalElements: 1 },
};

describe('Company Fleet Management UI (Section 4.4.2)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: false });
    companyApi.getCompanyById.mockResolvedValue(sampleCompany);
    companyApi.listCompanyVehicles.mockResolvedValue(sampleFleetPage);
    vehicleApi.getVehicleTypes.mockResolvedValue([
      { id: 2, name: 'Van / MPV', status: 'active' },
    ]);
  });

  it('renders company fleet table with driver info and hides credit section for staff', async () => {
    render(
      <MemoryRouter initialEntries={['/companies/20']}>
        <Routes>
          <Route path="/companies/:id" element={<CompanyDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('CAB-1234')).toBeInTheDocument();
    });
    expect(screen.getByText('Kamal Driver')).toBeInTheDocument();
    expect(screen.getByText('85,000 km')).toBeInTheDocument();
    expect(screen.queryByText('Credit Account Configuration')).not.toBeInTheDocument();
  });

  it('validates AddCompanyVehicleForm, detects existing owner warning, and handles 409/201', async () => {
    const user = userEvent.setup();
    vehicleApi.searchByNumber.mockResolvedValue({
      exists: true,
      normalized: 'OWNED1',
      vehicle: {
        id: 50,
        customerId: 99,
        vehicleNumber: 'OWNED-1',
        companyName: 'Other Fleet Corp',
      },
    });
    companyApi.registerCompanyVehicle
      .mockRejectedValueOnce({
        response: {
          status: 409,
          data: {
            message:
              "Vehicle 'OWNED1' is already registered to another owner. An authorized ownership transfer workflow is required.",
          },
        },
      })
      .mockResolvedValueOnce({
        success: true,
        message: "Vehicle 'NEW-777' added to company fleet.",
        data: { id: 102, vehicleNumber: 'NEW-777' },
      });

    render(
      <MemoryRouter initialEntries={['/companies/20']}>
        <Routes>
          <Route path="/companies/:id" element={<CompanyDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('CAB-1234')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Add Vehicle to Fleet/i }));

    // Empty submit -> Zod validation errors
    await user.click(screen.getByRole('button', { name: /^Add Vehicle to Fleet$/i }));
    expect(screen.getByText('Vehicle Registration Number is required.')).toBeInTheDocument();
    expect(screen.getByText('Please select a vehicle type.')).toBeInTheDocument();

    // Check existing plate belonging to another owner -> displays transfer warning
    const plateInput = screen.getByLabelText(/Registration Number/i);
    await user.type(plateInput, 'OWNED-1');
    await user.click(screen.getByRole('button', { name: /^Check$/i }));

    expect(await screen.findByText(/already belongs to/i)).toBeInTheDocument();
    expect(screen.getByText(/Other Fleet Corp/i)).toBeInTheDocument();

    // Submit anyway -> 409 conflict surfaced
    await user.selectOptions(screen.getByLabelText(/^Vehicle Type/i), '2');
    await user.click(screen.getByRole('button', { name: /^Add Vehicle to Fleet$/i }));
    expect(
      await screen.findByText(/authorized ownership transfer workflow is required/i)
    ).toBeInTheDocument();

    // Enter new plate -> 201 success and fleet refresh
    await user.clear(plateInput);
    await user.type(plateInput, 'NEW-777');
    await user.type(screen.getByLabelText(/Driver Name/i), 'Ruwan');
    await user.click(screen.getByRole('button', { name: /^Add Vehicle to Fleet$/i }));

    await waitFor(() => {
      expect(companyApi.registerCompanyVehicle).toHaveBeenLastCalledWith(
        20,
        expect.objectContaining({
          vehicleTypeId: 2,
          vehicleNumber: 'NEW-777',
          driverName: 'Ruwan',
        })
      );
    });
    expect(await screen.findByText("Vehicle 'NEW-777' added to company fleet.")).toBeInTheDocument();
  });
});
