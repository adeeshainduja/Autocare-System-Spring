import React, { useState, useEffect } from 'react';
import { z } from 'zod';
import { AlertCircle } from 'lucide-react';

const creditSchema = z
  .object({
    creditLimit: z.coerce
      .number({ invalid_type_error: 'Credit limit must be a valid number.' })
      .min(0, 'Credit limit cannot be negative.'),
    paymentTerms: z.enum(['immediate', '7_days', '15_days', '30_days', 'custom']),
    customDays: z.union([z.literal(''), z.coerce.number().int().min(1).max(365)]).optional(),
    status: z.enum(['active', 'suspended', 'closed']),
    notes: z.string().trim().max(1000, 'Notes must not exceed 1000 characters.').optional().default(''),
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

export default function CreditAccountForm({ creditAccount, onSubmit, onCancel }) {
  const [form, setForm] = useState({
    creditLimit: '0.00',
    paymentTerms: '30_days',
    customDays: '',
    status: 'active',
    notes: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (creditAccount) {
      setForm({
        creditLimit: String(creditAccount.creditLimit ?? '0.00'),
        paymentTerms: creditAccount.paymentTermsCode || '30_days',
        customDays:
          creditAccount.paymentTermsCode === 'custom'
            ? String(creditAccount.paymentTermsDays ?? '')
            : '',
        status: creditAccount.status || 'active',
        notes: creditAccount.notes || '',
      });
    }
    setFieldErrors({});
    setSubmitError('');
  }, [creditAccount]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');

    const parsed = creditSchema.safeParse(form);
    if (!parsed.success) {
      const next = {};
      parsed.error.issues.forEach((issue) => {
        const key = issue.path[0];
        if (key && !next[key]) next[key] = issue.message;
      });
      setFieldErrors(next);
      return;
    }

    const v = parsed.data;
    setSubmitting(true);
    try {
      await onSubmit({
        creditLimit: Number(v.creditLimit),
        paymentTerms: v.paymentTerms,
        customDays: v.paymentTerms === 'custom' ? Number(v.customDays) : null,
        status: v.status,
        notes: v.notes || null,
      });
    } catch (err) {
      setSubmitError(
        err.response?.status === 403
          ? 'Only administrators can update credit configuration.'
          : err.response?.data?.message || 'Failed to update credit configuration.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      {submitError && (
        <div
          role="alert"
          className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 flex-shrink-0" />
          <span>{submitError}</span>
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="credit-limit-input" className="block text-xs font-bold text-gray-700 mb-1">
            Credit Limit (LKR) <span className="text-rose-500">*</span>
          </label>
          <input
            id="credit-limit-input"
            type="number"
            step="0.01"
            min="0"
            value={form.creditLimit}
            onChange={(e) => {
              setForm({ ...form, creditLimit: e.target.value });
              setFieldErrors({ ...fieldErrors, creditLimit: '' });
            }}
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
          {fieldErrors.creditLimit && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.creditLimit}</p>
          )}
        </div>

        <div>
          <label htmlFor="credit-status-select" className="block text-xs font-bold text-gray-700 mb-1">
            Credit Account Status <span className="text-rose-500">*</span>
          </label>
          <select
            id="credit-status-select"
            value={form.status}
            onChange={(e) => setForm({ ...form, status: e.target.value })}
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          >
            <option value="active">Active</option>
            <option value="suspended">Suspended</option>
            <option value="closed">Closed</option>
          </select>
        </div>

        <div>
          <label htmlFor="credit-terms-select" className="block text-xs font-bold text-gray-700 mb-1">
            Payment Terms <span className="text-rose-500">*</span>
          </label>
          <select
            id="credit-terms-select"
            value={form.paymentTerms}
            onChange={(e) => setForm({ ...form, paymentTerms: e.target.value })}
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
            <label htmlFor="credit-custom-days" className="block text-xs font-bold text-gray-700 mb-1">
              Custom Days (1–365) <span className="text-rose-500">*</span>
            </label>
            <input
              id="credit-custom-days"
              type="number"
              min="1"
              max="365"
              value={form.customDays}
              onChange={(e) => setForm({ ...form, customDays: e.target.value })}
              className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
            />
            {fieldErrors.customDays && (
              <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.customDays}</p>
            )}
          </div>
        )}
      </div>

      <div>
        <label htmlFor="credit-notes" className="block text-xs font-bold text-gray-700 mb-1">
          Credit Notes
        </label>
        <textarea
          id="credit-notes"
          rows={2}
          maxLength={1000}
          value={form.notes}
          onChange={(e) => setForm({ ...form, notes: e.target.value })}
          className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
        />
      </div>

      <div className="flex justify-end gap-3 pt-2">
        <button
          type="button"
          disabled={submitting}
          onClick={onCancel}
          className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50"
        >
          Cancel
        </button>
        <button
          type="submit"
          disabled={submitting}
          className="px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white rounded-lg text-xs font-semibold disabled:opacity-50"
        >
          {submitting ? 'Saving...' : 'Save Credit Configuration'}
        </button>
      </div>
    </form>
  );
}
