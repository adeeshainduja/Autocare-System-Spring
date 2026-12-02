import React from 'react';
import { Printer, X } from 'lucide-react';

export default function PaymentReceiptModal({ payment, onClose }) {
  if (!payment) return null;

  return (
    <div className="fixed inset-0 z-50 bg-gray-900/60 flex items-center justify-center p-4 overflow-y-auto print:static print:bg-white print:p-0">
      <div className="bg-white rounded-2xl shadow-xl max-w-xl w-full p-8 print:shadow-none print:rounded-none print:max-w-none">
        <div className="flex items-center justify-between border-b border-gray-200 pb-4 mb-6 print:hidden">
          <h2 className="text-base font-bold text-gray-900">Payment Voucher — {payment.paymentNumber}</h2>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => window.print()}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700"
            >
              <Printer className="w-4 h-4" />
              Print Voucher
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-1.5 rounded-lg text-gray-500 hover:bg-gray-100"
              aria-label="Close receipt modal"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        <div className="flex justify-between items-start mb-6">
          <div>
            <h1 className="text-xl font-bold text-gray-900">SUPPLIER PAYMENT VOUCHER</h1>
            <p className="text-xs text-gray-600 mt-1">AutoCare Enterprise Workshop System</p>
            <p className="text-xs text-gray-600">
              Branch: <span className="font-semibold text-gray-900">{payment.branchName}</span> ({payment.branchCode})
            </p>
          </div>
          <div className="text-right text-sm">
            <div className="font-bold text-gray-900">{payment.paymentNumber}</div>
            <div className="text-xs text-gray-600 mt-0.5">Date: {payment.paymentDate}</div>
            <span
              className={`inline-block mt-1 px-2 py-0.5 rounded-full text-[11px] font-semibold uppercase ${
                payment.status === 'reversed'
                  ? 'bg-rose-100 text-rose-800'
                  : 'bg-emerald-100 text-emerald-800'
              }`}
            >
              {payment.status}
            </span>
          </div>
        </div>

        <div className="bg-gray-50 rounded-xl p-4 space-y-2.5 text-sm mb-6">
          <div className="flex justify-between">
            <span className="text-gray-600">Supplier</span>
            <span className="font-semibold text-gray-900">{payment.supplierName}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600">GRN Reference</span>
            <span className="font-semibold text-gray-900">{payment.grnNumber}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600">Payment Method</span>
            <span className="font-semibold text-gray-900 uppercase">{payment.paymentMethod?.replace('_', ' ')}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600">Reference #</span>
            <span className="font-medium text-gray-900">{payment.referenceNumber || '—'}</span>
          </div>
          <div className="flex justify-between pt-2 border-t border-gray-200 text-base">
            <span className="font-bold text-gray-900">Amount Paid</span>
            <span className="font-bold text-gray-900">
              LKR {Number(payment.amount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </span>
          </div>
        </div>

        {payment.status === 'reversed' && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-800 mb-4">
            <strong>Reversed:</strong> {payment.reversalReason} ({payment.reversedByName || 'Admin'})
          </div>
        )}

        <div className="text-xs text-gray-500 flex justify-between pt-3 border-t border-gray-200">
          <span>Recorded by: {payment.createdByName || 'System'}</span>
          <span>Notes: {payment.notes || 'None'}</span>
        </div>
      </div>
    </div>
  );
}
