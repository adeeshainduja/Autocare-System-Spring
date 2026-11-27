import React, { useState, useEffect } from 'react';
import { z } from 'zod';
import { AlertCircle, Building2, User } from 'lucide-react';

const customerSchema = z
  .object({
    customerName: z
      .string()
      .trim()
      .min(1, 'Customer Name is required.')
      .max(150, 'Customer Name must not exceed 150 characters.'),
    phone: z
      .string()
      .trim()
      .min(1, 'Phone number is required.')
      .max(50, 'Phone number must not exceed 50 characters.'),
    email: z
      .string()
      .trim()
      .max(150, 'Email must not exceed 150 characters.')
      .refine((val) => val === '' || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(val), {
        message: 'Please enter a valid email address.',
      }),
    customerType: z.enum(['individual', 'company']),
    companyName: z
      .string()
      .trim()
      .max(150, 'Company Name must not exceed 150 characters.')
      .optional()
      .default(''),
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
    smsConsent: z.boolean().default(true),
  })
  .superRefine((data, ctx) => {
    if (data.customerType === 'company' && !data.companyName.trim()) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['companyName'],
        message: 'Company Name is required when customer type is Company.',
      });
    }
  });

const EMPTY_FORM = {
  customerName: '',
  phone: '',
  email: '',
  customerType: 'individual',
  companyName: '',
  registrationNumber: '',
  taxNumber: '',
  address: '',
  notes: '',
  smsConsent: true,
};

