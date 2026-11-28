import React, { useEffect, useState } from 'react';
import { z } from 'zod';
import { AlertCircle, Package, X } from 'lucide-react';
import VehicleTypeImageUpload from '../../../masterData/vehicleTypes/components/VehicleTypeImageUpload';

const productSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(1, 'Product name is required.')
      .max(150, 'Product name must not exceed 150 characters.'),
    sku: z
      .string()
      .trim()
      .max(50, 'SKU must not exceed 50 characters.')
      .optional()
      .default(''),
    description: z
      .string()
      .trim()
      .max(1000, 'Description must not exceed 1000 characters.')
      .optional()
      .default(''),
    uomId: z.coerce.number().int().positive('Unit of measurement is required.'),
    preferredSupplierId: z
      .union([z.literal(''), z.coerce.number().int().positive()])
      .optional()
      .default(''),
    minStock: z.coerce
      .number({ invalid_type_error: 'Minimum stock must be a number.' })
      .min(0, 'Minimum stock cannot be negative.'),
    maxStock: z
      .union([
        z.literal(''),
        z.coerce
          .number({ invalid_type_error: 'Maximum stock must be a number.' })
          .min(0, 'Maximum stock cannot be negative.'),
      ])
      .optional()
      .default(''),
    sellingPrice: z.coerce
      .number({ invalid_type_error: 'Selling price must be a number.' })
      .min(0, 'Selling price must be 0 or higher.'),
    isActive: z.boolean().default(true),
  })
  .refine(
    (data) => data.maxStock === '' || Number(data.maxStock) >= Number(data.minStock),
    {
      message: 'Maximum stock cannot be less than minimum stock.',
      path: ['maxStock'],
    }
  );

