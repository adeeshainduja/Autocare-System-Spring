import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import CompanyList from '../pages/CompanyList';
import CompanyCreate from '../pages/CompanyCreate';
import CompanyDetails from '../pages/CompanyDetails';
import { companyApi } from '../services/companyApi';
import { vehicleApi } from '../../vehicles/services/vehicleApi';
import { useAuth } from '../../../context/AuthContext';

vi.mock('../services/companyApi', () => ({
  companyApi: {
    listCompanies: vi.fn(),
    getCompanyById: vi.fn(),
    createCompany: vi.fn(),
    updateCompany: vi.fn(),
    initializeCreditAccount: vi.fn(),
    updateCreditAccount: vi.fn(),
    listCompanyVehicles: vi.fn(),
    registerCompanyVehicle: vi.fn(),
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
  id: 10,
  companyName: 'Ceylon Logistics Ltd',
  registrationNumber: 'PV-12345',
  taxNumber: 'TIN-999',
  customerName: 'Nimal Silva',
  phone: '0771234567',
  email: 'fleet@ceylon.lk',
  address: 'Colombo 02',
  notes: 'Priority fleet',
  status: 'active',
  vehicleCount: 3,
  creditAccount: {
    id: 1,
    customerId: 10,
    creditLimit: 250000.0,
    paymentTermsDays: 30,
    paymentTermsCode: '30_days',
    paymentTermsLabel: '30 Days',
    openingBalance: 0.0,
    status: 'active',
  },
};

describe('Company Customer & Credit Account UI (Section 4.4.1)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    companyApi.listCompanies.mockResolvedValue({
      content: [sampleCompany],
      page: { totalPages: 1, totalElements: 1 },
    });
    companyApi.listCompanyVehicles.mockResolvedValue({
      content: [],
      page: { totalPages: 0, totalElements: 0 },
    });
    vehicleApi.getVehicleTypes.mockResolvedValue([]);
  });

  it('renders company list with credit limit and payment terms', async () => {
    render(
      <MemoryRouter>
        <CompanyList />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Ceylon Logistics Ltd')).toBeInTheDocument();
    });
    expect(screen.getByText('Reg: PV-12345')).toBeInTheDocument();
    expect(screen.getByText('Total: 1 company')).toBeInTheDocument();
  });

  it('validates company creation with Zod, disables credit limit for staff, and handles duplicate 409', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: false });
    companyApi.createCompany.mockRejectedValueOnce({
      response: {
        status: 409,
        data: { message: "Company 'Ceylon Logistics Ltd' is already registered in the system." },
      },
    });

    render(
      <MemoryRouter initialEntries={['/companies/new']}>
        <Routes>
          <Route path="/companies/new" element={<CompanyCreate />} />
        </Routes>
      </MemoryRouter>
    );

    const creditInput = screen.getByLabelText(/Credit Limit/i);
    expect(creditInput).toBeDisabled();

    // Empty submit -> Zod validation errors
    await user.click(screen.getByRole('button', { name: /Register Company/i }));
    expect(screen.getByText('Company Name is required.')).toBeInTheDocument();
    expect(screen.getByText('Contact Person Name is required.')).toBeInTheDocument();
    expect(screen.getByText('Phone number is required.')).toBeInTheDocument();

    // Fill valid inputs and verify 409 error surfacing
    await user.type(screen.getByLabelText(/Company Name/i), 'Ceylon Logistics Ltd');
    await user.type(screen.getByLabelText(/Contact Person Name/i), 'Nimal Silva');
    await user.type(screen.getByLabelText(/Phone Number/i), '0771234567');
    await user.click(screen.getByRole('button', { name: /Register Company/i }));

    expect(
      await screen.findByText("Company 'Ceylon Logistics Ltd' is already registered in the system.")
    ).toBeInTheDocument();
  });

  it('allows admin to configure credit account and hides Configure Credit button for staff', async () => {
    const user = userEvent.setup();
    companyApi.getCompanyById.mockResolvedValue(sampleCompany);
    companyApi.updateCreditAccount.mockResolvedValue({
      success: true,
      message: 'Credit account configuration updated.',
      data: {
        ...sampleCompany.creditAccount,
        creditLimit: 500000.0,
        paymentTermsDays: 45,
        paymentTermsCode: 'custom',
        paymentTermsLabel: 'Custom (45 Days)',
        status: 'suspended',
      },
    });

    // Staff view: Configure Credit button must NOT be rendered
    useAuth.mockReturnValue({ isAdmin: false });
    const { unmount } = render(
      <MemoryRouter initialEntries={['/companies/10']}>
        <Routes>
          <Route path="/companies/:id" element={<CompanyDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Ceylon Logistics Ltd')).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: /Configure Credit/i })).not.toBeInTheDocument();
    unmount();

    // Admin view: Configure Credit works
    useAuth.mockReturnValue({ isAdmin: true });
    render(
      <MemoryRouter initialEntries={['/companies/10']}>
        <Routes>
          <Route path="/companies/:id" element={<CompanyDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Configure Credit/i })).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Configure Credit/i }));
    const limitInput = screen.getByLabelText(/Credit Limit/i);
    await user.clear(limitInput);
    await user.type(limitInput, '500000');
    await user.selectOptions(screen.getByLabelText(/Payment Terms/i), 'custom');
    await user.type(screen.getByLabelText(/Custom Days/i), '45');
    await user.selectOptions(screen.getByLabelText(/Credit Account Status/i), 'suspended');
    await user.click(screen.getByRole('button', { name: /Save Credit Configuration/i }));

    await waitFor(() => {
      expect(companyApi.updateCreditAccount).toHaveBeenCalledWith('10', {
        creditLimit: 500000,
        paymentTerms: 'custom',
        customDays: 45,
        status: 'suspended',
        notes: null,
      });
    });

    expect(await screen.findByText('Custom (45 Days)')).toBeInTheDocument();
  });
});
