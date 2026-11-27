import React, { useState, useEffect } from 'react';
import { z } from 'zod';
import { AlertCircle, CreditCard } from 'lucide-react';

const baseSchema = z.object({
  companyName: z
    .string()
    .trim()
    .min(1, 'Company Name is required.')
    .max(150, 'Company Name must not exceed 150 characters.'),
  registrationNumber: z
    .string()
    .trim()
    .max(100, 'Registration Number must not exceed 100 characters.')
    .optional()
    .default(''),
  taxNumber: z
    .string()
    .trim()
    .max(100, 'Tax Number must not exceed 100 characters.')
    .optional()
    .default(''),
  customerName: z
    .string()
    .trim()
    .min(1, 'Contact Person Name is required.')
    .max(150, 'Contact Person Name must not exceed 150 characters.'),
  phone: z
    .string()
    .trim()
    .min(1, 'Phone number is required.')
    .max(50, 'Phone number must not exceed 50 characters.'),
  email: z
    .string()
    .trim()
    .max(150, 'Email must not exceed 150 characters.')
    .refine((v) => v === '' || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v), {
      message: 'Please enter a valid email address.',
    }),
  address: z
    .string()
    .trim()
    .max(500, 'Address must not exceed 500 characters.')
    .optional()
    .default(''),
  notes: z
    .string()
    .trim()
    .max(1000, 'Notes must not exceed 1000 characters.')
    .optional()
    .default(''),
  status: z.enum(['active', 'inactive']),
});

const createCompanySchema = baseSchema
  .extend({
    creditLimit: z.coerce
      .number({ invalid_type_error: 'Credit limit must be a valid number.' })
      .min(0, 'Credit limit cannot be negative.'),
    paymentTerms: z.enum(['immediate', '7_days', '15_days', '30_days', 'custom']),
    customDays: z.union([z.literal(''), z.coerce.number().int().min(1).max(365)]).optional(),
  })
  .superRefine((data, ctx) => {
    if (data.paymentTerms === 'custom') {
      const days = Number(data.customDays);
      if (!Number.isInteger(days) || days < 1 || days > 365) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['customDays'],
          message: 'Custom payment terms must be between 1 and 365 days.',
        });
      }
    }
  });

