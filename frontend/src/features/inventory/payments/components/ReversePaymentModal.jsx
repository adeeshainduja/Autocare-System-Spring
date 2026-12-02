import React, { useState } from 'react';
import { RotateCcw, X, AlertCircle } from 'lucide-react';
import { supplierPaymentApi } from '../services/supplierPaymentApi';

export default function ReversePaymentModal({ isOpen, payment, onClose, onSuccess }) {
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (!isOpen || !payment) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (isSubmitting) return;
    if (!reason.trim()) {
      setError('Please enter a reversal reason.');
      return;
    }
    setError('');
    setIsSubmitting(true);
    try {
      const res = await supplierPaymentApi.reversePayment(payment.id, reason.trim(), payment.version ?? null);
      setReason('');
      onSuccess(res);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to reverse payment.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-gray-900/60 flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-xl max-w-md w-full p-6 space-y-4">
        <div className="flex items-center justify-between border-b border-gray-200 pb-3">
          <div className="flex items-center gap-2 text-rose-700">
            <RotateCcw className="w-5 h-5" />
            <h2 className="text-base font-bold">Reverse Payment {payment.paymentNumber}</h2>
          </div>
          <button
            type="button"
            disabled={isSubmitting}
            onClick={onClose}
            className="p-1 rounded-lg text-gray-400 hover:bg-gray-100"
            aria-label="Close reverse dialog"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <p className="text-xs text-gray-600">
          Reversing this payment of{' '}
          <strong className="text-gray-900">
            LKR {Number(payment.amount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </strong>{' '}
          will restore the GRN&apos;s outstanding balance while preserving the original audit record.
        </p>

        {error && (
          <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-red-700 text-xs flex items-start gap-2">
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div>
            <label htmlFor="reversal-reason" className="block text-xs font-semibold text-gray-700 mb-1">
              Reversal Reason <span className="text-red-500">*</span>
            </label>
            <textarea
              id="reversal-reason"
              rows={3}
              maxLength={500}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Explain why this payment is being reversed..."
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
              className="px-4 py-2 rounded-xl text-xs font-semibold bg-rose-600 text-white hover:bg-rose-700 disabled:opacity-50"
            >
              {isSubmitting ? 'Reversing...' : 'Confirm Reversal'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
