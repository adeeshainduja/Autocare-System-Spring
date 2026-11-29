import React from 'react';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import ProductsPage from '../pages/ProductsPage';
import { productApi } from '../services/productApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../services/productApi', () => ({
  productApi: {
    listProducts: vi.fn(),
    getProductById: vi.fn(),
    createProduct: vi.fn(),
    updateProduct: vi.fn(),
    updateProductStatus: vi.fn(),
    deleteProduct: vi.fn(),
    uploadProductImage: vi.fn(),
    listUoms: vi.fn(),
    lookupSuppliers: vi.fn(),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const samplePage = {
  content: [
    {
      id: 1,
      sku: 'OIL-5W30',
      name: 'Synthetic Engine Oil 5W-30',
      description: '4L bottle',
      uomId: 1,
      uomName: 'Bottle',
      uomCode: 'BTL',
      preferredSupplierId: 10,
      preferredSupplierName: 'B.S.K. Motors',
      minStock: 5,
      maxStock: 50,
      sellingPrice: 8500.0,
      hasImage: false,
      imageUrl: null,
      isActive: true,
      version: 0,
    },
  ],
  page: { number: 0, totalPages: 1, totalElements: 1 },
};

describe('ProductsPage (Phase 5.2)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    productApi.listProducts.mockResolvedValue(samplePage);
    productApi.listUoms.mockResolvedValue([
      { id: 1, name: 'Bottle', code: 'BTL', isActive: true },
      { id: 2, name: 'Packet', code: 'PKT', isActive: true },
    ]);
    productApi.lookupSuppliers.mockResolvedValue([
      { id: 10, name: 'B.S.K. Motors', registrationNumber: 'PV-99881' },
    ]);
  });

  it('renders product list with search, supplier/status filters, and hides write actions for staff', async () => {
    const user = userEvent.setup();
    useAuth.mockReturnValue({ isAdmin: false });

    render(
      <MemoryRouter>
        <ProductsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Synthetic Engine Oil 5W-30')).toBeInTheDocument();
    expect(screen.getByText('OIL-5W30')).toBeInTheDocument();
    expect(screen.getByText(/View-Only Mode/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Add Product/i })).not.toBeInTheDocument();

    await user.type(screen.getByLabelText(/Search products/i), 'Oil');
    await user.selectOptions(screen.getByLabelText(/Filter by supplier/i), '10');
    await user.selectOptions(screen.getByLabelText(/Filter by status/i), 'active');

    await waitFor(() => {
      expect(productApi.listProducts).toHaveBeenLastCalledWith({
        search: 'Oil',
        supplierId: '10',
        status: 'active',
        page: 0,
        size: 10,
      });
    });
  });

  it('validates product form with Zod, handles duplicate SKU 409, and creates product with image', async () => {
    const user = userEvent.setup();
    const origCreateObjectURL = URL.createObjectURL;
    const origRevokeObjectURL = URL.revokeObjectURL;
    URL.createObjectURL = vi.fn(() => 'blob:mock-product-img');
    URL.revokeObjectURL = vi.fn();

    try {
      productApi.createProduct
        .mockRejectedValueOnce({
          response: { status: 409, data: { message: 'This product code / SKU is already registered.' } },
        })
        .mockResolvedValueOnce({
          success: true,
          message: 'Product created successfully.',
          data: { id: 7, name: 'Brake Cleaner', version: 0 },
        });
      productApi.uploadProductImage.mockResolvedValue({ success: true });

      render(
        <MemoryRouter>
          <ProductsPage />
        </MemoryRouter>
      );

      await screen.findByText('Synthetic Engine Oil 5W-30');
      await user.click(screen.getByRole('button', { name: /Add Product/i }));

      const dialog = screen.getByRole('dialog');
      await user.click(within(dialog).getByRole('button', { name: /^Add Product$/i }));
      expect(within(dialog).getByText(/Product name is required\./i)).toBeInTheDocument();
      expect(within(dialog).getByText(/Unit of measurement is required\./i)).toBeInTheDocument();

      await user.type(within(dialog).getByLabelText(/Product Name/i), 'Brake Cleaner');
      await user.type(within(dialog).getByLabelText(/Product Code \/ SKU/i), 'OIL-5W30');
      await user.selectOptions(within(dialog).getByLabelText(/Unit of Measurement/i), '1');
      await user.clear(within(dialog).getByLabelText(/Selling Price/i));
      await user.type(within(dialog).getByLabelText(/Selling Price/i), '1250');

      const goodFile = new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], 'cleaner.png', {
        type: 'image/png',
      });
      await user.upload(within(dialog).getByLabelText(/Select Image/i), goodFile);

      // First submit -> 409 duplicate SKU
      await user.click(within(dialog).getByRole('button', { name: /^Add Product$/i }));
      expect(
        await within(dialog).findByText(/This product code \/ SKU is already registered\./i)
      ).toBeInTheDocument();

      // Fix SKU and resubmit -> creates + uploads image
      await user.clear(within(dialog).getByLabelText(/Product Code \/ SKU/i));
      await user.type(within(dialog).getByLabelText(/Product Code \/ SKU/i), 'BRK-CLN');
      await user.click(within(dialog).getByRole('button', { name: /^Add Product$/i }));

      await waitFor(() => {
        expect(productApi.createProduct).toHaveBeenLastCalledWith(
          expect.objectContaining({
            name: 'Brake Cleaner',
            sku: 'BRK-CLN',
            uomId: 1,
            sellingPrice: 1250,
          })
        );
        expect(productApi.uploadProductImage).toHaveBeenCalledWith(7, goodFile);
      });
    } finally {
      URL.createObjectURL = origCreateObjectURL;
      URL.revokeObjectURL = origRevokeObjectURL;
    }
  });

  it('supports editing product with expectedVersion and status toggle confirmation', async () => {
    const user = userEvent.setup();
    productApi.updateProduct.mockResolvedValue({
      success: true,
      message: 'Product updated successfully.',
      data: { ...samplePage.content[0], version: 1 },
    });
    productApi.updateProductStatus.mockResolvedValue({
      success: true,
      message: "Product 'Synthetic Engine Oil 5W-30' has been deactivated.",
    });

    render(
      <MemoryRouter>
        <ProductsPage />
      </MemoryRouter>
    );

    await screen.findByText('Synthetic Engine Oil 5W-30');
    await user.click(screen.getByRole('button', { name: /Edit/i }));

    const dialog = screen.getByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(productApi.updateProduct).toHaveBeenCalledWith(
        1,
        expect.objectContaining({ expectedVersion: 0 })
      );
    });

    await user.click(screen.getByRole('button', { name: /Deactivate/i }));
    const confirmDialog = screen.getByRole('dialog');
    await user.click(within(confirmDialog).getByRole('button', { name: /^Deactivate$/i }));

    await waitFor(() => {
      expect(productApi.updateProductStatus).toHaveBeenCalledWith(1, false, 0);
    });
  });
});
