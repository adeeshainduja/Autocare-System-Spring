import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import AddCompanyVehicleForm from '../components/AddCompanyVehicleForm';
import VehicleTransferDialog from '../components/VehicleTransferDialog';
import { vehicleApi } from '../../vehicles/services/vehicleApi';

vi.mock('../../vehicles/services/vehicleApi', () => ({
  vehicleApi: {
    getVehicleTypes: vi.fn(),
    searchByNumber: vi.fn(),
    transferOwnership: vi.fn(),
  },
}));

vi.mock('../services/companyApi', () => ({
  companyApi: {
    registerCompanyVehicle: vi.fn(),
  },
}));

const targetCompany = {
  id: 20,
  companyName: 'Lanka Express Fleet',
  status: 'active',
};

const existingVehicle = {
  id: 501,
  vehicleNumber: 'CAB-9988',
  customerId: 10,
  customerName: 'Nimal Silva',
  companyName: 'Alpha Holdings Pvt Ltd',
  version: 2,
};

describe('VehicleTransfer (Section 4.4.3)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vehicleApi.getVehicleTypes.mockResolvedValue([{ id: 1, name: 'Van', status: 'ACTIVE' }]);
    vehicleApi.searchByNumber.mockResolvedValue({
      exists: true,
      vehicle: existingVehicle,
    });
  });

  it('shows Admin-only transfer button for Admin and restriction notice for Staff', async () => {
    const user = userEvent.setup();

    const { rerender } = render(
      <MemoryRouter>
        <AddCompanyVehicleForm company={targetCompany} isAdmin={false} onSuccess={vi.fn()} onCancel={vi.fn()} />
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText(/Registration Number/i), 'CAB-9988');
    await user.click(screen.getByRole('button', { name: /Check/i }));

    await waitFor(() => {
      expect(screen.getByText(/Alpha Holdings Pvt Ltd/i)).toBeInTheDocument();
    });
    expect(
      screen.getByText(/Administrator access is required to transfer vehicle ownership/i)
    ).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Transfer Ownership to/i })).not.toBeInTheDocument();

    rerender(
      <MemoryRouter>
        <AddCompanyVehicleForm company={targetCompany} isAdmin={true} onSuccess={vi.fn()} onCancel={vi.fn()} />
      </MemoryRouter>
    );

    expect(
      screen.getByRole('button', { name: /Transfer Ownership to Lanka Express Fleet/i })
    ).toBeInTheDocument();
  });

  it('submits ownership transfer confirmation modal with optimistic locking fields', async () => {
    const user = userEvent.setup();
    const onSuccess = vi.fn();
    vehicleApi.transferOwnership.mockResolvedValue({
      success: true,
      message: 'Vehicle ownership transferred successfully.',
      data: { ...existingVehicle, customerId: 20, version: 3 },
    });

    render(
      <AddCompanyVehicleForm company={targetCompany} isAdmin={true} onSuccess={onSuccess} onCancel={vi.fn()} />
    );

    await user.type(screen.getByLabelText(/Registration Number/i), 'CAB-9988');
    await user.click(screen.getByRole('button', { name: /Check/i }));

    const transferBtn = await screen.findByRole('button', {
      name: /Transfer Ownership to Lanka Express Fleet/i,
    });
    await user.click(transferBtn);

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    await user.type(screen.getByLabelText(/Transfer Reason/i), 'Fleet merger');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: /Confirm Transfer/i }));

    await waitFor(() => {
      expect(vehicleApi.transferOwnership).toHaveBeenCalledWith(501, {
        targetCustomerId: 20,
        expectedCurrentCustomerId: 10,
        expectedVersion: 2,
        reason: 'Fleet merger',
      });
    });
    expect(onSuccess).toHaveBeenCalledWith('Vehicle ownership transferred successfully.');
  });

  it('handles HTTP 409 conflict by showing conflict alert and calling onConflictRefresh', async () => {
    const user = userEvent.setup();
    const onConflictRefresh = vi.fn();
    vehicleApi.transferOwnership.mockRejectedValue({
      response: {
        status: 409,
        data: { message: 'Vehicle ownership was modified concurrently.' },
      },
    });

    render(
      <VehicleTransferDialog
        isOpen={true}
        vehicle={existingVehicle}
        targetCompany={targetCompany}
        onSuccess={vi.fn()}
        onConflictRefresh={onConflictRefresh}
        onClose={vi.fn()}
      />
    );

    await user.type(screen.getByLabelText(/Transfer Reason/i), 'Fleet reassignment');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: /Confirm Transfer/i }));

    await waitFor(() => {
      expect(screen.getByText(/Concurrency Conflict \(HTTP 409\)/i)).toBeInTheDocument();
      expect(screen.getByText(/Vehicle ownership was modified concurrently/i)).toBeInTheDocument();
    });
    expect(onConflictRefresh).toHaveBeenCalled();
  });

  it('rejects blank or whitespace-only transfer reason before calling API', async () => {
    const user = userEvent.setup();

    render(
      <VehicleTransferDialog
        isOpen={true}
        vehicle={existingVehicle}
        targetCompany={targetCompany}
        onSuccess={vi.fn()}
        onConflictRefresh={vi.fn()}
        onClose={vi.fn()}
      />
    );

    await user.type(screen.getByLabelText(/Transfer Reason/i), '   ');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: /Confirm Transfer/i }));

    expect(screen.getByText(/Transfer reason is required\./i)).toBeInTheDocument();
    expect(vehicleApi.transferOwnership).not.toHaveBeenCalled();
  });

  it('displays HTTP 403 authorization error cleanly', async () => {
    const user = userEvent.setup();
    vehicleApi.transferOwnership.mockRejectedValue({
      response: {
        status: 403,
        data: { message: 'Administrator privileges are required.' },
      },
    });

    render(
      <VehicleTransferDialog
        isOpen={true}
        vehicle={existingVehicle}
        targetCompany={targetCompany}
        onSuccess={vi.fn()}
        onConflictRefresh={vi.fn()}
        onClose={vi.fn()}
      />
    );

    await user.type(screen.getByLabelText(/Transfer Reason/i), 'Unauthorized attempt');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: /Confirm Transfer/i }));

    await waitFor(() => {
      expect(screen.getByText(/Transfer Failed/i)).toBeInTheDocument();
      expect(screen.getByText(/Administrator privileges are required/i)).toBeInTheDocument();
    });
  });
});
