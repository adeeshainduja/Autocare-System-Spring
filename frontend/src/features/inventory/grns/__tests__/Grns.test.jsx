import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import GrnList from '../pages/GrnList';
import GrnCreate from '../pages/GrnCreate';
import GrnDetails from '../pages/GrnDetails';
import { grnApi } from '../services/grnApi';
import { supplierApi } from '../../suppliers/services/supplierApi';
import { productApi } from '../../products/services/productApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../services/grnApi', () => ({
  grnApi: {
    listGrns: vi.fn(),
    getGrnById: vi.fn(),
    createDraftGrn: vi.fn(),
    confirmGrn: vi.fn(),
    getStockAvailability: vi.fn(),
    listStockBatches: vi.fn(),
    uploadAttachment: vi.fn(),
    fetchAttachmentBlob: vi.fn(),
    deleteDraftGrn: vi.fn(),
  },
}));

vi.mock('../../suppliers/services/supplierApi', () => ({
  supplierApi: {
    listSuppliers: vi.fn(),
  },
}));

vi.mock('../../products/services/productApi', () => ({
  productApi: {
    listProducts: vi.fn(),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const sampleGrn = {
  id: 11,
  grnNumber: 'GRN-202611-0001',
  branchId: 1,
  branchCode: 'MAIN',
  branchName: 'Main Branch',
  supplierId: 10,
  supplierName: 'B.S.K. Motors',
  supplierInvoiceNumber: 'INV-9001',
  receivedDate: '2026-11-15',
  status: 'draft',
  totalAmount: 3600.0,
  notes: 'Draft test delivery',
  hasAttachment: false,
  createdByName: 'Admin User',
  items: [
    {
      id: 101,
      productId: 5,
      productName: 'Oil Filter Pack',
      productSku: 'OF-100',
      uomCode: 'PKT',
      uomName: 'Packet',
      purchaseQuantity: 3,
      freeQuantity: 0,
      purchaseUnitPrice: 1200.0,
      sellingPriceSnapshot: 1800.0,
      lineTotal: 3600.0,
    },
  ],
};

describe('GRN Management (Phase 5.3)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    supplierApi.listSuppliers.mockResolvedValue({
      content: [{ id: 10, name: 'B.S.K. Motors', isActive: true }],
    });
    productApi.listProducts.mockResolvedValue({
      content: [
        {
          id: 5,
          sku: 'OF-100',
          name: 'Oil Filter Pack',
          uomName: 'Packet',
          uomCode: 'PKT',
          allowsFractionalQuantity: false,
          sellingPrice: 1800.0,
          isActive: true,
        },
        {
          id: 6,
          sku: 'CL-200',
          name: 'Coolant Loose',
          uomName: 'Loose',
          uomCode: 'LSE',
          allowsFractionalQuantity: true,
          sellingPrice: 950.0,
          isActive: true,
        },
      ],
    });
  });

  it('renders branch-scoped GRN list and summary cards', async () => {
    grnApi.listGrns.mockResolvedValue({
      content: [sampleGrn],
      number: 0,
      totalPages: 1,
      totalElements: 1,
      branchTotalCount: 1,
      branchDraftCount: 1,
      branchConfirmedTotalValue: 0,
    });

    render(
      <MemoryRouter>
        <GrnList />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('GRN-202611-0001')).toBeInTheDocument();
    });
    expect(screen.getAllByText('B.S.K. Motors').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('INV-9001')).toBeInTheDocument();
  });

  it('validates whole-number quantities for discrete UOM and submits valid draft GRN', async () => {
    const user = userEvent.setup();
    grnApi.createDraftGrn.mockResolvedValue({
      message: 'GRN #GRN-202611-0002 saved as draft.',
      data: { ...sampleGrn, id: 12, grnNumber: 'GRN-202611-0002' },
    });

    render(
      <MemoryRouter initialEntries={['/inventory/grns/new']}>
        <Routes>
          <Route path="/inventory/grns/new" element={<GrnCreate />} />
          <Route path="/inventory/grns/:id" element={<div>GRN Details Page</div>} />
        </Routes>
      </MemoryRouter>
    );

    const supplierSelect = await screen.findByRole('combobox', { name: /Supplier/i });
    await waitFor(() => {
      expect(supplierSelect).not.toBeDisabled();
    });

    await user.selectOptions(supplierSelect, '10');
    await user.selectOptions(screen.getByLabelText('Product row 1'), '5');

    const qtyInput = screen.getByLabelText('Purchased quantity row 1');
    await user.clear(qtyInput);
    await user.type(qtyInput, '1.5');
    await user.click(screen.getByRole('button', { name: /Save Draft GRN/i }));

    expect(await screen.findByText(/Whole number required for Packet/i)).toBeInTheDocument();
    expect(grnApi.createDraftGrn).not.toHaveBeenCalled();

    await user.clear(qtyInput);
    await user.type(qtyInput, '3');
    const priceInput = screen.getByLabelText('Unit price row 1');
    await user.clear(priceInput);
    await user.type(priceInput, '1200');

    await user.click(screen.getByRole('button', { name: /Save Draft GRN/i }));

    await waitFor(() => {
      expect(grnApi.createDraftGrn).toHaveBeenCalledTimes(1);
    });
    expect(await screen.findByText('GRN Details Page')).toBeInTheDocument();
  });

  it('hides Confirm GRN and Discard Draft for non-admin staff', async () => {
    useAuth.mockReturnValue({ isAdmin: false });
    grnApi.getGrnById.mockResolvedValue(sampleGrn);

    render(
      <MemoryRouter initialEntries={['/inventory/grns/11']}>
        <Routes>
          <Route path="/inventory/grns/:id" element={<GrnDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('GRN-202611-0001')).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: /Discard Draft/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Confirm GRN/i })).not.toBeInTheDocument();
  });

  it('allows Admin to confirm draft GRN with confirmation dialog and displays created batches', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: true });
    grnApi.getGrnById.mockResolvedValue(sampleGrn);
    grnApi.confirmGrn.mockResolvedValue({
      message: 'GRN #GRN-202611-0001 confirmed and stock batches created successfully.',
      data: {
        ...sampleGrn,
        status: 'confirmed',
        postedAt: '2026-11-27T10:00:00Z',
        postedByName: 'Admin User',
        batches: [
          {
            id: 501,
            batchNumber: 'B2611-0011-001',
            productName: 'Oil Filter Pack',
            receivedQuantity: 3,
            freeQuantity: 0,
            remainingQuantity: 3,
            inventoryUnitCost: 1200.0,
            status: 'active',
          },
        ],
      },
    });

    render(
      <MemoryRouter initialEntries={['/inventory/grns/11']}>
        <Routes>
          <Route path="/inventory/grns/:id" element={<GrnDetails />} />
        </Routes>
      </MemoryRouter>
    );

    const confirmBtn = await screen.findByRole('button', { name: /Confirm GRN/i });
    await user.click(confirmBtn);

    expect(
      await screen.findByText(/Confirming this GRN will permanently post its quantities to inventory/i)
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Confirm & Post Stock/i }));

    await waitFor(() => {
      expect(grnApi.confirmGrn).toHaveBeenCalledWith('11');
    });
    expect(await screen.findByText('B2611-0011-001')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Confirm GRN/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Discard Draft/i })).not.toBeInTheDocument();
  });

  it('surfaces HTTP 409 conflict cleanly when GRN is already confirmed', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: true });
    grnApi.getGrnById.mockResolvedValue(sampleGrn);
    grnApi.confirmGrn.mockRejectedValue({
      response: { status: 409, data: { message: 'GRN #GRN-202611-0001 has already been confirmed and posted to stock.' } },
    });

    render(
      <MemoryRouter initialEntries={['/inventory/grns/11']}>
        <Routes>
          <Route path="/inventory/grns/:id" element={<GrnDetails />} />
        </Routes>
      </MemoryRouter>
    );

    await user.click(await screen.findByRole('button', { name: /Confirm GRN/i }));
    await user.click(screen.getByRole('button', { name: /Confirm & Post Stock/i }));

    expect(
      await screen.findByText(/GRN #GRN-202611-0001 has already been confirmed and posted to stock\./i)
    ).toBeInTheDocument();
  });
});
