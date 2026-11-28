import React, { useEffect, useMemo, useState } from 'react';
import { z } from 'zod';
import { Plus, Trash2, Search, Upload, AlertCircle, PackageCheck } from 'lucide-react';
import { supplierApi } from '../../suppliers/services/supplierApi';
import { productApi } from '../../products/services/productApi';

const MAX_ATTACHMENT_BYTES = 4 * 1024 * 1024;
const ALLOWED_MIME_TYPES = ['application/pdf', 'image/jpeg', 'image/png'];

const grnHeaderSchema = z.object({
  supplierId: z.string().min(1, 'Please select a supplier.'),
  supplierInvoiceNumber: z.string().max(100, 'Supplier invoice number must not exceed 100 characters.').optional(),
  receivedDate: z.string().min(1, 'Received date is required.'),
  notes: z.string().max(1000, 'Notes must not exceed 1000 characters.').optional(),
});

function createEmptyLine() {
  return {
    key: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    productId: '',
    purchaseQuantity: '1',
    freeQuantity: '0',
    purchaseUnitPrice: '0.00',
    sellingPriceSnapshot: '',
  };
}

function isWholeNumberString(val) {
  if (val === '' || val === null || val === undefined) return true;
  const num = Number(val);
  return Number.isFinite(num) && Number.isInteger(num);
}

