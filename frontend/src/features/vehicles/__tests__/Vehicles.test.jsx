import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import VehicleList from '../pages/VehicleList';
import VehicleCreate from '../pages/VehicleCreate';
import VehicleDetails from '../pages/VehicleDetails';
import CustomerDetails from '../../customers/pages/CustomerDetails';
import { vehicleApi } from '../services/vehicleApi';
import { customerApi } from '../../customers/services/customerApi';
import { useAuth } from '../../../context/AuthContext';

vi.mock('../services/vehicleApi', () => ({
  vehicleApi: {
    listVehicles: vi.fn(),
    getVehicleById: vi.fn(),
    searchByNumber: vi.fn(),
    createVehicle: vi.fn(),
    updateVehicle: vi.fn(),
    getOwnershipHistory: vi.fn(),
    getVehicleTypes: vi.fn(),
  },
}));

vi.mock('../../customers/services/customerApi', () => ({
  customerApi: {
    listCustomers: vi.fn(),
    getCustomerById: vi.fn(),
    getCustomerVehicles: vi.fn(),
    updateCustomer: vi.fn(),
    updateCustomerStatus: vi.fn(),
  },
}));

vi.mock('../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const sampleVehicle = {
  id: 10,
  customerId: 1,
  customerName: 'Kasun Perera',
  customerType: 'individual',
  companyName: null,
  vehicleTypeId: 2,
  vehicleTypeName: 'Sedan / Car',
  vehicleTypeStatus: 'active',
  vehicleNumber: 'CAB-1234',
  vehicleNumberNormalized: 'CAB1234',
  makeModel: 'Toyota Corolla',
  brand: 'Toyota',
  model: 'Corolla',
  yearOfManufacture: '2021',
  color: 'White',
  chassisNumber: 'CHS-100',
  engineNumber: 'ENG-200',
  driverName: null,
  driverMobile: null,
  currentMileage: 45000,
  nextServiceMileage: 50000,
  notes: 'Clean condition',
};

