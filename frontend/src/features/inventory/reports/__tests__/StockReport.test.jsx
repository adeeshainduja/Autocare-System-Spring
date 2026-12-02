import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import StockReportPage from '../pages/StockReportPage';
import { stockReportApi } from '../services/stockReportApi';
import { supplierApi } from '../../suppliers/services/supplierApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../services/stockReportApi', () => ({
  stockReportApi: {
    getStockReport: vi.fn(),
    getProductBatches: vi.fn(),
    getProductPriceHistory: vi.fn(),
    exportStockReportCsv: vi.fn(),
  },
}));

vi.mock('../../suppliers/services/supplierApi', () => ({
  supplierApi: {
    listSuppliers: vi.fn(),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const sampleReport = {
  branchId: 1,
  branchCode: 'MAIN',
  branchName: 'Main Branch',
  content: [
    {
      productId: 5,
      sku: 'OF-100',
      productName: 'Oil Filter Pack',
      uomName: 'Packet',
      uomCode: 'PKT',
      preferredSupplierName: 'B.S.K. Motors',
      minStock: 10,
      sellingPrice: 1800.0,
      availableStock: 4,
      inventoryValue: 1600.0,
      stockStatus: 'Low Stock',
    },
  ],
  number: 0,
  totalPages: 1,
  totalElements: 1,
  totalProducts: 1,
  lowStockCount: 1,
  outOfStockCount: 0,
  totalInventoryValue: 1600.0,
};

describe('Stock Reporting & Low-Stock Alerts (Phase 5.6)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    supplierApi.listSuppliers.mockResolvedValue({
      content: [{ id: 10, name: 'B.S.K. Motors' }],
    });
  });

  it('shows FIFO valuation, Export CSV, Price History, and Batches modal for Admin', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: true });
    stockReportApi.getStockReport.mockResolvedValue(sampleReport);
    stockReportApi.getProductBatches.mockResolvedValue([
      {
        id: 21,
        batchNumber: 'B2612-0010-001',
        grnId: 10,
        grnNumber: 'GRN-202612-0010',
        supplierName: 'B.S.K. Motors',
        purchaseDate: '2026-12-01',
        receivedQuantity: 6,
        remainingQuantity: 4,
        inventoryUnitCost: 400.0,
        batchValue: 1600.0,
        status: 'active',
      },
    ]);

    render(
      <MemoryRouter>
        <StockReportPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Oil Filter Pack')).toBeInTheDocument();
    expect(screen.getByText(/Branch FIFO Valuation/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Export CSV/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Price History/i })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Batches/i }));
    expect(await screen.findByText('B2612-0010-001')).toBeInTheDocument();
  });

  it('hides FIFO valuation, Export CSV, and Price History from non-admin Staff', async () => {
    useAuth.mockReturnValue({ isAdmin: false });
    stockReportApi.getStockReport.mockResolvedValue({
      ...sampleReport,
      totalInventoryValue: null,
      content: [{ ...sampleReport.content[0], inventoryValue: null }],
    });

    render(
      <MemoryRouter>
        <StockReportPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Oil Filter Pack')).toBeInTheDocument();
    expect(screen.queryByText(/Branch FIFO Valuation/i)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Export CSV/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Price History/i })).not.toBeInTheDocument();
  });
});
