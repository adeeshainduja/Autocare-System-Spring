import React from 'react';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import SupplierList from '../pages/SupplierList';
import SupplierCreate from '../pages/SupplierCreate';
import SupplierDetails from '../pages/SupplierDetails';
import { supplierApi } from '../services/supplierApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../services/supplierApi', () => ({
  supplierApi: {
    listSuppliers: vi.fn(),
    getSupplierById: vi.fn(),
    createSupplier: vi.fn(),
    updateSupplier: vi.fn(),
    updateSupplierStatus: vi.fn(),
    deleteSupplier: vi.fn(),
    getExportUrl: vi.fn(() => '/api/v1/inventory/suppliers/export'),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const samplePage = {
  content: [
    {
      id: 1,
      name: 'B.S.K. Motors',
      registrationNumber: 'PV-99881',
      mobile: '0771234567',
      officePhone: '0112345678',
      fax: null,
      address: 'Colombo 10',
      isActive: true,
      version: 0,
    },
  ],
  page: { number: 0, totalPages: 1, totalElements: 1 },
};

describe('Supplier Management UI (Phase 5.1)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    supplierApi.listSuppliers.mockResolvedValue(samplePage);
    supplierApi.getSupplierById.mockResolvedValue(samplePage.content[0]);
  });

  it('renders supplier list with search, status filter, and hides write/export actions for staff', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: false });

    render(
      <MemoryRouter>
        <SupplierList />
      </MemoryRouter>
    );

    expect(await screen.findByText('B.S.K. Motors')).toBeInTheDocument();
    expect(screen.getByText('1 Total')).toBeInTheDocument();
    expect(screen.getByText(/View-Only Mode/i)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Add Supplier/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Export CSV/i })).not.toBeInTheDocument();

    await user.type(screen.getByLabelText(/Search suppliers/i), 'Motors');
    await user.selectOptions(screen.getByLabelText(/Filter by status/i), 'active');

    await waitFor(() => {
      expect(supplierApi.listSuppliers).toHaveBeenLastCalledWith({
        search: 'Motors',
        status: 'active',
        page: 0,
        size: 10,
      });
    });
  });

  it('validates supplier creation with Zod and handles HTTP 409 duplicate error', async () => {
    const user = userEvent.setup();
    supplierApi.createSupplier.mockRejectedValueOnce({
      response: { status: 409, data: { message: 'A supplier with this name already exists.' } },
    });

    render(
      <MemoryRouter initialEntries={['/inventory/suppliers/new']}>
        <Routes>
          <Route path="/inventory/suppliers/new" element={<SupplierCreate />} />
        </Routes>
      </MemoryRouter>
    );

    await user.click(screen.getByRole('button', { name: /Register Supplier/i }));
    expect(screen.getByText(/Supplier name is required\./i)).toBeInTheDocument();
    expect(supplierApi.createSupplier).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText(/Supplier Name/i), 'B.S.K. Motors');
    await user.click(screen.getByRole('button', { name: /Register Supplier/i }));

    expect(
      await screen.findByText(/A supplier with this name already exists\./i)
    ).toBeInTheDocument();
  });

  it('supports inline edit with expectedVersion, stale 409 conflict, and status toggle confirmation', async () => {
    const user = userEvent.setup();
    supplierApi.updateSupplier.mockRejectedValueOnce({
      response: {
        status: 409,
        data: { message: 'Supplier record was modified by another administrator.' },
      },
    });
    supplierApi.updateSupplierStatus.mockResolvedValue({
      success: true,
      message: "Supplier 'B.S.K. Motors' has been deactivated.",
      data: { ...samplePage.content[0], isActive: false, version: 1 },
    });

    render(
      <MemoryRouter initialEntries={['/inventory/suppliers/1']}>
        <Routes>
          <Route path="/inventory/suppliers/:id" element={<SupplierDetails />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByRole('heading', { name: 'B.S.K. Motors' })).toBeInTheDocument();
    expect(screen.getByText(/Phase 5\.2 \/ 5\.3 Integration Point/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Edit/i }));
    await user.click(screen.getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(supplierApi.updateSupplier).toHaveBeenCalledWith(
        '1',
        expect.objectContaining({ expectedVersion: 0 })
      );
    });
    expect(
      await screen.findByText(/Supplier record was modified by another administrator\./i)
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Cancel/i }));
    await user.click(screen.getByRole('button', { name: /Deactivate/i }));
    const dialog = screen.getByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: /^Deactivate$/i }));

    await waitFor(() => {
      expect(supplierApi.updateSupplierStatus).toHaveBeenCalledWith('1', false, 0);
    });
  });
});
