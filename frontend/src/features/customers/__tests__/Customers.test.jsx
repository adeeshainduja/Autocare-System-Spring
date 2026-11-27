import React from 'react';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import CustomerList from '../pages/CustomerList';
import CustomerCreate from '../pages/CustomerCreate';
import CustomerDetails from '../pages/CustomerDetails';
import { customerApi } from '../services/customerApi';
import { useAuth } from '../../../context/AuthContext';

vi.mock('../services/customerApi', () => ({
  customerApi: {
    listCustomers: vi.fn(),
    getCustomerById: vi.fn(),
    getCustomerVehicles: vi.fn(),
    createCustomer: vi.fn(),
    updateCustomer: vi.fn(),
    updateCustomerStatus: vi.fn(),
  },
}));

vi.mock('../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const sampleCustomerPage = {
  content: [
    {
      id: 1,
      customerName: 'Kasun Perera',
      phone: '0771234567',
      email: 'kasun@example.com',
      customerType: 'individual',
      companyName: null,
      address: '124 Galle Road',
      status: 'active',
      vehicleCount: 0,
    },
    {
      id: 2,
      customerName: 'Nimal Silva',
      phone: '0779998888',
      email: 'fleet@ceylon.lk',
      customerType: 'company',
      companyName: 'Ceylon Logistics Ltd',
      registrationNumber: 'PV-12345',
      taxNumber: 'TIN-999',
      address: 'Colombo 02',
      status: 'inactive',
      vehicleCount: 0,
    },
  ],
  page: {
    totalPages: 1,
    totalElements: 2,
    number: 0,
    size: 15,
  },
};

describe('Customer Management UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    customerApi.listCustomers.mockResolvedValue(sampleCustomerPage);
  });

  it('renders customer list with individual/company types and search/filter parameters', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <CustomerList />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Kasun Perera')).toBeInTheDocument();
    });

    expect(screen.getByText('Ceylon Logistics Ltd')).toBeInTheDocument();
    expect(screen.getByText('Total: 2 customers')).toBeInTheDocument();

    await user.type(screen.getByLabelText('Search customers'), 'Ceylon');
    await user.selectOptions(screen.getByLabelText('Filter by customer type'), 'company');

    await waitFor(() => {
      expect(customerApi.listCustomers).toHaveBeenLastCalledWith({
        search: 'Ceylon',
        customerType: 'company',
        status: '',
        page: 0,
        size: 15,
        sort: 'id,desc',
      });
    });
  });

  it('hides status toggle buttons for staff users', async () => {
    useAuth.mockReturnValue({ isAdmin: false });
    render(
      <MemoryRouter>
        <CustomerList />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Kasun Perera')).toBeInTheDocument();
    });

    expect(screen.queryByRole('button', { name: /Deactivate/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Activate/i })).not.toBeInTheDocument();
  });

  it('validates form with Zod and handles duplicate phone 409 error on registration', async () => {
    const user = userEvent.setup();
    customerApi.createCustomer.mockRejectedValueOnce({
      response: {
        status: 409,
        data: {
          message:
            "Customer 'Kasun Perera' already exists with this phone number (Customer #1). Please link vehicles to the existing profile.",
        },
      },
    });

    render(
      <MemoryRouter initialEntries={['/customers/new']}>
        <Routes>
          <Route path="/customers/new" element={<CustomerCreate />} />
        </Routes>
      </MemoryRouter>
    );

    // Submit empty form -> Zod errors
    await user.click(screen.getByRole('button', { name: /Register Customer/i }));
    expect(screen.getByText('Customer Name is required.')).toBeInTheDocument();
    expect(screen.getByText('Phone number is required.')).toBeInTheDocument();
    expect(customerApi.createCustomer).not.toHaveBeenCalled();

    // Switch to company -> requires Company Name
    await user.click(screen.getByRole('button', { name: /Corporate \/ Company/i }));
    await user.type(screen.getByLabelText(/Contact Person Name/i), 'Nimal Silva');
    await user.type(screen.getByLabelText(/Mobile \/ Phone Number/i), '0771234567');
    await user.click(screen.getByRole('button', { name: /Register Customer/i }));

    expect(
      screen.getByText('Company Name is required when customer type is Company.')
    ).toBeInTheDocument();

    // Provide Company Name and submit -> triggers API and shows 409 conflict banner
    await user.type(screen.getByLabelText(/Company Name/i), 'Ceylon Logistics Ltd');
    await user.click(screen.getByRole('button', { name: /Register Customer/i }));

    await waitFor(() => {
      expect(customerApi.createCustomer).toHaveBeenCalledWith(
        expect.objectContaining({
          customerName: 'Nimal Silva',
          phone: '0771234567',
          customerType: 'company',
          companyName: 'Ceylon Logistics Ltd',
        })
      );
    });

    expect(
      await screen.findByText(/Customer 'Kasun Perera' already exists with this phone number/i)
    ).toBeInTheDocument();
  });

  it('renders customer details and supports inline profile editing', async () => {
    const user = userEvent.setup();
    customerApi.getCustomerById.mockResolvedValue(sampleCustomerPage.content[0]);
    customerApi.getCustomerVehicles.mockResolvedValue([]);
    customerApi.updateCustomer.mockResolvedValue({
      success: true,
      message: 'Customer profile updated successfully.',
      data: {
        ...sampleCustomerPage.content[0],
        customerName: 'Kasun Perera Updated',
      },
    });

    render(
      <MemoryRouter initialEntries={['/customers/1']}>
        <Routes>
          <Route path="/customers/:id" element={<CustomerDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Kasun Perera')).toBeInTheDocument();
    });

    expect(screen.getByText('Registered Vehicles (0)')).toBeInTheDocument();
    expect(screen.getByText('No vehicles linked yet')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Edit Profile/i }));
    const nameInput = screen.getByLabelText(/Customer Full Name/i);
    await user.clear(nameInput);
    await user.type(nameInput, 'Kasun Perera Updated');
    await user.click(screen.getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(customerApi.updateCustomer).toHaveBeenCalledWith(
        '1',
        expect.objectContaining({ customerName: 'Kasun Perera Updated' })
      );
    });

    expect(await screen.findByText('Kasun Perera Updated')).toBeInTheDocument();
  });

  it('triggers confirmation dialog for admin status toggle', async () => {
    const user = userEvent.setup();
    customerApi.updateCustomerStatus.mockResolvedValue({
      success: true,
      message: "Customer 'Kasun Perera' has been deactivated.",
    });

    render(
      <MemoryRouter>
        <CustomerList />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Kasun Perera')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /^Deactivate$/i }));
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: /^Deactivate$/i }));

    await waitFor(() => {
      expect(customerApi.updateCustomerStatus).toHaveBeenCalledWith(1, 'inactive');
    });

    expect(
      await screen.findByText("Customer 'Kasun Perera' has been deactivated.")
    ).toBeInTheDocument();
  });
});
