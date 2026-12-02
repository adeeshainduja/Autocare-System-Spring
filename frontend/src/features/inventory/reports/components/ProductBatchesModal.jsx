import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Layers, X } from 'lucide-react';
import { stockReportApi } from '../services/stockReportApi';

export default function ProductBatchesModal({ product, isAdmin, onClose }) {
  const [batches, setBatches] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!product) return;
    let active = true;
    setLoading(true);
    setError('');
    stockReportApi
      .getProductBatches(product.productId)
      .then((data) => {
        if (active) setBatches(data || []);
      })
      .catch((err) => {
        if (active) setError(err.response?.data?.message || 'Unable to load product batches.');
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
            <Layers className="w-5 h-5 text-blue-600" />
            <div>
              <h2 className="text-base font-bold text-gray-900">
                Branch Stock Batches — {product.productName}
              </h2>
              <p className="text-xs text-gray-500">
                {product.sku ? `SKU: ${product.sku}` : 'No SKU'} &bull; Available:{' '}
                {Number(product.availableStock || 0).toLocaleString('en-US')} {product.uomCode || product.uomName}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-gray-400 hover:text-gray-600 hover:bg-gray-100"
            aria-label="Close batches modal"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {error && <div className="p-3 rounded-xl bg-red-50 text-xs text-red-700">{error}</div>}

        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
              <tr>
                <th className="px-3 py-2.5 text-left">Batch #</th>
                <th className="px-3 py-2.5 text-left">GRN #</th>
                <th className="px-3 py-2.5 text-left">Supplier</th>
                <th className="px-3 py-2.5 text-left">Date</th>
                <th className="px-3 py-2.5 text-right">Received</th>
                <th className="px-3 py-2.5 text-right">Remaining</th>
                {isAdmin && <th className="px-3 py-2.5 text-right">Unit Cost</th>}
                {isAdmin && <th className="px-3 py-2.5 text-right">Batch Value</th>}
                <th className="px-3 py-2.5 text-center">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {loading ? (
                <tr>
                  <td colSpan={isAdmin ? 9 : 7} className="px-3 py-6 text-center text-gray-500">
                    Loading batches...
                  </td>
                </tr>
              ) : batches.length === 0 ? (
                <tr>
                  <td colSpan={isAdmin ? 9 : 7} className="px-3 py-6 text-center text-gray-500">
                    No stock batches recorded for this product in the active branch.
                  </td>
                </tr>
              ) : (
                batches.map((b) => (
                  <tr key={b.id}>
                    <td className="px-3 py-2.5 font-semibold text-gray-900">{b.batchNumber}</td>
                    <td className="px-3 py-2.5">
                      {b.grnId ? (
                        <Link to={`/inventory/grns/${b.grnId}`} className="text-blue-600 hover:underline font-medium">
                          {b.grnNumber}
                        </Link>
                      ) : (
                        b.grnNumber
                      )}
                    </td>
                    <td className="px-3 py-2.5 text-gray-700">{b.supplierName}</td>
                    <td className="px-3 py-2.5 text-gray-600">{b.purchaseDate}</td>
                    <td className="px-3 py-2.5 text-right">{Number(b.receivedQuantity).toLocaleString('en-US')}</td>
                    <td className="px-3 py-2.5 text-right font-semibold">{Number(b.remainingQuantity).toLocaleString('en-US')}</td>
                    {isAdmin && (
                      <td className="px-3 py-2.5 text-right">
                        {b.inventoryUnitCost !== null && b.inventoryUnitCost !== undefined
                          ? Number(b.inventoryUnitCost).toLocaleString('en-US', { minimumFractionDigits: 4, maximumFractionDigits: 4 })
                          : '—'}
                      </td>
                    )}
                    {isAdmin && (
                      <td className="px-3 py-2.5 text-right font-semibold">
                        {b.batchValue !== null && b.batchValue !== undefined
                          ? Number(b.batchValue).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
                          : '—'}
                      </td>
                    )}
                    <td className="px-3 py-2.5 text-center">
                      <span
                        className={`inline-flex px-2 py-0.5 rounded-full text-xs font-semibold uppercase ${
                          b.status === 'active'
                            ? 'bg-emerald-100 text-emerald-800'
                            : 'bg-gray-200 text-gray-700'
                        }`}
                      >
                        {b.status}
                      </span>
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
