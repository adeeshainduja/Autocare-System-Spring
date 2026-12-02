import React, { useEffect, useState } from 'react';
import { History, X } from 'lucide-react';
import { stockReportApi } from '../services/stockReportApi';

export default function PriceHistoryModal({ product, onClose }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!product) return;
    let active = true;
    setLoading(true);
    setError('');
    stockReportApi
      .getProductPriceHistory(product.productId)
      .then((res) => {
        if (active) setData(res);
      })
      .catch((err) => {
        if (active) setError(err.response?.data?.message || 'Unable to load purchase price history.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [product]);

  if (!product) return null;

  return (
    <div className="fixed inset-0 z-50 bg-gray-900/60 flex items-center justify-center p-4 overflow-y-auto">
      <div className="bg-white rounded-2xl shadow-xl max-w-4xl w-full p-6 space-y-4">
        <div className="flex items-center justify-between border-b border-gray-200 pb-3">
          <div className="flex items-center gap-2">
            <History className="w-5 h-5 text-blue-600" />
            <div>
              <h2 className="text-base font-bold text-gray-900">
                Purchase Price History — {product.productName}
              </h2>
              <p className="text-xs text-gray-500">
                Current Selling Price: LKR{' '}
                {Number(data?.currentSellingPrice ?? product.sellingPrice ?? 0).toLocaleString('en-US', {
                  minimumFractionDigits: 2,
                  maximumFractionDigits: 2,
                })}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-gray-400 hover:text-gray-600 hover:bg-gray-100"
            aria-label="Close price history modal"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {error && <div className="p-3 rounded-xl bg-red-50 text-xs text-red-700">{error}</div>}

        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
              <tr>
                <th className="px-3 py-2.5 text-left">Purchase Date</th>
                <th className="px-3 py-2.5 text-left">GRN #</th>
                <th className="px-3 py-2.5 text-left">Supplier</th>
                <th className="px-3 py-2.5 text-right">Received Qty</th>
                <th className="px-3 py-2.5 text-right">Purchase Price (LKR)</th>
                <th className="px-3 py-2.5 text-right">Effective Unit Cost</th>
                <th className="px-3 py-2.5 text-right">Selling Snapshot</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {loading ? (
                <tr>
                  <td colSpan={7} className="px-3 py-6 text-center text-gray-500">
                    Loading price history...
                  </td>
                </tr>
              ) : !data?.history || data.history.length === 0 ? (
                <tr>
                  <td colSpan={7} className="px-3 py-6 text-center text-gray-500">
                    No purchase price history recorded in the active branch.
                  </td>
                </tr>
              ) : (
                data.history.map((h) => (
                  <tr key={h.batchId}>
                    <td className="px-3 py-2.5 text-gray-700">{h.purchaseDate}</td>
                    <td className="px-3 py-2.5 font-medium text-blue-700">{h.grnNumber}</td>
                    <td className="px-3 py-2.5 text-gray-800">{h.supplierName}</td>
                    <td className="px-3 py-2.5 text-right">{Number(h.receivedQuantity).toLocaleString('en-US')}</td>
                    <td className="px-3 py-2.5 text-right font-semibold">
                      {Number(h.purchasePrice).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                    </td>
                    <td className="px-3 py-2.5 text-right text-emerald-700 font-semibold">
                      {Number(h.effectiveUnitCost).toLocaleString('en-US', { minimumFractionDigits: 4, maximumFractionDigits: 4 })}
                    </td>
                    <td className="px-3 py-2.5 text-right text-gray-600">
                      {h.sellingPriceAtReceipt !== null && h.sellingPriceAtReceipt !== undefined
                        ? Number(h.sellingPriceAtReceipt).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
                        : '—'}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