export default function CustomerForm({
  initialData = null,
  mode = 'create',
  onSubmit,
  onCancel,
  submitLabel,
}) {
  const [form, setForm] = useState(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (initialData) {
      setForm({
        customerName: initialData.customerName || '',
        phone: initialData.phone || '',
        email: initialData.email || '',
        customerType: initialData.customerType || 'individual',
        companyName: initialData.companyName || '',
        registrationNumber: initialData.registrationNumber || '',
        taxNumber: initialData.taxNumber || '',
        address: initialData.address || '',
        notes: initialData.notes || '',
        smsConsent: initialData.smsConsent ?? true,
      });
    } else {
      setForm(EMPTY_FORM);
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

    const parsed = customerSchema.safeParse(form);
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
      customerName: v.customerName,
      phone: v.phone,
      email: v.email || null,
      customerType: v.customerType,
      companyName: v.customerType === 'company' ? v.companyName || null : null,
      registrationNumber: v.customerType === 'company' ? v.registrationNumber || null : null,
      taxNumber: v.customerType === 'company' ? v.taxNumber || null : null,
      address: v.address || null,
      notes: v.notes || null,
      smsConsent: v.smsConsent,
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

      if (err.response?.status === 403) {
        setSubmitError('You do not have permission to perform this customer operation.');
      } else {
        setSubmitError(data?.message || 'Unable to save customer profile. Please check your inputs.');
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

      {/* Customer Type Selector */}
      <div>
        <span className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-2">
          Customer Type <span className="text-rose-500">*</span>
        </span>
        <div className="grid grid-cols-2 gap-3">
          <button
            type="button"
            onClick={() => handleChange('customerType', 'individual')}
            className={`flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl border text-xs font-semibold transition-colors ${
              form.customerType === 'individual'
                ? 'border-[#2563EB] bg-blue-50 text-[#0B1849]'
                : 'border-gray-300 bg-white text-gray-600 hover:bg-gray-50'
            }`}
          >
            <User className="w-4 h-4" />
            Individual
          </button>
          <button
            type="button"
            onClick={() => handleChange('customerType', 'company')}
            className={`flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl border text-xs font-semibold transition-colors ${
              form.customerType === 'company'
                ? 'border-[#2563EB] bg-blue-50 text-[#0B1849]'
                : 'border-gray-300 bg-white text-gray-600 hover:bg-gray-50'
            }`}
          >
            <Building2 className="w-4 h-4" />
            Corporate / Company
          </button>
        </div>
      </div>

      {/* Company Fields */}
      {form.customerType === 'company' && (
        <div className="p-4 rounded-xl bg-blue-50/40 border border-blue-100 space-y-4">
          <div>
            <label
              htmlFor="customer-company-name"
              className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
            >
              Company Name <span className="text-rose-500">*</span>
            </label>
            <input
              id="customer-company-name"
              name="companyName"
              type="text"
              maxLength={150}
              value={form.companyName}
              onChange={(e) => handleChange('companyName', e.target.value)}
              placeholder="e.g. Ceylon Logistics Ltd"
              className={`w-full px-3 py-2 text-xs border rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.companyName ? 'border-rose-400' : 'border-gray-300'
              }`}
            />
            {fieldErrors.companyName && (
              <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.companyName}</p>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label
                htmlFor="customer-reg-number"
                className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
              >
                Registration Number <span className="text-gray-400 font-normal normal-case">(Optional)</span>
              </label>
              <input
                id="customer-reg-number"
                name="registrationNumber"
                type="text"
                maxLength={100}
                value={form.registrationNumber}
                onChange={(e) => handleChange('registrationNumber', e.target.value)}
                placeholder="e.g. PV-12345"
                className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
              />
            </div>

            <div>
              <label
                htmlFor="customer-tax-number"
                className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
              >
                Tax / VAT Number <span className="text-gray-400 font-normal normal-case">(Optional)</span>
              </label>
              <input
                id="customer-tax-number"
                name="taxNumber"
                type="text"
                maxLength={100}
                value={form.taxNumber}
                onChange={(e) => handleChange('taxNumber', e.target.value)}
                placeholder="e.g. TIN-987654"
                className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
              />
            </div>
          </div>
        </div>
      )}

      {/* Primary Identity & Contact */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label
            htmlFor="customer-name"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            {form.customerType === 'company' ? 'Contact Person Name' : 'Customer Full Name'}{' '}
            <span className="text-rose-500">*</span>
          </label>
          <input
            id="customer-name"
            name="customerName"
            type="text"
            maxLength={150}
            required
            value={form.customerName}
            onChange={(e) => handleChange('customerName', e.target.value)}
            placeholder="e.g. Kasun Perera"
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
            htmlFor="customer-phone"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Mobile / Phone Number <span className="text-rose-500">*</span>
          </label>
          <input
            id="customer-phone"
            name="phone"
            type="text"
            maxLength={50}
            required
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
      </div>

      {/* Email & Address */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label
            htmlFor="customer-email"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Email Address <span className="text-gray-400 font-normal normal-case">(Optional)</span>
          </label>
          <input
            id="customer-email"
            name="email"
            type="email"
            maxLength={150}
            value={form.email}
            onChange={(e) => handleChange('email', e.target.value)}
            placeholder="e.g. customer@example.com"
            className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.email ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
            }`}
          />
          {fieldErrors.email && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.email}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="customer-address"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Address <span className="text-gray-400 font-normal normal-case">(Optional)</span>
          </label>
          <input
            id="customer-address"
            name="address"
            type="text"
            maxLength={500}
            value={form.address}
            onChange={(e) => handleChange('address', e.target.value)}
            placeholder="e.g. 124 Galle Road, Colombo 03"
            className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.address ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
            }`}
          />
          {fieldErrors.address && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.address}</p>
          )}
        </div>
      </div>

      {/* Notes */}
      <div>
        <label
          htmlFor="customer-notes"
          className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
        >
          Customer Notes <span className="text-gray-400 font-normal normal-case">(Optional)</span>
        </label>
        <textarea
          id="customer-notes"
          name="notes"
          rows={2}
          maxLength={1000}
          value={form.notes}
          onChange={(e) => handleChange('notes', e.target.value)}
          placeholder="Preferences, contact instructions, etc."
          className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
            fieldErrors.notes ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
          }`}
        />
        {fieldErrors.notes && (
          <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.notes}</p>
        )}
      </div>

      {/* SMS Consent */}
      <div className="flex items-center gap-2">
        <input
          id="customer-sms-consent"
          name="smsConsent"
          type="checkbox"
          checked={form.smsConsent}
          onChange={(e) => handleChange('smsConsent', e.target.checked)}
          className="h-4 w-4 rounded border-gray-300 text-[#2563EB] focus:ring-[#2563EB]"
        />
        <label htmlFor="customer-sms-consent" className="text-xs font-medium text-gray-700">
          Customer consents to receive SMS service reminders and invoice notifications
        </label>
      </div>

      {/* Form Actions */}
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
            : submitLabel || (mode === 'edit' ? 'Update Customer' : 'Register Customer')}
        </button>
      </div>
    </form>
  );
}