describe('Vehicle Management & Customer Integration UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    vehicleApi.getVehicleTypes.mockResolvedValue([
      { id: 2, name: 'Sedan / Car', status: 'active' },
      { id: 3, name: 'SUV / 4x4', status: 'active' },
    ]);
    customerApi.listCustomers.mockResolvedValue({
      content: [
        { id: 1, customerName: 'Kasun Perera', phone: '0771234567', companyName: null },
      ],
    });
  });

  it('renders vehicle list and performs normalized plate lookup', async () => {
    const user = userEvent.setup();
    vehicleApi.listVehicles.mockResolvedValue({
      content: [sampleVehicle],
      page: { totalPages: 1, totalElements: 1 },
    });
    vehicleApi.searchByNumber.mockResolvedValue({
      exists: true,
      normalized: 'CAB1234',
      message: 'Existing Vehicle Found – Details Loaded',
      vehicle: sampleVehicle,
    });

    render(
      <MemoryRouter>
        <VehicleList />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('CAB-1234')).toBeInTheDocument();
    });
    expect(screen.getByText('Total: 1 vehicle')).toBeInTheDocument();

    await user.type(screen.getByLabelText('Lookup vehicle by registration number'), 'cab 1234');
    await user.click(screen.getByRole('button', { name: /Check Number/i }));

    await waitFor(() => {
      expect(vehicleApi.searchByNumber).toHaveBeenCalledWith('cab 1234');
    });
    expect(screen.getByText('Existing Vehicle Found – Details Loaded')).toBeInTheDocument();
  });

  it('validates vehicle form with Zod, registers vehicle, and surfaces 409 duplicate error', async () => {
    const user = userEvent.setup();
    vehicleApi.createVehicle
      .mockRejectedValueOnce({
        response: {
          status: 409,
          data: { message: "A vehicle with registration number 'CAB1234' is already registered." },
        },
      })
      .mockResolvedValueOnce({
        success: true,
        message: "Vehicle 'CAB-5678' registered successfully.",
        data: { ...sampleVehicle, id: 11, vehicleNumber: 'CAB-5678' },
      });

    render(
      <MemoryRouter initialEntries={['/vehicles/new']}>
        <Routes>
          <Route path="/vehicles/new" element={<VehicleCreate />} />
          <Route path="/vehicles/:id" element={<div>Vehicle Detail Route</div>} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Sedan / Car')).toBeInTheDocument();
    });

    // Submit empty -> Zod validation errors
    await user.click(screen.getByRole('button', { name: /Register Vehicle/i }));
    expect(screen.getByText('Please select a registered customer.')).toBeInTheDocument();
    expect(screen.getByText('Please select a vehicle type.')).toBeInTheDocument();
    expect(screen.getByText('Vehicle Registration Number is required.')).toBeInTheDocument();

    // Fill valid selections and test duplicate 409 handling
    await user.selectOptions(screen.getByLabelText(/Vehicle Owner/i), '1');
    await user.selectOptions(screen.getByLabelText(/Vehicle Type/i), '2');
    await user.type(screen.getByLabelText(/Registration Number/i), 'CAB-1234');
    await user.click(screen.getByRole('button', { name: /Register Vehicle/i }));

    expect(
      await screen.findByText("A vehicle with registration number 'CAB1234' is already registered.")
    ).toBeInTheDocument();

    // Change plate and succeed
    const plateInput = screen.getByLabelText(/Registration Number/i);
    await user.clear(plateInput);
    await user.type(plateInput, 'CAB-5678');
    await user.click(screen.getByRole('button', { name: /Register Vehicle/i }));

    await waitFor(() => {
      expect(vehicleApi.createVehicle).toHaveBeenLastCalledWith(
        expect.objectContaining({
          customerId: 1,
          vehicleTypeId: 2,
          vehicleNumber: 'CAB-5678',
          currentMileage: 0,
        })
      );
    });
    expect(await screen.findByText('Vehicle Detail Route')).toBeInTheDocument();
  });

  it('renders vehicle details and allows editing permitted fields', async () => {
    const user = userEvent.setup();
    vehicleApi.getVehicleById.mockResolvedValue(sampleVehicle);
    vehicleApi.updateVehicle.mockResolvedValue({
      success: true,
      message: 'Vehicle details updated successfully.',
      data: { ...sampleVehicle, currentMileage: 48000 },
    });

    render(
      <MemoryRouter initialEntries={['/vehicles/10']}>
        <Routes>
          <Route path="/vehicles/:id" element={<VehicleDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'CAB-1234' })).toBeInTheDocument();
    });
    expect(screen.getByText('45,000 km')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Edit Vehicle/i }));
    const mileageInput = screen.getByLabelText(/Current Mileage/i);
    await user.clear(mileageInput);
    await user.type(mileageInput, '48000');
    await user.click(screen.getByRole('button', { name: /Save Vehicle Changes/i }));

    await waitFor(() => {
      expect(vehicleApi.updateVehicle).toHaveBeenCalledWith(
        '10',
        expect.objectContaining({ currentMileage: 48000 })
      );
    });
    expect(await screen.findByText('48,000 km')).toBeInTheDocument();
  });

  it('displays linked vehicles on CustomerDetails page', async () => {
    customerApi.getCustomerById.mockResolvedValue({
      id: 1,
      customerName: 'Kasun Perera',
      phone: '0771234567',
      customerType: 'individual',
      status: 'active',
      smsConsent: true,
      vehicleCount: 1,
    });
    customerApi.getCustomerVehicles.mockResolvedValue([sampleVehicle]);

    render(
      <MemoryRouter initialEntries={['/customers/1']}>
        <Routes>
          <Route path="/customers/:id" element={<CustomerDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Registered Vehicles (1)')).toBeInTheDocument();
    });
    expect(screen.getByText('CAB-1234')).toBeInTheDocument();
    expect(screen.getByText('Sedan / Car')).toBeInTheDocument();
  });

  it('handles blank input, nonexistent plate, network error, and prevents duplicate lookups in VehicleSearch', async () => {
    const user = userEvent.setup();
    vehicleApi.listVehicles.mockResolvedValue({
      content: [],
      page: { totalPages: 0, totalElements: 0 },
    });
    vehicleApi.searchByNumber
      .mockResolvedValueOnce({
        exists: false,
        normalized: 'XYZ9999',
        message: 'New Vehicle – Ready for Registration',
        vehicle: null,
      })
      .mockRejectedValueOnce(new Error('Network Error'));

    render(
      <MemoryRouter>
        <VehicleList />
      </MemoryRouter>
    );

    const checkBtn = screen.getByRole('button', { name: /Check Number/i });

    // Blank lookup -> client validation, no API call
    await user.click(checkBtn);
    expect(screen.getByText('Please enter a vehicle registration number.')).toBeInTheDocument();
    expect(vehicleApi.searchByNumber).not.toHaveBeenCalled();

    // Nonexistent plate lookup -> shows Register link
    const lookupInput = screen.getByLabelText('Lookup vehicle by registration number');
    await user.type(lookupInput, 'xyz-9999');
    await user.click(checkBtn);

    await waitFor(() => {
      expect(vehicleApi.searchByNumber).toHaveBeenCalledTimes(1);
    });
    expect(screen.getByText('New Vehicle – Ready for Registration')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Register This Vehicle/i })).toBeInTheDocument();

    // Clicking Check Number again with identical input does NOT fire a duplicate request
    await user.click(checkBtn);
    expect(vehicleApi.searchByNumber).toHaveBeenCalledTimes(1);

    // Changing input and encountering network error displays friendly error message
    await user.clear(lookupInput);
    await user.type(lookupInput, 'NET-1111');
    await user.click(checkBtn);

    expect(
      await screen.findByText('Network error: unable to reach the server. Please check your connection.')
    ).toBeInTheDocument();
  });
});
