import React from 'react';
import { Printer, X } from 'lucide-react';

export default function GrnPrintView({ grn, onClose }) {
  if (!grn) return null;

  return (
    <div className="fixed inset-0 z-50 bg-gray-900/60 flex items-center justify-center p-4 overflow-y-auto print:static print:bg-white print:p-0">
      <div className="bg-white rounded-2xl shadow-xl max-w-4xl w-full p-8 print:shadow-none print:rounded-none print:max-w-none">
        <div className="flex items-center justify-between border-b border-gray-200 pb-4 mb-6 print:hidden">
          <h2 className="text-lg font-bold text-gray-900">Print Preview — {grn.grnNumber}</h2>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => window.print()}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg text-sm font-semibold bg-blue-600 text-white hover:bg-blue-700"
            >
              <Printer className="w-4 h-4" />
              Print Document
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-2 rounded-lg text-gray-500 hover:bg-gray-100"
              aria-label="Close print view"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        <div className="flex justify-between items-start mb-6">
          <div>
            <h1 className="text-2xl font-bold text-gray-900">GOODS RECEIVED NOTE</h1>
            <p className="text-sm text-gray-600 mt-1">AutoCare Enterprise Workshop System</p>
            <p className="text-sm text-gray-600">
              Branch: <span className="font-semibold text-gray-900">{grn.branchName}</span> ({grn.branchCode})
            </p>
          </div>
          <div className="text-right text-sm">
            <div className="text-lg font-bold text-gray-900">{grn.grnNumber}</div>
            <div className="text-gray-600 mt-1">Status: <span className="uppercase font-semibold">{grn.status}</span></div>
            <div className="text-gray-600">Received Date: {grn.receivedDate}</div>
            {grn.status === 'confirmed' && grn.postedAt && (
              <div className="text-gray-600 text-xs mt-0.5">
                Posted: {new Date(grn.postedAt).toLocaleString()} {grn.postedByName ? `by ${grn.postedByName}` : ''}
              </div>
            )}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-4 bg-gray-50 rounded-xl p-4 mb-6 text-sm">
          <div>
            <div className="text-xs font-semibold text-gray-500 uppercase">Supplier</div>
            <div className="font-semibold text-gray-900 mt-0.5">{grn.supplierName}</div>
          </div>
          <div>
            <div className="text-xs font-semibold text-gray-500 uppercase">Supplier Invoice #</div>
            <div className="font-semibold text-gray-900 mt-0.5">{grn.supplierInvoiceNumber || 'N/A'}</div>
          </div>
        </div>

        <table className="min-w-full divide-y divide-gray-200 text-sm mb-6">
          <thead className="bg-gray-100">
            <tr>
              <th className="px-3 py-2 text-left font-semibold text-gray-700">#</th>
              <th className="px-3 py-2 text-left font-semibold text-gray-700">Product</th>
              <th className="px-3 py-2 text-center font-semibold text-gray-700">UOM</th>
              <th className="px-3 py-2 text-right font-semibold text-gray-700">Purchased</th>
              <th className="px-3 py-2 text-right font-semibold text-gray-700">Free</th>
              <th className="px-3 py-2 text-right font-semibold text-gray-700">Unit Price</th>
              <th className="px-3 py-2 text-right font-semibold text-gray-700">Line Total</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {(grn.items || []).map((item, idx) => (
              <tr key={item.id || idx}>
                <td className="px-3 py-2 text-gray-600">{idx + 1}</td>
                <td className="px-3 py-2 font-medium text-gray-900">
                  {item.productName}
                  {item.productSku ? <span className="ml-1.5 text-xs text-gray-500">({item.productSku})</span> : null}
                </td>
                <td className="px-3 py-2 text-center text-gray-700">{item.uomCode || item.uomName}</td>
                <td className="px-3 py-2 text-right">{Number(item.purchaseQuantity).toLocaleString('en-US')}</td>
                <td className="px-3 py-2 text-right">{Number(item.freeQuantity || 0).toLocaleString('en-US')}</td>
                <td className="px-3 py-2 text-right">
                  {Number(item.purchaseUnitPrice).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                </td>
                <td className="px-3 py-2 text-right font-semibold">
                  {Number(item.lineTotal).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                </td>
              </tr>
            ))}
          </tbody>
        </table>

        <div className="flex justify-between items-start border-t border-gray-200 pt-4 text-sm">
          <div className="max-w-md text-gray-600">
            <span className="font-semibold text-gray-800">Notes:</span> {grn.notes || 'None'}
          </div>
          <div className="text-right">
            <div className="text-xs text-gray-500 uppercase font-semibold">Total Amount</div>
            <div className="text-xl font-bold text-gray-900">
              LKR {Number(grn.totalAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
          </div>
        </div>

        {grn.status === 'confirmed' && grn.batches && grn.batches.length > 0 && (
          <div className="mt-6 pt-4 border-t border-gray-200">
            <h3 className="text-xs font-bold uppercase text-gray-700 mb-2">Posted Stock Batches</h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-xs">
              {grn.batches.map((b) => (
                <div key={b.id} className="bg-gray-50 rounded-lg px-3 py-2 border border-gray-200 flex justify-between">
                  <span className="font-semibold text-gray-900">{b.batchNumber}</span>
                  <span className="text-gray-600">
                    {b.productName} — Qty: {Number(b.receivedQuantity).toLocaleString('en-US')}
                  </span>
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