export default function GrnForm({ initialSupplierId = '', onSubmit, isSubmitting = false, serverError = '' }) {
  const [suppliers, setSuppliers] = useState([]);
  const [products, setProducts] = useState([]);
  const [productSearch, setProductSearch] = useState('');
  const [loadingMasterData, setLoadingMasterData] = useState(true);

  const [supplierId, setSupplierId] = useState(initialSupplierId ? String(initialSupplierId) : '');
  const [supplierInvoiceNumber, setSupplierInvoiceNumber] = useState('');
  const [receivedDate, setReceivedDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [notes, setNotes] = useState('');
  const [attachmentFile, setAttachmentFile] = useState(null);
  const [lines, setLines] = useState([createEmptyLine()]);
  const [errors, setErrors] = useState({});

  useEffect(() => {
    let active = true;
    async function loadInitialData() {
      setLoadingMasterData(true);
      try {
        const [supRes, prodRes] = await Promise.all([
          supplierApi.listSuppliers({ status: 'active', page: 0, size: 100, sort: 'name,asc' }),
          productApi.listProducts({ status: 'active', page: 0, size: 100, sort: 'name,asc' }),
        ]);
        if (!active) return;
        setSuppliers(supRes?.content || []);
        setProducts(prodRes?.content || []);
      } catch {
        // Handled cleanly via empty state / server error
      } finally {
        if (active) setLoadingMasterData(false);
      }
    }
    loadInitialData();
    return () => {
      active = false;
    };
  }, []);

  const filteredProducts = useMemo(() => {
    const term = productSearch.trim().toLowerCase();
    if (!term) return products;
    return products.filter(
      (p) =>
        (p.name && p.name.toLowerCase().includes(term)) ||
        (p.sku && p.sku.toLowerCase().includes(term))
    );
  }, [products, productSearch]);

  const productMap = useMemo(() => {
    const map = new Map();
    products.forEach((p) => map.set(String(p.id), p));
    return map;
  }, [products]);

  const handleAddLine = () => {
    setLines((prev) => [...prev, createEmptyLine()]);
  };

  const handleRemoveLine = (key) => {
    setLines((prev) => (prev.length > 1 ? prev.filter((l) => l.key !== key) : prev));
  };

  const handleLineChange = (key, field, value) => {
    setLines((prev) =>
      prev.map((line) => {
        if (line.key !== key) return line;
        const updated = { ...line, [field]: value };
        if (field === 'productId') {
          const prod = productMap.get(String(value));
          if (prod && prod.sellingPrice !== null && prod.sellingPrice !== undefined) {
            updated.sellingPriceSnapshot = String(prod.sellingPrice);
          }
        }
        return updated;
      })
    );
  };

  const handleFileChange = (e) => {
    const file = e.target.files?.[0] || null;
    if (!file) {
      setAttachmentFile(null);
      return;
    }
    if (file.size > MAX_ATTACHMENT_BYTES) {
      setErrors((prev) => ({ ...prev, attachment: 'Invoice attachment size cannot exceed 4 MB.' }));
      e.target.value = '';
      setAttachmentFile(null);
      return;
    }
    if (file.type && !ALLOWED_MIME_TYPES.includes(file.type)) {
      setErrors((prev) => ({ ...prev, attachment: 'Only PDF, JPG, and PNG attachments are allowed.' }));
      e.target.value = '';
      setAttachmentFile(null);
      return;
    }
    setErrors((prev) => {
      const next = { ...prev };
      delete next.attachment;
      return next;
    });
    setAttachmentFile(file);
  };

  const lineSummaries = useMemo(() => {
    let grandTotal = 0;
    const rows = lines.map((line) => {
      const qty = Number(line.purchaseQuantity);
      const price = Number(line.purchaseUnitPrice);
      const total = Number.isFinite(qty) && Number.isFinite(price) && qty > 0 && price >= 0
        ? Math.round(qty * price * 100) / 100
        : 0;
      grandTotal += total;
      return { key: line.key, lineTotal: total };
    });
    return {
      rows,
      grandTotal: Math.round(grandTotal * 100) / 100,
    };
  }, [lines]);

  const handleSubmit = (e) => {
    e.preventDefault();
    const validationErrors = {};

    const headerParsed = grnHeaderSchema.safeParse({
      supplierId,
      supplierInvoiceNumber,
      receivedDate,
      notes,
    });

    if (!headerParsed.success) {
      headerParsed.error.issues.forEach((issue) => {
        validationErrors[issue.path[0]] = issue.message;
      });
    }

    if (lines.length === 0) {
      validationErrors.items = 'Please add at least one product item to the GRN.';
    }

    lines.forEach((line, idx) => {
      if (!line.productId) {
        validationErrors[`item_${idx}_productId`] = 'Select a product.';
      }
      const product = productMap.get(String(line.productId));
      const qty = Number(line.purchaseQuantity);
      const freeQty = line.freeQuantity === '' ? 0 : Number(line.freeQuantity);
      const price = Number(line.purchaseUnitPrice);

      if (!Number.isFinite(qty) || qty <= 0) {
        validationErrors[`item_${idx}_purchaseQuantity`] = 'Qty must be > 0.';
      } else if (product && !product.allowsFractionalQuantity && !isWholeNumberString(line.purchaseQuantity)) {
        validationErrors[`item_${idx}_purchaseQuantity`] = `Whole number required for ${product.uomName || 'this UOM'}.`;
      }

      if (!Number.isFinite(freeQty) || freeQty < 0) {
        validationErrors[`item_${idx}_freeQuantity`] = 'Free qty cannot be negative.';
      } else if (product && !product.allowsFractionalQuantity && !isWholeNumberString(line.freeQuantity || '0')) {
        validationErrors[`item_${idx}_freeQuantity`] = `Whole number required for ${product.uomName || 'this UOM'}.`;
      }

      if (!Number.isFinite(price) || price < 0) {
        validationErrors[`item_${idx}_purchaseUnitPrice`] = 'Unit price cannot be negative.';
      }
    });

    if (Object.keys(validationErrors).length > 0) {
      setErrors(validationErrors);
      return;
    }

    setErrors({});
    const payload = {
      supplierId: Number(supplierId),
      supplierInvoiceNumber: supplierInvoiceNumber.trim() || null,
      receivedDate,
      notes: notes.trim() || null,
      items: lines.map((line) => ({
        productId: Number(line.productId),
        purchaseQuantity: Number(line.purchaseQuantity),
        freeQuantity: line.freeQuantity === '' ? 0 : Number(line.freeQuantity),
        purchaseUnitPrice: Number(line.purchaseUnitPrice),
        sellingPriceSnapshot: line.sellingPriceSnapshot === '' ? null : Number(line.sellingPriceSnapshot),
      })),
    };

    onSubmit(payload, attachmentFile);
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-6" noValidate>
      {serverError && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm flex items-start gap-2.5">
          <AlertCircle className="w-5 h-5 shrink-0 mt-0.5" />
          <span>{serverError}</span>
        </div>
      )}

      {/* Header Fields */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6">
        <h2 className="text-base font-semibold text-gray-900 mb-4">1. Purchasing Document Header</h2>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          <div>
            <label htmlFor="grn-supplier" className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1.5">
              Supplier <span className="text-red-500">*</span>
            </label>
            <select
              id="grn-supplier"
              value={supplierId}
              onChange={(e) => setSupplierId(e.target.value)}
              disabled={loadingMasterData || isSubmitting}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
            >
              <option value="">{loadingMasterData ? 'Loading suppliers...' : 'Select active supplier'}</option>
              {suppliers.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
            {errors.supplierId && <p className="mt-1 text-xs text-red-600">{errors.supplierId}</p>}
          </div>

          <div>
            <label htmlFor="grn-received-date" className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1.5">
              Received Date <span className="text-red-500">*</span>
            </label>
            <input
              id="grn-received-date"
              type="date"
              value={receivedDate}
              onChange={(e) => setReceivedDate(e.target.value)}
              disabled={isSubmitting}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
            />
            {errors.receivedDate && <p className="mt-1 text-xs text-red-600">{errors.receivedDate}</p>}
          </div>

          <div>
            <label htmlFor="grn-invoice-number" className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1.5">
              Supplier Invoice #
            </label>
            <input
              id="grn-invoice-number"
              type="text"
              maxLength={100}
              value={supplierInvoiceNumber}
              onChange={(e) => setSupplierInvoiceNumber(e.target.value)}
              placeholder="e.g. INV-2026-8841"
              disabled={isSubmitting}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
            />
          </div>

          <div className="md:col-span-2">
            <label htmlFor="grn-notes" className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1.5">
              Notes / Remarks
            </label>
            <textarea
              id="grn-notes"
              rows={2}
              maxLength={1000}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Optional delivery remarks or reference details..."
              disabled={isSubmitting}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
            />
          </div>

          <div>
            <label htmlFor="grn-attachment" className="block text-xs font-semibold text-gray-700 uppercase tracking-wider mb-1.5">
              Invoice Attachment (PDF/JPG/PNG, max 4 MB)
            </label>
            <label className="flex items-center gap-2 px-3 py-2 text-sm border border-dashed border-gray-300 rounded-lg cursor-pointer hover:bg-gray-50">
              <Upload className="w-4 h-4 text-gray-500" />
              <span className="truncate text-gray-700">
                {attachmentFile ? attachmentFile.name : 'Choose supplier invoice file...'}
              </span>
              <input
                id="grn-attachment"
                type="file"
                accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                onChange={handleFileChange}
                disabled={isSubmitting}
                className="hidden"
              />
            </label>
            {errors.attachment && <p className="mt-1 text-xs text-red-600">{errors.attachment}</p>}
          </div>
        </div>
      </div>

      {/* Line Items */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mb-4">
          <div>
            <h2 className="text-base font-semibold text-gray-900">2. Received Line Items</h2>
            <p className="text-xs text-gray-500">
              Discrete units (e.g. Item, Packet) require whole numbers. Server computes final totals.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <div className="relative">
              <Search className="w-4 h-4 text-gray-400 absolute left-2.5 top-2.5" />
              <input
                type="text"
                value={productSearch}
                onChange={(e) => setProductSearch(e.target.value)}
                placeholder="Filter product list by name or SKU..."
                className="pl-8 pr-3 py-1.5 text-xs border border-gray-300 rounded-lg w-56 focus:ring-2 focus:ring-blue-500"
              />
            </div>
            <button
              type="button"
              onClick={handleAddLine}
              disabled={isSubmitting}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-blue-50 text-blue-700 hover:bg-blue-100 border border-blue-200"
            >
              <Plus className="w-4 h-4" />
              Add Row
            </button>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
              <tr>
                <th className="px-3 py-2.5 text-left">Product</th>
                <th className="px-3 py-2.5 text-left w-24">UOM</th>
                <th className="px-3 py-2.5 text-right w-28">Purchased Qty</th>
                <th className="px-3 py-2.5 text-right w-24">Free Qty</th>
                <th className="px-3 py-2.5 text-right w-32">Unit Cost (LKR)</th>
                <th className="px-3 py-2.5 text-right w-32">Selling Snapshot</th>
                <th className="px-3 py-2.5 text-right w-32">Line Total</th>
                <th className="px-2 py-2.5 w-10"></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {lines.map((line, idx) => {
                const selectedProduct = productMap.get(String(line.productId));
                const step = selectedProduct && !selectedProduct.allowsFractionalQuantity ? '1' : '0.01';
                const rowSummary = lineSummaries.rows.find((r) => r.key === line.key);

                return (
                  <tr key={line.key} className="align-top">
                    <td className="px-3 py-2.5">
                      <select
                        aria-label={`Product row ${idx + 1}`}
                        value={line.productId}
                        onChange={(e) => handleLineChange(line.key, 'productId', e.target.value)}
                        disabled={loadingMasterData || isSubmitting}
                        className="w-full min-w-[200px] px-2.5 py-1.5 text-sm border border-gray-300 rounded-lg"
                      >
                        <option value="">Select active product...</option>
                        {filteredProducts.map((p) => (
                          <option key={p.id} value={p.id}>
                            {p.sku ? `[${p.sku}] ${p.name}` : p.name}
                          </option>
                        ))}
                        {selectedProduct && !filteredProducts.some((p) => p.id === selectedProduct.id) && (
                          <option value={selectedProduct.id}>
                            {selectedProduct.sku ? `[${selectedProduct.sku}] ${selectedProduct.name}` : selectedProduct.name}
                          </option>
                        )}
                      </select>
                      {errors[`item_${idx}_productId`] && (
                        <p className="mt-1 text-xs text-red-600">{errors[`item_${idx}_productId`]}</p>
                      )}
                    </td>

                    <td className="px-3 py-2.5">
                      {selectedProduct ? (
                        <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-gray-100 text-gray-700">
                          {selectedProduct.uomCode || selectedProduct.uomName}
                        </span>
                      ) : (
                        <span className="text-xs text-gray-400">—</span>
                      )}
                    </td>

                    <td className="px-3 py-2.5">
                      <input
                        aria-label={`Purchased quantity row ${idx + 1}`}
                        type="number"
                        min="0.01"
                        step={step}
                        value={line.purchaseQuantity}
                        onChange={(e) => handleLineChange(line.key, 'purchaseQuantity', e.target.value)}
                        disabled={isSubmitting}
                        className="w-full px-2.5 py-1.5 text-sm text-right border border-gray-300 rounded-lg"
                      />
                      {errors[`item_${idx}_purchaseQuantity`] && (
                        <p className="mt-1 text-xs text-red-600">{errors[`item_${idx}_purchaseQuantity`]}</p>
                      )}
                    </td>

                    <td className="px-3 py-2.5">
                      <input
                        aria-label={`Free quantity row ${idx + 1}`}
                        type="number"
                        min="0"
                        step={step}
                        value={line.freeQuantity}
                        onChange={(e) => handleLineChange(line.key, 'freeQuantity', e.target.value)}
                        disabled={isSubmitting}
                        className="w-full px-2.5 py-1.5 text-sm text-right border border-gray-300 rounded-lg"
                      />
                      {errors[`item_${idx}_freeQuantity`] && (
                        <p className="mt-1 text-xs text-red-600">{errors[`item_${idx}_freeQuantity`]}</p>
                      )}
                    </td>

                    <td className="px-3 py-2.5">
                      <input
                        aria-label={`Unit price row ${idx + 1}`}
                        type="number"
                        min="0"
                        step="0.01"
                        value={line.purchaseUnitPrice}
                        onChange={(e) => handleLineChange(line.key, 'purchaseUnitPrice', e.target.value)}
                        disabled={isSubmitting}
                        className="w-full px-2.5 py-1.5 text-sm text-right border border-gray-300 rounded-lg"
                      />
                      {errors[`item_${idx}_purchaseUnitPrice`] && (
                        <p className="mt-1 text-xs text-red-600">{errors[`item_${idx}_purchaseUnitPrice`]}</p>
                      )}
                    </td>

                    <td className="px-3 py-2.5">
                      <input
                        aria-label={`Selling price snapshot row ${idx + 1}`}
                        type="number"
                        min="0"
                        step="0.01"
                        value={line.sellingPriceSnapshot}
                        onChange={(e) => handleLineChange(line.key, 'sellingPriceSnapshot', e.target.value)}
                        placeholder="Optional"
                        disabled={isSubmitting}
                        className="w-full px-2.5 py-1.5 text-sm text-right border border-gray-300 rounded-lg"
                      />
                    </td>

                    <td className="px-3 py-2.5 text-right font-semibold text-gray-900">
                      {(rowSummary?.lineTotal ?? 0).toLocaleString('en-US', {
                        minimumFractionDigits: 2,
                        maximumFractionDigits: 2,
                      })}
                    </td>

                    <td className="px-2 py-2.5 text-right">
                      <button
                        type="button"
                        onClick={() => handleRemoveLine(line.key)}
                        disabled={lines.length === 1 || isSubmitting}
                        title="Remove row"
                        className="p-1.5 text-gray-400 hover:text-red-600 disabled:opacity-40"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        <div className="mt-6 pt-4 border-t border-gray-200 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div className="text-xs text-gray-500">
            Saving creates a <strong>Draft GRN</strong>. Stock batches and FIFO posting will occur on confirmation in Phase 5.4.
          </div>
          <div className="flex items-center gap-6">
            <div className="text-right">
              <div className="text-xs text-gray-500 uppercase font-semibold">Estimated Total</div>
              <div className="text-xl font-bold text-gray-900">
                LKR {lineSummaries.grandTotal.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
              </div>
            </div>
            <button
              type="submit"
              disabled={isSubmitting || loadingMasterData}
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-50 shadow-sm"
            >
              <PackageCheck className="w-4 h-4" />
              {isSubmitting ? 'Saving Draft...' : 'Save Draft GRN'}
            </button>
          </div>
        </div>
      </div>
    </form>
  );
}
