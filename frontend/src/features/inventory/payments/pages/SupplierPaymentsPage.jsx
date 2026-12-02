import React, { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CreditCard, Search, Filter, FileText, RotateCcw } from 'lucide-react';
import { useAuth } from '../../../../context/AuthContext';
import { supplierPaymentApi } from '../services/supplierPaymentApi';
import { supplierApi } from '../../suppliers/services/supplierApi';
import ReversePaymentModal from '../components/ReversePaymentModal';
import PaymentReceiptModal from '../components/PaymentReceiptModal';

export default function SupplierPaymentsPage() {
  const { isAdmin } = useAuth();
  const [searchParams] = useSearchParams();

  const [payments, setPayments] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [summary, setSummary] = useState({
    completedTotalAmount: 0,
    completedCount: 0,
    reversedCount: 0,
  });
  const [pagination, setPagination] = useState({ number: 0, totalPages: 0, totalElements: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [search, setSearch] = useState('');
  const [supplierId, setSupplierId] = useState(searchParams.get('supplierId') || '');
  const [status, setStatus] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('');
  const [page, setPage] = useState(0);

  const [selectedReceipt, setSelectedReceipt] = useState(null);
  const [selectedReverse, setSelectedReverse] = useState(null);

  useEffect(() => {
    let active = true;
    supplierApi
      .listSuppliers({ page: 0, size: 100, sort: 'name,asc' })
      .then((res) => {
        if (active) setSuppliers(res?.content || []);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const loadPayments = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await supplierPaymentApi.listPayments({
        search,
        supplierId,
        status,
        paymentMethod,
        page,
        size: 10,
      });
      setPayments(data?.content || []);
      setSummary({
        completedTotalAmount: data?.completedTotalAmount ?? 0,
        completedCount: data?.completedCount ?? 0,
        reversedCount: data?.reversedCount ?? 0,
      });
      setPagination({
        number: data?.number ?? 0,
        totalPages: data?.totalPages ?? 0,
        totalElements: data?.totalElements ?? 0,
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load supplier payments.');
    } finally {
      setLoading(false);
    }
  }, [search, supplierId, status, paymentMethod, page]);

  useEffect(() => {
    loadPayments();
  }, [loadPayments]);

  const handleReset = () => {
    setSearch('');
    setSupplierId('');
    setStatus('');
    setPaymentMethod('');
    setPage(0);
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2.5">
            <CreditCard className="w-7 h-7 text-blue-600" />
            Supplier Payments (Accounts Payable)
          </h1>
          <p className="text-sm text-gray-600 mt-1">
            Branch-scoped supplier payment ledger with full reversal auditability.
          </p>
        </div>
        <Link
          to="/inventory/grns"
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-semibold bg-blue-600 text-white hover:bg-blue-700"
        >
          View Confirmed GRNs
        </Link>
      </div>

      {/* Summary Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Branch Completed Payments</div>
          <div className="text-2xl font-bold text-emerald-700 mt-1">
            LKR {Number(summary.completedTotalAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
        </div>
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Completed Transactions</div>
          <div className="text-2xl font-bold text-gray-900 mt-1">{summary.completedCount}</div>
        </div>
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Reversed Payments</div>
          <div className="text-2xl font-bold text-rose-600 mt-1">{summary.reversedCount}</div>
        </div>
      </div>

      {/* Filters */}
      <div className="bg-white rounded-2xl border border-gray-200 p-4 shadow-sm">
        <div className="grid grid-cols-1 md:grid-cols-5 gap-3 items-end">
          <div className="md:col-span-2">
            <label className="block text-xs font-semibold text-gray-600 mb-1">Search</label>
            <div className="relative">
              <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5" />
              <input
                type="text"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder="Payment #, GRN #, supplier, ref #..."
                className="w-full pl-9 pr-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-600 mb-1">Supplier</label>
            <select
              value={supplierId}
              onChange={(e) => {
                setSupplierId(e.target.value);
                setPage(0);
              }}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            >
              <option value="">All Suppliers</option>
              {suppliers.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-600 mb-1">Status</label>
            <select
              value={status}
              onChange={(e) => {
                setStatus(e.target.value);
                setPage(0);
              }}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            >
              <option value="">All</option>
              <option value="completed">Completed</option>
              <option value="reversed">Reversed</option>
            </select>
          </div>

          <div className="flex items-end gap-2">
            <div className="flex-1">
              <label className="block text-xs font-semibold text-gray-600 mb-1">Method</label>
              <select
                value={paymentMethod}
                onChange={(e) => {
                  setPaymentMethod(e.target.value);
                  setPage(0);
                }}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              >
                <option value="">All</option>
                <option value="cash">Cash</option>
                <option value="bank_transfer">Bank Transfer</option>
                <option value="cheque">Cheque</option>
                <option value="card">Card</option>
              </select>
            </div>
            <button
              type="button"
              onClick={handleReset}
              className="px-3 py-2 text-xs font-semibold text-gray-600 bg-gray-100 hover:bg-gray-200 rounded-lg"
              title="Reset filters"
            >
              <Filter className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-sm text-red-700">{error}</div>
      )}

      {/* Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
              <tr>
                <th className="px-4 py-3 text-left">Payment #</th>
                <th className="px-4 py-3 text-left">Date</th>
                <th className="px-4 py-3 text-left">Supplier</th>
                <th className="px-4 py-3 text-left">GRN #</th>
                <th className="px-4 py-3 text-left">Method</th>
                <th className="px-4 py-3 text-right">Amount (LKR)</th>
                <th className="px-4 py-3 text-center">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {loading ? (
                <tr>
                  <td colSpan={8} className="px-4 py-8 text-center text-gray-500">
                    Loading supplier payments...
                  </td>
                </tr>
              ) : payments.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-8 text-center text-gray-500">
                    No supplier payments found for the active branch.
                  </td>
                </tr>
              ) : (
                payments.map((p) => (
                  <tr key={p.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-semibold text-gray-900">{p.paymentNumber}</td>
                    <td className="px-4 py-3 text-gray-700">{p.paymentDate}</td>
                    <td className="px-4 py-3 font-medium text-gray-900">{p.supplierName}</td>
                    <td className="px-4 py-3">
                      <Link to={`/inventory/grns/${p.grnId}`} className="text-blue-600 hover:underline font-medium">
                        {p.grnNumber}
                      </Link>
                    </td>
                    <td className="px-4 py-3 text-xs uppercase text-gray-700">{p.paymentMethod?.replace('_', ' ')}</td>
                    <td className="px-4 py-3 text-right font-semibold text-gray-900">
                      {Number(p.amount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                    </td>
                    <td className="px-4 py-3 text-center">
                      <span
                        className={`inline-flex px-2 py-0.5 rounded-full text-xs font-semibold uppercase ${
                          p.status === 'reversed'
                            ? 'bg-rose-100 text-rose-800'
                            : 'bg-emerald-100 text-emerald-800'
                        }`}
                      >
                        {p.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right space-x-2">
                      <button
                        type="button"
                        onClick={() => setSelectedReceipt(p)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-blue-50 text-blue-700 hover:bg-blue-100"
                      >
                        <FileText className="w-3.5 h-3.5" />
                        Receipt
                      </button>
                      {isAdmin && p.status === 'completed' && (
                        <button
                          type="button"
                          onClick={() => setSelectedReverse(p)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-rose-50 text-rose-700 hover:bg-rose-100"
                        >
                          <RotateCcw className="w-3.5 h-3.5" />
                          Reverse
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {pagination.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <span>
              Page {pagination.number + 1} of {pagination.totalPages} ({pagination.totalElements} records)
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={pagination.number <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="px-3 py-1 rounded border border-gray-300 disabled:opacity-40"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={pagination.number + 1 >= pagination.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="px-3 py-1 rounded border border-gray-300 disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      <PaymentReceiptModal payment={selectedReceipt} onClose={() => setSelectedReceipt(null)} />
      <ReversePaymentModal
        isOpen={Boolean(selectedReverse)}
        payment={selectedReverse}
        onClose={() => setSelectedReverse(null)}
        onSuccess={() => {
          setSelectedReverse(null);
          loadPayments();
        }}
      />
    </div>
  );
}