export default function CompanyForm({
  mode = 'create',
  initialData = null,
  isAdmin = false,
  onSubmit,
  onCancel,
  submitLabel,
}) {
  const [form, setForm] = useState({
    companyName: '',
    registrationNumber: '',
    taxNumber: '',
    customerName: '',
    phone: '',
    email: '',
    address: '',
    notes: '',
    status: 'active',
    creditLimit: '0.00',
    paymentTerms: '30_days',
    customDays: '',
  });

  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (initialData) {
      setForm({
        companyName: initialData.companyName || '',
        registrationNumber: initialData.registrationNumber || '',
        taxNumber: initialData.taxNumber || '',
        customerName: initialData.customerName || '',
        phone: initialData.phone || '',
        email: initialData.email || '',
        address: initialData.address || '',
        notes: initialData.notes || '',
        status: initialData.status || 'active',
        creditLimit: '0.00',
        paymentTerms: '30_days',
        customDays: '',
      });
    }
    setFieldErrors({});
    setSubmitError('');
  }, [initialData]);

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: '' }));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');

    const schema = mode === 'create' ? createCompanySchema : baseSchema;
    const parsed = schema.safeParse(form);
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
      companyName: v.companyName,
      registrationNumber: v.registrationNumber || null,
      taxNumber: v.taxNumber || null,
      customerName: v.customerName,
      phone: v.phone,
      email: v.email || null,
      address: v.address || null,
      notes: v.notes || null,
      status: v.status,
    };

    if (mode === 'create') {
      payload.creditLimit = isAdmin ? Number(v.creditLimit || 0) : 0;
      payload.paymentTerms = v.paymentTerms;
      payload.customDays = v.paymentTerms === 'custom' ? Number(v.customDays) : null;
    }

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

      if (err.response?.status === 403) {
        setSubmitError(data?.message || 'You do not have permission to perform this action.');
      } else {
        setSubmitError(data?.message || 'Unable to save company profile.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-5">
      {submitError && (
        <div
          role="alert"
          className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-start gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0 mt-0.5" />
          <span>{submitError}</span>
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div className="sm:col-span-2">
          <label
            htmlFor="company-name"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Company Name <span className="text-rose-500">*</span>
          </label>
          <input
            id="company-name"
            type="text"
            maxLength={150}
            value={form.companyName}
            onChange={(e) => handleChange('companyName', e.target.value)}
            placeholder="e.g. Ceylon Logistics Ltd"
            className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.companyName ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
            }`}
          />
          {fieldErrors.companyName && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.companyName}</p>
          )}
        </div>

        <div>
          <label htmlFor="company-reg" className="block text-xs font-bold text-gray-700 mb-1">
            Registration Number
          </label>
          <input
            id="company-reg"
            type="text"
            maxLength={100}
            value={form.registrationNumber}
            onChange={(e) => handleChange('registrationNumber', e.target.value)}
            placeholder="e.g. PV-12345"
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label htmlFor="company-tax" className="block text-xs font-bold text-gray-700 mb-1">
            Tax / VAT Number
          </label>
          <input
            id="company-tax"
            type="text"
            maxLength={100}
            value={form.taxNumber}
            onChange={(e) => handleChange('taxNumber', e.target.value)}
            placeholder="e.g. TIN-987654"
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label
            htmlFor="company-contact"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Contact Person Name <span className="text-rose-500">*</span>
          </label>
          <input
            id="company-contact"
            type="text"
            maxLength={150}
            value={form.customerName}
            onChange={(e) => handleChange('customerName', e.target.value)}
            placeholder="e.g. Nimal Silva"
            className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.customerName ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
            }`}
          />
          {fieldErrors.customerName && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.customerName}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="company-phone"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Phone Number <span className="text-rose-500">*</span>
          </label>
          <input
            id="company-phone"
            type="text"
            maxLength={50}
            value={form.phone}
            onChange={(e) => handleChange('phone', e.target.value)}
            placeholder="e.g. 0771234567"
            className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.phone ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
            }`}
          />
          {fieldErrors.phone && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.phone}</p>
          )}
        </div>

        <div>
          <label htmlFor="company-email" className="block text-xs font-bold text-gray-700 mb-1">
            Email Address
          </label>
          <input
            id="company-email"
            type="email"
            maxLength={150}
            value={form.email}
            onChange={(e) => handleChange('email', e.target.value)}
            placeholder="fleet@company.lk"
            className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.email ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
            }`}
          />
          {fieldErrors.email && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.email}</p>
          )}
        </div>

        <div>
          <label htmlFor="company-status" className="block text-xs font-bold text-gray-700 mb-1">
            Account Status
          </label>
          <select
            id="company-status"
            value={form.status}
            onChange={(e) => handleChange('status', e.target.value)}
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          >
            <option value="active">Active</option>
            <option value="inactive">Inactive</option>
          </select>
        </div>

        <div className="sm:col-span-2">
          <label htmlFor="company-address" className="block text-xs font-bold text-gray-700 mb-1">
            Address
          </label>
          <input
            id="company-address"
            type="text"
            maxLength={500}
            value={form.address}
            onChange={(e) => handleChange('address', e.target.value)}
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div className="sm:col-span-2">
          <label htmlFor="company-notes" className="block text-xs font-bold text-gray-700 mb-1">
            Notes
          </label>
          <textarea
            id="company-notes"
            rows={2}
            maxLength={1000}
            value={form.notes}
            onChange={(e) => handleChange('notes', e.target.value)}
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
      </div>

      {/* Initial Credit Account Setup (Create Mode Only) */}
      {mode === 'create' && (
        <div className="p-4 rounded-xl bg-[#F6F7F9] border border-gray-200 space-y-4">
          <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-[#0B1849]">
            <CreditCard className="w-4 h-4 text-[#2563EB]" />
            Initial Credit Account Configuration
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label
                htmlFor="company-credit-limit"
                className="block text-xs font-bold text-gray-700 mb-1"
              >
                Credit Limit (LKR)
              </label>
              <input
                id="company-credit-limit"
                type="number"
                step="0.01"
                min="0"
                disabled={!isAdmin}
                value={isAdmin ? form.creditLimit : '0.00'}
                onChange={(e) => handleChange('creditLimit', e.target.value)}
                className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                  !isAdmin ? 'bg-gray-100 text-gray-500 cursor-not-allowed' : 'bg-white'
                } ${fieldErrors.creditLimit ? 'border-rose-400' : 'border-gray-300'}`}
              />
              {!isAdmin && (
                <p className="mt-1 text-[11px] text-gray-500">
                  Only administrators can configure non-zero credit limits.
                </p>
              )}
              {fieldErrors.creditLimit && (
                <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.creditLimit}</p>
              )}
            </div>

            <div>
              <label
                htmlFor="company-payment-terms"
                className="block text-xs font-bold text-gray-700 mb-1"
              >
                Payment Terms
              </label>
              <select
                id="company-payment-terms"
                value={form.paymentTerms}
                onChange={(e) => handleChange('paymentTerms', e.target.value)}
                className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
              >
                <option value="immediate">Immediate Payment (0 Days)</option>
                <option value="7_days">7 Days</option>
                <option value="15_days">15 Days</option>
                <option value="30_days">30 Days</option>
                <option value="custom">Custom Days</option>
              </select>
            </div>

            {form.paymentTerms === 'custom' && (
              <div>
                <label
                  htmlFor="company-custom-days"
                  className="block text-xs font-bold text-gray-700 mb-1"
                >
                  Custom Days (1–365) <span className="text-rose-500">*</span>
                </label>
                <input
                  id="company-custom-days"
                  type="number"
                  min="1"
                  max="365"
                  value={form.customDays}
                  onChange={(e) => handleChange('customDays', e.target.value)}
                  className={`w-full px-3 py-2 text-xs font-mono border rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                    fieldErrors.customDays ? 'border-rose-400' : 'border-gray-300'
                  }`}
                />
                {fieldErrors.customDays && (
                  <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.customDays}</p>
                )}
              </div>
            )}
          </div>
        </div>
      )}

      <div className="pt-4 border-t border-gray-100 flex items-center justify-end gap-3">
        {onCancel && (
          <button
            type="button"
            disabled={submitting}
            onClick={onCancel}
            className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
          >
            Cancel
          </button>
        )}
        <button
          type="submit"
          disabled={submitting}
          className="px-5 py-2.5 bg-[#0B1849] hover:bg-[#15286e] text-white rounded-lg text-xs font-semibold shadow-sm transition-colors disabled:opacity-50"
        >
          {submitting
            ? 'Saving...'
            : submitLabel || (mode === 'edit' ? 'Save Company Profile' : 'Register Company')}
        </button>
      </div>
    </form>
  );
}
