import React from 'react';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import ServicesPage from '../pages/ServicesPage';
import { servicesApi } from '../servicesApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../servicesApi', () => ({
  servicesApi: {
    listServices: vi.fn(),
    getSuggestedCode: vi.fn(),
    createService: vi.fn(),
    updateService: vi.fn(),
    toggleServiceStatus: vi.fn(),
    deleteService: vi.fn(),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const sampleServicesPage = {
  content: [
    {
      id: 1,
      code: 'SRV-001',
      name: 'Full Synthetic Oil Change',
      description: 'Includes filter and multi-point fluid check.',
      status: 'active',
    },
    {
      id: 2,
      code: 'SRV-002',
      name: 'Wheel Alignment',
      description: 'Four-wheel precision laser alignment.',
      status: 'inactive',
    },
  ],
  page: {
    totalPages: 1,
    totalElements: 2,
    number: 0,
    size: 10,
  },
};

describe('ServicesPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    servicesApi.listServices.mockResolvedValue(sampleServicesPage);
    servicesApi.getSuggestedCode.mockResolvedValue('SRV-003');
  });

  it('renders paginated service list with codes, names, and status badges', async () => {
    render(<ServicesPage />);

    await waitFor(() => {
      expect(screen.getByText('Full Synthetic Oil Change')).toBeInTheDocument();
    });

    expect(screen.getByText('SRV-001')).toBeInTheDocument();
    expect(screen.getByText('Wheel Alignment')).toBeInTheDocument();
    expect(screen.getByText('SRV-002')).toBeInTheDocument();
    expect(screen.getByText('Total: 2 services')).toBeInTheDocument();
  });

  it('hides admin write actions for staff users (view-only mode)', async () => {
    useAuth.mockReturnValue({ isAdmin: false });
    render(<ServicesPage />);

    await waitFor(() => {
      expect(screen.getByText('Full Synthetic Oil Change')).toBeInTheDocument();
    });

    expect(screen.queryByRole('button', { name: /Add Service/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Edit/i })).not.toBeInTheDocument();
    expect(screen.getAllByText('View Only')).toHaveLength(2);
  });

  it('sends search and status filter parameters to the API', async () => {
    const user = userEvent.setup();
    render(<ServicesPage />);

    await waitFor(() => {
      expect(servicesApi.listServices).toHaveBeenCalledTimes(1);
    });

    const searchInput = screen.getByLabelText('Search services');
    await user.type(searchInput, 'Oil');

    const statusSelect = screen.getByLabelText('Filter by status');
    await user.selectOptions(statusSelect, 'active');

    await waitFor(() => {
      expect(servicesApi.listServices).toHaveBeenLastCalledWith({
        search: 'Oil',
        status: 'active',
        page: 0,
        size: 10,
        sort: 'name,asc',
      });
    });
  });

  it('validates required fields and creates a new service with suggested code', async () => {
    const user = userEvent.setup();
    servicesApi.createService.mockResolvedValue({
      success: true,
      message: 'Service added successfully.',
    });

    render(<ServicesPage />);
    await waitFor(() => {
      expect(screen.getByText('Full Synthetic Oil Change')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Add Service/i }));

    const dialog = await screen.findByRole('dialog');
    const codeInput = within(dialog).getByLabelText(/Service Code/i);

    await waitFor(() => {
      expect(codeInput).toHaveValue('SRV-003');
    });

    // Clear code and submit empty form to verify client validation
    await user.clear(codeInput);
    await user.click(within(dialog).getByRole('button', { name: /Save Service/i }));

    expect(within(dialog).getByText('Service Code is required.')).toBeInTheDocument();
    expect(within(dialog).getByText('Service Name is required.')).toBeInTheDocument();
    expect(servicesApi.createService).not.toHaveBeenCalled();

    // Fill valid data and submit
    await user.type(codeInput, 'SRV-003');
    await user.type(within(dialog).getByLabelText(/Service Name/i), 'Brake Inspection');
    await user.type(within(dialog).getByLabelText(/Description/i), 'Check pads and rotors');
    await user.click(within(dialog).getByRole('button', { name: /Save Service/i }));

    await waitFor(() => {
      expect(servicesApi.createService).toHaveBeenCalledWith({
        code: 'SRV-003',
        name: 'Brake Inspection',
        description: 'Check pads and rotors',
        status: 'active',
      });
    });

    expect(await screen.findByText('Service added successfully.')).toBeInTheDocument();
  });

  it('displays backend validation or 403 errors inside the form modal', async () => {
    const user = userEvent.setup();
    servicesApi.createService.mockRejectedValue({
      response: {
        status: 403,
        data: {
          message: 'Access is denied.',
        },
      },
    });

    render(<ServicesPage />);
    await waitFor(() => {
      expect(screen.getByText('Full Synthetic Oil Change')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Add Service/i }));
    const dialog = await screen.findByRole('dialog');

    await user.type(within(dialog).getByLabelText(/Service Name/i), 'Blocked Service');
    await user.click(within(dialog).getByRole('button', { name: /Save Service/i }));

    expect(
      await within(dialog).findByText(
        'You do not have administrator permission to modify services.'
      )
    ).toBeInTheDocument();
  });

  it('opens confirmation dialog for status toggle and updates service status', async () => {
    const user = userEvent.setup();
    servicesApi.toggleServiceStatus.mockResolvedValue({
      success: true,
      message: "Service 'Full Synthetic Oil Change' has been deactivated.",
    });

    render(<ServicesPage />);
    await waitFor(() => {
      expect(screen.getByText('Full Synthetic Oil Change')).toBeInTheDocument();
    });

    const deactivateButtons = screen.getAllByRole('button', { name: /^Deactivate$/i });
    await user.click(deactivateButtons[0]);

    const confirmDialog = await screen.findByRole('dialog');
    expect(within(confirmDialog).getByText('Deactivate Service')).toBeInTheDocument();

    await user.click(within(confirmDialog).getByRole('button', { name: /^Deactivate$/i }));

    await waitFor(() => {
      expect(servicesApi.toggleServiceStatus).toHaveBeenCalledWith(1);
    });

    expect(
      await screen.findByText("Service 'Full Synthetic Oil Change' has been deactivated.")
    ).toBeInTheDocument();
  });

  it('displays policy message and deactivate option when delete returns 409 conflict', async () => {
    const user = userEvent.setup();
    servicesApi.deleteService.mockRejectedValue({
      response: {
        status: 409,
        data: {
          message:
            'Services cannot be permanently deleted once created. You may deactivate the service instead.',
        },
      },
    });

    render(<ServicesPage />);
    await waitFor(() => {
      expect(screen.getByText('Full Synthetic Oil Change')).toBeInTheDocument();
    });

    await user.click(
      screen.getByRole('button', { name: 'Delete Full Synthetic Oil Change' })
    );

    const confirmDialog = await screen.findByRole('dialog');
    await user.click(within(confirmDialog).getByRole('button', { name: /Delete Service/i }));

    expect(
      await screen.findByText(
        'Services cannot be permanently deleted once created. You may deactivate the service instead.'
      )
    ).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: /Deactivate "Full Synthetic Oil Change" Instead/i })
    ).toBeInTheDocument();
  });

  it('allows editing an existing service', async () => {
    const user = userEvent.setup();
    servicesApi.updateService.mockResolvedValue({
      success: true,
      message: 'Service updated successfully.',
    });

    render(<ServicesPage />);
    await waitFor(() => {
      expect(screen.getByText('Full Synthetic Oil Change')).toBeInTheDocument();
    });

    const editButtons = screen.getAllByRole('button', { name: /Edit/i });
    await user.click(editButtons[0]);

    const dialog = await screen.findByRole('dialog');
    const nameInput = within(dialog).getByLabelText(/Service Name/i);
    expect(nameInput).toHaveValue('Full Synthetic Oil Change');

    await user.clear(nameInput);
    await user.type(nameInput, 'Synthetic Motor Oil Change');
    await user.click(within(dialog).getByRole('button', { name: /Update Service/i }));

    await waitFor(() => {
      expect(servicesApi.updateService).toHaveBeenCalledWith(1, {
        code: 'SRV-001',
        name: 'Synthetic Motor Oil Change',
        description: 'Includes filter and multi-point fluid check.',
        status: 'active',
      });
    });

    expect(await screen.findByText('Service updated successfully.')).toBeInTheDocument();
  });
});
