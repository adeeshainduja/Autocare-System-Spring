import React, { useState } from 'react';
import { z } from 'zod';
import { X, CreditCard, AlertCircle } from 'lucide-react';
import { supplierPaymentApi } from '../services/supplierPaymentApi';

const PAYMENT_METHODS = [
  { value: 'cash', label: 'Cash' },
  { value: 'bank_transfer', label: 'Bank Transfer' },
  { value: 'cheque', label: 'Cheque' },
  { value: 'card', label: 'Card' },
];

export default function RecordPaymentModal({
  isOpen,
  grn,
  onClose,
  onSuccess,
}) {
  const outstanding = Number(grn?.outstandingAmount ?? 0);
  const [paymentDate, setPaymentDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [amount, setAmount] = useState(() => (outstanding > 0 ? outstanding.toFixed(2) : ''));
  const [paymentMethod, setPaymentMethod] = useState('bank_transfer');
  const [referenceNumber, setReferenceNumber] = useState('');
  const [notes, setNotes] = useState('');
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (!isOpen || !grn) return null;

  const schema = z.object({
    paymentDate: z.string().min(1, 'Payment date is required.'),
    amount: z
      .number({ invalid_type_error: 'Enter a valid payment amount.' })
      .positive('Payment amount must be greater than zero.')
      .max(outstanding + 0.0001, `Payment amount cannot exceed outstanding balance (LKR ${outstanding.toFixed(2)}).`),
    paymentMethod: z.enum(['cash', 'bank_transfer', 'cheque', 'card']),
    referenceNumber: z.string().max(100, 'Reference number must not exceed 100 characters.').optional(),
    notes: z.string().max(1000, 'Notes must not exceed 1000 characters.').optional(),
  });

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (isSubmitting) return;

    const parsed = schema.safeParse({
      paymentDate,
      amount: Number(amount),
      paymentMethod,
      referenceNumber,
      notes,
    });

    if (!parsed.success) {
      const nextErrors = {};
      parsed.error.issues.forEach((issue) => {
        nextErrors[issue.path[0]] = issue.message;
      });
      setErrors(nextErrors);
      return;
    }

    setErrors({});
    setServerError('');
    setIsSubmitting(true);
    try {
      const res = await supplierPaymentApi.recordPayment(grn.id, {
        paymentDate,
        amount: Number(Number(amount).toFixed(2)),
        paymentMethod,
        referenceNumber: referenceNumber.trim() || null,
        notes: notes.trim() || null,
      });
      onSuccess(res);
    } catch (err) {
      setServerError(
        err.response?.data?.message || 'Unable to record supplier payment. Please verify and try again.'
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-gray-900/60 flex items-center justify-center p-4 overflow-y-auto">
      <div className="bg-white rounded-2xl shadow-xl max-w-lg w-full p-6 space-y-5">
        <div className="flex items-center justify-between border-b border-gray-200 pb-3">
          <div className="flex items-center gap-2">
            <CreditCard className="w-5 h-5 text-blue-600" />
            <h2 className="text-lg font-bold text-gray-900">Record Supplier Payment</h2>
          </div>
          <button
            type="button"
            disabled={isSubmitting}
            onClick={onClose}
            className="p-1.5 rounded-lg text-gray-400 hover:text-gray-600 hover:bg-gray-100"
            aria-label="Close payment modal"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="bg-gray-50 rounded-xl p-3.5 text-sm flex items-center justify-between">
          <div>
            <div className="font-semibold text-gray-900">{grn.grnNumber}</div>
            <div className="text-xs text-gray-600">{grn.supplierName}</div>
          </div>
          <div className="text-right">
            <div className="text-xs text-gray-500 uppercase font-semibold">Outstanding</div>
            <div className="text-base font-bold text-rose-700">
              LKR {outstanding.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
          </div>
        </div>

        {serverError && (
          <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-red-700 text-xs flex items-start gap-2">
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{serverError}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label htmlFor="spay-date" className="block text-xs font-semibold text-gray-700 mb-1">
                Payment Date <span className="text-red-500">*</span>
              </label>
              <input
                id="spay-date"
                type="date"
                value={paymentDate}
                onChange={(e) => setPaymentDate(e.target.value)}
                disabled={isSubmitting}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
              {errors.paymentDate && <p className="mt-1 text-xs text-red-600">{errors.paymentDate}</p>}
            </div>

            <div>
              <label htmlFor="spay-amount" className="block text-xs font-semibold text-gray-700 mb-1">
                Amount (LKR) <span className="text-red-500">*</span>
              </label>
              <input
                id="spay-amount"
                type="number"
                step="0.01"
                min="0.01"
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                disabled={isSubmitting}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg text-right font-semibold"
              />
              {errors.amount && <p className="mt-1 text-xs text-red-600">{errors.amount}</p>}
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label htmlFor="spay-method" className="block text-xs font-semibold text-gray-700 mb-1">
                Payment Method <span className="text-red-500">*</span>
              </label>
              <select
                id="spay-method"
                value={paymentMethod}
                onChange={(e) => setPaymentMethod(e.target.value)}
                disabled={isSubmitting}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              >
                {PAYMENT_METHODS.map((m) => (
                  <option key={m.value} value={m.value}>
                    {m.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="spay-ref" className="block text-xs font-semibold text-gray-700 mb-1">
                Reference / Cheque #
              </label>
              <input
                id="spay-ref"
                type="text"
                maxLength={100}
                value={referenceNumber}
                onChange={(e) => setReferenceNumber(e.target.value)}
                placeholder="e.g. CHQ-44102"
                disabled={isSubmitting}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>
          </div>

          <div>
            <label htmlFor="spay-notes" className="block text-xs font-semibold text-gray-700 mb-1">
              Notes
            </label>
            <textarea
              id="spay-notes"
              rows={2}
              maxLength={1000}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              disabled={isSubmitting}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            />
          </div>

          <div className="flex justify-end gap-2 pt-2 border-t border-gray-200">
            <button
              type="button"
              disabled={isSubmitting}
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-xs font-semibold bg-gray-100 text-gray-700 hover:bg-gray-200"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {isSubmitting ? 'Recording...' : 'Submit Payment'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