export default function ProductFormModal({
  isOpen,
  mode = 'create',
  initialData = null,
  uoms = [],
  suppliers = [],
  onSubmit,
  onClose,
}) {
  const [form, setForm] = useState({
    name: '',
    sku: '',
    description: '',
    uomId: '',
    preferredSupplierId: '',
    minStock: '0',
    maxStock: '',
    sellingPrice: '0.00',
    isActive: true,
  });
  const [selectedFile, setSelectedFile] = useState(null);
  const [removeImage, setRemoveImage] = useState(false);
  const [imageError, setImageError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    if (mode === 'edit' && initialData) {
      setForm({
        name: initialData.name || '',
        sku: initialData.sku || '',
        description: initialData.description || '',
        uomId: initialData.uomId ? String(initialData.uomId) : '',
        preferredSupplierId: initialData.preferredSupplierId
          ? String(initialData.preferredSupplierId)
          : '',
        minStock: initialData.minStock != null ? String(initialData.minStock) : '0',
        maxStock: initialData.maxStock != null ? String(initialData.maxStock) : '',
        sellingPrice:
          initialData.sellingPrice != null ? String(initialData.sellingPrice) : '0.00',
        isActive: initialData.isActive !== undefined ? Boolean(initialData.isActive) : true,
      });
    } else {
      setForm({
        name: '',
        sku: '',
        description: '',
        uomId: '',
        preferredSupplierId: '',
        minStock: '0',
        maxStock: '',
        sellingPrice: '0.00',
        isActive: true,
      });
    }
    setSelectedFile(null);
    setRemoveImage(false);
    setImageError('');
    setFieldErrors({});
    setSubmitError('');
  }, [isOpen, mode, initialData]);

  if (!isOpen) return null;

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: '' }));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFieldErrors({});
    setSubmitError('');

    const parsed = productSchema.safeParse(form);
    if (!parsed.success) {
      const nextErrors = {};
      parsed.error.issues.forEach((issue) => {
        const key = issue.path[0];
        if (key && !nextErrors[key]) {
          nextErrors[key] = issue.message;
        }
      });
      setFieldErrors(nextErrors);
      return;
    }

    const v = parsed.data;
    const payload = {
      name: v.name,
      sku: v.sku || null,
      description: v.description || null,
      uomId: v.uomId,
      preferredSupplierId: v.preferredSupplierId === '' ? null : Number(v.preferredSupplierId),
      minStock: v.minStock,
      maxStock: v.maxStock === '' ? null : Number(v.maxStock),
      sellingPrice: v.sellingPrice,
      isActive: v.isActive,
      ...(mode === 'edit' ? { removeImage: removeImage && !selectedFile } : {}),
      ...(mode === 'edit' && initialData?.version != null
        ? { expectedVersion: initialData.version }
        : {}),
    };

    setSubmitting(true);
    try {
      await onSubmit(payload, selectedFile);
    } catch (err) {
      const data = err.response?.data;
      if (Array.isArray(data?.errors) && data.errors.length > 0) {
        const mapped = {};
        data.errors.forEach((item) => {
          if (item.field) mapped[item.field] = item.message;
        });
        setFieldErrors(mapped);
      }
      setSubmitError(data?.message || 'Unable to save product.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm overflow-y-auto"
      role="dialog"
      aria-modal="true"
      aria-labelledby="product-modal-title"
    >
      <div className="bg-white rounded-2xl shadow-xl border border-gray-200 w-full max-w-2xl overflow-hidden my-8">
        <div className="px-6 py-4 bg-[#F6F7F9] border-b border-gray-200 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Package className="w-5 h-5 text-[#2563EB]" />
            <h2 id="product-modal-title" className="text-base font-bold text-[#0B1849]">
              {mode === 'edit' ? 'Edit Product' : 'Add Product'}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            aria-label="Close product modal"
            className="p-1 text-gray-500 hover:text-gray-700 rounded-lg hover:bg-gray-200"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} noValidate className="p-6 space-y-4 max-h-[80vh] overflow-y-auto">
          {submitError && (
            <div
              role="alert"
              className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 flex items-start gap-2"
            >
              <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0 mt-0.5" />
              <span>{submitError}</span>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label htmlFor="product-name" className="block text-xs font-bold text-gray-700 mb-1">
                Product Name <span className="text-rose-500">*</span>
              </label>
              <input
                id="product-name"
                type="text"
                maxLength={150}
                value={form.name}
                onChange={(e) => handleChange('name', e.target.value)}
                placeholder="e.g., Synthetic Engine Oil 5W-30"
                className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                  fieldErrors.name ? 'border-rose-400' : 'border-gray-300'
                }`}
              />
              {fieldErrors.name && (
                <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.name}</p>
              )}
            </div>

            <div>
              <label htmlFor="product-sku" className="block text-xs font-bold text-gray-700 mb-1">
                Product Code / SKU <span className="font-normal text-gray-400">(Optional)</span>
              </label>
              <input
                id="product-sku"
                type="text"
                maxLength={50}
                value={form.sku}
                onChange={(e) => handleChange('sku', e.target.value)}
                placeholder="e.g., OIL-5W30-4L"
                className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                  fieldErrors.sku ? 'border-rose-400' : 'border-gray-300'
                }`}
              />
              {fieldErrors.sku && (
                <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.sku}</p>
              )}
            </div>

            <div>
              <label htmlFor="product-uom" className="block text-xs font-bold text-gray-700 mb-1">
                Unit of Measurement <span className="text-rose-500">*</span>
              </label>
              <select
                id="product-uom"
                value={form.uomId}
                onChange={(e) => handleChange('uomId', e.target.value)}
                className={`w-full px-3 py-2 text-xs border rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                  fieldErrors.uomId ? 'border-rose-400' : 'border-gray-300'
                }`}
              >
                <option value="">Select UOM...</option>
                {uoms.map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.name} {u.code ? `(${u.code})` : ''}
                  </option>
                ))}
              </select>
              {fieldErrors.uomId && (
                <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.uomId}</p>
              )}
            </div>

            <div>
              <label htmlFor="product-supplier" className="block text-xs font-bold text-gray-700 mb-1">
                Preferred Supplier
              </label>
              <select
                id="product-supplier"
                value={form.preferredSupplierId}
                onChange={(e) => handleChange('preferredSupplierId', e.target.value)}
                className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
              >
                <option value="">None</option>
                {suppliers.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="product-price" className="block text-xs font-bold text-gray-700 mb-1">
                Selling Price <span className="text-rose-500">*</span>
              </label>
              <input
                id="product-price"
                type="number"
                step="0.01"
                min="0"
                value={form.sellingPrice}
                onChange={(e) => handleChange('sellingPrice', e.target.value)}
                className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                  fieldErrors.sellingPrice ? 'border-rose-400' : 'border-gray-300'
                }`}
              />
              {fieldErrors.sellingPrice && (
                <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.sellingPrice}</p>
              )}
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label htmlFor="product-min-stock" className="block text-xs font-bold text-gray-700 mb-1">
                  Min Stock
                </label>
                <input
                  id="product-min-stock"
                  type="number"
                  step="0.01"
                  min="0"
                  value={form.minStock}
                  onChange={(e) => handleChange('minStock', e.target.value)}
                  className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                    fieldErrors.minStock ? 'border-rose-400' : 'border-gray-300'
                  }`}
                />
                {fieldErrors.minStock && (
                  <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.minStock}</p>
                )}
              </div>

              <div>
                <label htmlFor="product-max-stock" className="block text-xs font-bold text-gray-700 mb-1">
                  Max Stock
                </label>
                <input
                  id="product-max-stock"
                  type="number"
                  step="0.01"
                  min="0"
                  value={form.maxStock}
                  onChange={(e) => handleChange('maxStock', e.target.value)}
                  placeholder="Optional"
                  className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                    fieldErrors.maxStock ? 'border-rose-400' : 'border-gray-300'
                  }`}
                />
                {fieldErrors.maxStock && (
                  <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.maxStock}</p>
                )}
              </div>
            </div>
          </div>

          <div>
            <label htmlFor="product-description" className="block text-xs font-bold text-gray-700 mb-1">
              Description
            </label>
            <textarea
              id="product-description"
              rows={2}
              maxLength={1000}
              value={form.description}
              onChange={(e) => handleChange('description', e.target.value)}
              placeholder="Optional product specification or notes..."
              className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
            />
          </div>

          <VehicleTypeImageUpload
            selectedFile={selectedFile}
            onFileSelect={(file) => {
              setSelectedFile(file);
              if (file) setRemoveImage(false);
            }}
            existingImageUrl={
              mode === 'edit' && initialData?.hasImage && !removeImage ? initialData.imageUrl : null
            }
            disabled={submitting}
            error={imageError}
            onValidationError={setImageError}
          />

          {mode === 'edit' && initialData?.hasImage && !selectedFile && (
            <label className="flex items-center gap-2 text-xs text-gray-700 cursor-pointer">
              <input
                type="checkbox"
                checked={removeImage}
                onChange={(e) => setRemoveImage(e.target.checked)}
                className="rounded border-gray-300 text-rose-600 focus:ring-rose-500"
              />
              <span>Remove current product image on save</span>
            </label>
          )}

          <label className="flex items-center gap-2 text-xs font-semibold text-gray-700 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={form.isActive}
              onChange={(e) => handleChange('isActive', e.target.checked)}
              className="rounded border-gray-300 text-[#0B1849] focus:ring-[#2563EB]"
            />
            <span>Active Product</span>
          </label>

          <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-4 py-2 text-xs font-semibold text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 text-xs font-semibold text-white bg-[#0B1849] hover:bg-[#15286e] disabled:opacity-50 rounded-lg"
            >
              {submitting ? 'Saving...' : mode === 'edit' ? 'Save Changes' : 'Add Product'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
