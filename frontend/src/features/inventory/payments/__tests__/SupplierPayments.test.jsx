import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import SupplierPaymentsPage from '../pages/SupplierPaymentsPage';
import GrnDetails from '../../grns/pages/GrnDetails';
import { supplierPaymentApi } from '../services/supplierPaymentApi';
import { supplierApi } from '../../suppliers/services/supplierApi';
import { grnApi } from '../../grns/services/grnApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../services/supplierPaymentApi', () => ({
  supplierPaymentApi: {
    listPayments: vi.fn(),
    getPaymentById: vi.fn(),
    listPaymentsForGrn: vi.fn(),
    recordPayment: vi.fn(),
    reversePayment: vi.fn(),
    getSupplierPayableSummary: vi.fn(),
  },
}));

vi.mock('../../suppliers/services/supplierApi', () => ({
  supplierApi: {
    listSuppliers: vi.fn(),
  },
}));

vi.mock('../../grns/services/grnApi', () => ({
  grnApi: {
    getGrnById: vi.fn(),
    confirmGrn: vi.fn(),
    deleteDraftGrn: vi.fn(),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const samplePayment = {
  id: 301,
  paymentNumber: 'SPAY-202612-0001',
  branchId: 1,
  branchCode: 'MAIN',
  branchName: 'Main Branch',
  supplierId: 10,
  supplierName: 'B.S.K. Motors',
  grnId: 11,
  grnNumber: 'GRN-202612-0001',
  paymentDate: '2026-12-01',
  amount: 1500.0,
  paymentMethod: 'bank_transfer',
  referenceNumber: 'TXN-99',
  status: 'completed',
  createdByName: 'Admin User',
};

const confirmedGrn = {
  id: 11,
  grnNumber: 'GRN-202612-0001',
  branchId: 1,
  branchCode: 'MAIN',
  branchName: 'Main Branch',
  supplierId: 10,
  supplierName: 'B.S.K. Motors',
  receivedDate: '2026-12-01',
  status: 'confirmed',
  totalAmount: 3600.0,
  paidAmount: 1500.0,
  outstandingAmount: 2100.0,
  paymentStatus: 'Partially Paid',
  postedAt: '2026-12-01T09:00:00Z',
  postedByName: 'Admin User',
  items: [],
  batches: [],
  payments: [samplePayment],
};

describe('Supplier Payments & Accounts Payable (Phase 5.5)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    supplierApi.listSuppliers.mockResolvedValue({
      content: [{ id: 10, name: 'B.S.K. Motors' }],
    });
  });

  it('renders branch-scoped supplier payments ledger and hides Reverse for Staff', async () => {
    useAuth.mockReturnValue({ isAdmin: false });
    supplierPaymentApi.listPayments.mockResolvedValue({
      content: [samplePayment],
      number: 0,
      totalPages: 1,
      totalElements: 1,
      completedTotalAmount: 1500.0,
      completedCount: 1,
      reversedCount: 0,
    });

    render(
      <MemoryRouter>
        <SupplierPaymentsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('SPAY-202612-0001')).toBeInTheDocument();
    expect(screen.getByText('GRN-202612-0001')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Receipt/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Reverse/i })).not.toBeInTheDocument();
  });

  it('allows Admin to record payment on confirmed GRN and validates against overpayment', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: true });
    grnApi.getGrnById.mockResolvedValue(confirmedGrn);
    supplierPaymentApi.recordPayment.mockResolvedValue({
      message: 'Payment SPAY-202612-0002 of LKR 2100.00 recorded successfully.',
      data: { ...samplePayment, id: 302, paymentNumber: 'SPAY-202612-0002', amount: 2100.0 },
    });

    render(
      <MemoryRouter initialEntries={['/inventory/grns/11']}>
        <Routes>
          <Route path="/inventory/grns/:id" element={<GrnDetails />} />
        </Routes>
      </MemoryRouter>
    );

    const recordBtn = await screen.findByRole('button', { name: /Record Payment/i });
    await user.click(recordBtn);

    const amountInput = await screen.findByLabelText(/Amount \(LKR\)/i);
    await user.clear(amountInput);
    await user.type(amountInput, '5000');
    await user.click(screen.getByRole('button', { name: /Submit Payment/i }));

    expect(await screen.findByText(/cannot exceed outstanding balance/i)).toBeInTheDocument();
    expect(supplierPaymentApi.recordPayment).not.toHaveBeenCalled();

    await user.clear(amountInput);
    await user.type(amountInput, '2100');
    await user.click(screen.getByRole('button', { name: /Submit Payment/i }));

    await waitFor(() => {
      expect(supplierPaymentApi.recordPayment).toHaveBeenCalledWith(11, expect.objectContaining({ amount: 2100 }));
    });
  });
});
