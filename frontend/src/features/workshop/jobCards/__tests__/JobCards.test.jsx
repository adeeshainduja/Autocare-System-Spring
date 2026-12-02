import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import JobCardList from '../pages/JobCardList';
import JobCardCreate from '../pages/JobCardCreate';
import JobCardDetails from '../pages/JobCardDetails';
import { jobCardApi } from '../services/jobCardApi';
import { servicesApi } from '../../../masterData/services/servicesApi';
import { vehicleApi } from '../../../vehicles/services/vehicleApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../services/jobCardApi', () => ({
  jobCardApi: {
    listJobCards: vi.fn(),
    getJobCardById: vi.fn(),
    listBranchTechnicians: vi.fn(),
    getVehicleTypeCarpets: vi.fn(),
    createJobCard: vi.fn(),
    updateJobCard: vi.fn(),
    updateCarpets: vi.fn(),
    updateStatus: vi.fn(),
    cancelJobCard: vi.fn(),
    getServicePrice: vi.fn(),
    addServiceLine: vi.fn(),
    updateServiceLine: vi.fn(),
    removeServiceLine: vi.fn(),
  },
}));

vi.mock('../../../masterData/services/servicesApi', () => ({
  servicesApi: {
    listServices: vi.fn(),
  },
}));

vi.mock('../../../vehicles/services/vehicleApi', () => ({
  vehicleApi: {
    listVehicles: vi.fn(),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const sampleJob = {
  id: 21,
  jobNumber: 'JOB-202612-0001',
  branchId: 1,
  branchCode: 'MAIN',
  branchName: 'Main Branch',
  jobDate: '2026-12-02',
  customerId: 5,
  customerName: 'Nimal Perera',
  customerPhone: '0771234567',
  vehicleId: 8,
  vehicleNumber: 'CAA-1234',
  vehicleTypeId: 2,
  vehicleTypeName: 'Car',
  carpetsEnabled: true,
  currentMileage: 45000,
  nextServiceMileage: 50000,
  status: 'pending',
  assignedToId: 3,
  assignedToName: 'Kamal Tech',
  version: 0,
  serviceTotal: 0,
  productTotal: 0,
  grandTotal: 0,
  carpets: [{ id: 1, carpetCategoryId: 10, categoryName: 'Front Carpet', quantity: 2 }],
  services: [],
};

describe('Workshop Job Cards (Phase 6.1 & 6.2)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    jobCardApi.listBranchTechnicians.mockResolvedValue([
      { id: 3, name: 'Kamal Tech', role: 'staff' },
    ]);
    jobCardApi.getVehicleTypeCarpets.mockResolvedValue({
      enableCarpets: true,
      carpetCategories: [{ id: 10, name: 'Front Carpet' }],
    });
    servicesApi.listServices.mockResolvedValue({
      content: [{ id: 101, code: 'SRV-001', name: 'Full Wash', status: 'active' }],
    });
  });

  it('renders branch-scoped Job Card list with quick status tabs', async () => {
    jobCardApi.listJobCards.mockResolvedValue({
      content: [sampleJob],
      number: 0,
      totalPages: 1,
      totalElements: 1,
      allCount: 1,
      todayCount: 1,
      pendingCount: 1,
      inProgressCount: 0,
      completedCount: 0,
      previousPendingCount: 0,
    });

    render(
      <MemoryRouter>
        <JobCardList />
      </MemoryRouter>
    );

    expect(await screen.findByText('JOB-202612-0001')).toBeInTheDocument();
    expect(screen.getByText('CAA-1234')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Today \(1\)/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Pending \(1\)/i })).toBeInTheDocument();
  });

  it('validates mileage and submits vehicle intake with carpet snapshots', async () => {
    const user = userEvent.setup();
    vehicleApi.listVehicles.mockResolvedValue({
      content: [
        {
          id: 8,
          vehicleNumber: 'CAA-1234',
          customerName: 'Nimal Perera',
          vehicleTypeId: 2,
          vehicleTypeName: 'Car',
          currentMileage: 45000,
        },
      ],
    });
    jobCardApi.createJobCard.mockResolvedValue({
      message: 'Job Card #JOB-202612-0002 created successfully.',
      data: { ...sampleJob, id: 22, jobNumber: 'JOB-202612-0002' },
    });

    render(
      <MemoryRouter initialEntries={['/workshop/job-cards/new']}>
        <Routes>
          <Route path="/workshop/job-cards/new" element={<JobCardCreate />} />
          <Route path="/workshop/job-cards/:id" element={<div>Job Card Details Route</div>} />
        </Routes>
      </MemoryRouter>
    );

    const vehicleSelect = await screen.findByLabelText(/^Vehicle/i);
    await waitFor(() => expect(vehicleSelect).not.toBeDisabled());
    await user.selectOptions(vehicleSelect, '8');

    const carpetInput = await screen.findByLabelText(/Carpet Front Carpet quantity/i);
    await user.clear(carpetInput);
    await user.type(carpetInput, '2');

    await user.click(screen.getByRole('button', { name: /Create Job Card/i }));

    await waitFor(() => {
      expect(jobCardApi.createJobCard).toHaveBeenCalledWith(
        expect.objectContaining({
          vehicleId: 8,
          carpets: [{ carpetCategoryId: 10, quantity: 2 }],
        })
      );
    });
    expect(await screen.findByText('Job Card Details Route')).toBeInTheDocument();
  });

  it('hides Cancel Job for Staff and executes Start Work transition cleanly', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: false });
    jobCardApi.getJobCardById.mockResolvedValue(sampleJob);
    jobCardApi.updateStatus.mockResolvedValue({
      message: 'Job Card #JOB-202612-0001 is now in progress.',
      data: { ...sampleJob, status: 'in_progress', version: 1 },
    });

    render(
      <MemoryRouter initialEntries={['/workshop/job-cards/21']}>
        <Routes>
          <Route path="/workshop/job-cards/:id" element={<JobCardDetails />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('JOB-202612-0001')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Cancel Job/i })).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Start Work/i }));
    await waitFor(() => {
      expect(jobCardApi.updateStatus).toHaveBeenCalledWith(21, 'start_work', 0);
    });
  });

  it('resolves service price and adds/updates a service line on JobCardDetails', async () => {
    const user = userEvent.setup();
    jobCardApi.getJobCardById.mockResolvedValue(sampleJob);
    jobCardApi.getServicePrice.mockResolvedValue({
      serviceId: 101,
      configured: true,
      price: 2500,
      message: 'Configured price for Car.',
    });
    jobCardApi.addServiceLine.mockResolvedValue({
      message: 'Service added to Job Card #JOB-202612-0001.',
      data: {
        ...sampleJob,
        serviceTotal: 2500,
        grandTotal: 2500,
        version: 1,
        services: [
          {
            id: 501,
            serviceId: 101,
            serviceCode: 'SRV-001',
            serviceName: 'Full Wash',
            unitPrice: 2500,
            quantity: 1,
            lineTotal: 2500,
            priceCustom: false,
            pricePending: false,
            technicianName: 'Kamal Tech',
          },
        ],
      },
    });

    render(
      <MemoryRouter initialEntries={['/workshop/job-cards/21']}>
        <Routes>
          <Route path="/workshop/job-cards/:id" element={<JobCardDetails />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('Services & Labor')).toBeInTheDocument();
    const select = await screen.findByLabelText('Select Service');
    await user.selectOptions(select, '101');

    expect(await screen.findByText(/Configured Price: LKR 2,500\.00/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Add Service/i }));
    await waitFor(() => {
      expect(jobCardApi.addServiceLine).toHaveBeenCalledWith(
        21,
        expect.objectContaining({ serviceId: 101, quantity: 1 })
      );
    });

    expect(await screen.findByText('Full Wash')).toBeInTheDocument();
  });
});
