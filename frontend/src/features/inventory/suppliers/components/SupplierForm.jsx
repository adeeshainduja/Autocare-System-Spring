import React, { useEffect, useState } from 'react';
import { z } from 'zod';
import { AlertCircle } from 'lucide-react';

const supplierSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, 'Supplier name is required.')
    .max(150, 'Supplier name must not exceed 150 characters.'),
  registrationNumber: z
    .string()
    .trim()
    .max(50, 'Registration number must not exceed 50 characters.')
    .optional()
    .default(''),
  mobile: z
    .string()
    .trim()
    .max(30, 'Mobile number must not exceed 30 characters.')
    .optional()
    .default(''),
  officePhone: z
    .string()
    .trim()
    .max(30, 'Office phone must not exceed 30 characters.')
    .optional()
    .default(''),
  fax: z
    .string()
    .trim()
    .max(30, 'Fax number must not exceed 30 characters.')
    .optional()
    .default(''),
  address: z
    .string()
    .trim()
    .max(500, 'Address must not exceed 500 characters.')
    .optional()
    .default(''),
  isActive: z.boolean().default(true),
});

export default function SupplierForm({
  mode = 'create',
  initialData = null,
  onSubmit,
  onCancel,
  submitLabel,
}) {
  const [form, setForm] = useState({
    name: '',
    registrationNumber: '',
    mobile: '',
    officePhone: '',
    fax: '',
    address: '',
    isActive: true,
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (mode === 'edit' && initialData) {
      setForm({
        name: initialData.name || '',
        registrationNumber: initialData.registrationNumber || '',
        mobile: initialData.mobile || '',
        officePhone: initialData.officePhone || '',
        fax: initialData.fax || '',
        address: initialData.address || '',
        isActive: initialData.isActive !== undefined ? Boolean(initialData.isActive) : true,
      });
    }
  }, [mode, initialData]);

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

    const parsed = supplierSchema.safeParse(form);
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
      registrationNumber: v.registrationNumber || null,
      mobile: v.mobile || null,
      officePhone: v.officePhone || null,
      fax: v.fax || null,
      address: v.address || null,
      isActive: v.isActive,
      ...(mode === 'edit' && initialData?.version != null
        ? { expectedVersion: initialData.version }
        : {}),
    };

    setSubmitting(true);
    try {
      await onSubmit(payload);
    } catch (err) {
      const data = err.response?.data;
      if (Array.isArray(data?.errors) && data.errors.length > 0) {
        const mapped = {};
        data.errors.forEach((item) => {
          if (item.field) mapped[item.field] = item.message;
        });
        setFieldErrors(mapped);
      }
      setSubmitError(data?.message || 'Unable to save supplier. Please check your inputs.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      {submitError && (
        <div
          role="alert"
          className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-start gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0 mt-0.5" />
          <span>{submitError}</span>
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="supplier-name" className="block text-xs font-bold text-gray-700 mb-1">
            Supplier Name <span className="text-rose-500">*</span>
          </label>
          <input
            id="supplier-name"
            type="text"
            maxLength={150}
            value={form.name}
            onChange={(e) => handleChange('name', e.target.value)}
            placeholder="e.g., B.S.K. Motors"
            className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.name ? 'border-rose-400' : 'border-gray-300'
            }`}
          />
          {fieldErrors.name && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.name}</p>
          )}
        </div>

        <div>
          <label htmlFor="supplier-reg" className="block text-xs font-bold text-gray-700 mb-1">
            Registration Number
          </label>
          <input
            id="supplier-reg"
            type="text"
            maxLength={50}
            value={form.registrationNumber}
            onChange={(e) => handleChange('registrationNumber', e.target.value)}
            placeholder="e.g., PV-99881"
            className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.registrationNumber ? 'border-rose-400' : 'border-gray-300'
            }`}
          />
          {fieldErrors.registrationNumber && (
            <p className="mt-1 text-xs text-rose-600 font-medium">
              {fieldErrors.registrationNumber}
            </p>
          )}
        </div>

        <div>
          <label htmlFor="supplier-mobile" className="block text-xs font-bold text-gray-700 mb-1">
            Mobile Number
          </label>
          <input
            id="supplier-mobile"
            type="text"
            maxLength={30}
            value={form.mobile}
            onChange={(e) => handleChange('mobile', e.target.value)}
            placeholder="e.g., 0771234567"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label htmlFor="supplier-office" className="block text-xs font-bold text-gray-700 mb-1">
            Office Phone
          </label>
          <input
            id="supplier-office"
            type="text"
            maxLength={30}
            value={form.officePhone}
            onChange={(e) => handleChange('officePhone', e.target.value)}
            placeholder="e.g., 0112345678"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label htmlFor="supplier-fax" className="block text-xs font-bold text-gray-700 mb-1">
            Fax
          </label>
          <input
            id="supplier-fax"
            type="text"
            maxLength={30}
            value={form.fax}
            onChange={(e) => handleChange('fax', e.target.value)}
            placeholder="Optional fax number"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div className="flex items-center pt-5">
          <label className="flex items-center gap-2 text-xs font-semibold text-gray-700 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={form.isActive}
              onChange={(e) => handleChange('isActive', e.target.checked)}
              className="rounded border-gray-300 text-[#0B1849] focus:ring-[#2563EB]"
            />
            <span>Active Supplier</span>
          </label>
        </div>
      </div>

      <div>
        <label htmlFor="supplier-address" className="block text-xs font-bold text-gray-700 mb-1">
          Address
        </label>
        <textarea
          id="supplier-address"
          rows={3}
          maxLength={500}
          value={form.address}
          onChange={(e) => handleChange('address', e.target.value)}
          placeholder="Supplier street address, city..."
          className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
        />
      </div>

      <div className="flex justify-end gap-3 pt-2 border-t border-gray-100">
        {onCancel && (
          <button
            type="button"
            disabled={submitting}
            onClick={onCancel}
            className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 bg-white hover:bg-gray-50"
          >
            Cancel
          </button>
        )}
        <button
          type="submit"
          disabled={submitting}
          className="px-5 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white rounded-lg text-xs font-semibold disabled:opacity-50"
        >
          {submitting
            ? 'Saving...'
            : submitLabel || (mode === 'edit' ? 'Save Changes' : 'Register Supplier')}
        </button>
      </div>
    </form>
  );
}
