import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ClipboardList, Plus, Search, FileText, Eye, Filter } from 'lucide-react';
import { grnApi } from '../services/grnApi';
import { supplierApi } from '../../suppliers/services/supplierApi';

export default function GrnList() {
  const [grns, setGrns] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [summary, setSummary] = useState({
    branchTotalCount: 0,
    branchDraftCount: 0,
    branchConfirmedTotalValue: 0,
  });
  const [pagination, setPagination] = useState({ number: 0, totalPages: 0, totalElements: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [search, setSearch] = useState('');
  const [supplierId, setSupplierId] = useState('');
  const [status, setStatus] = useState('');
  const [dateFrom, setDateFrom] = useState('');
  const [dateTo, setDateTo] = useState('');
  const [page, setPage] = useState(0);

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

  const loadGrns = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await grnApi.listGrns({
        search,
        supplierId,
        status,
        dateFrom,
        dateTo,
        page,
        size: 10,
      });
      setGrns(data?.content || []);
      setSummary({
        branchTotalCount: data?.branchTotalCount ?? 0,
        branchDraftCount: data?.branchDraftCount ?? 0,
        branchConfirmedTotalValue: data?.branchConfirmedTotalValue ?? 0,
      });
      setPagination({
        number: data?.number ?? 0,
        totalPages: data?.totalPages ?? 0,
        totalElements: data?.totalElements ?? 0,
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load Goods Received Notes for the active branch.');
    } finally {
      setLoading(false);
    }
  }, [search, supplierId, status, dateFrom, dateTo, page]);

  useEffect(() => {
    loadGrns();
  }, [loadGrns]);

  const handleResetFilters = () => {
    setSearch('');
    setSupplierId('');
    setStatus('');
    setDateFrom('');
    setDateTo('');
    setPage(0);
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2.5">
            <ClipboardList className="w-7 h-7 text-blue-600" />
            Goods Received Notes (GRNs)
          </h1>
          <p className="text-sm text-gray-600 mt-1">
            Branch-scoped purchasing documents and draft receiving records.
          </p>
        </div>
        <Link
          to="/inventory/grns/new"
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl text-sm font-semibold text-white bg-blue-600 hover:bg-blue-700 shadow-sm"
        >
          <Plus className="w-4 h-4" />
          New Draft GRN
        </Link>
      </div>

      {/* Branch Summary Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Branch GRNs</div>
          <div className="text-2xl font-bold text-gray-900 mt-1">{summary.branchTotalCount}</div>
        </div>
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Draft GRNs</div>
          <div className="text-2xl font-bold text-amber-600 mt-1">{summary.branchDraftCount}</div>
        </div>
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Confirmed Value</div>
          <div className="text-2xl font-bold text-emerald-700 mt-1">
            LKR {Number(summary.branchConfirmedTotalValue || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
        </div>
      </div>

      {/* Filters */}
      <div className="bg-white rounded-2xl border border-gray-200 p-4 shadow-sm">
        <div className="grid grid-cols-1 md:grid-cols-5 gap-3 items-end">
          <div>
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
                placeholder="GRN #, invoice #, supplier..."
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
              <option value="">All Statuses</option>
              <option value="draft">Draft</option>
              <option value="confirmed">Confirmed</option>
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-600 mb-1">From Date</label>
            <input
              type="date"
              value={dateFrom}
              onChange={(e) => {
                setDateFrom(e.target.value);
                setPage(0);
              }}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            />
          </div>

          <div className="flex items-end gap-2">
            <div className="flex-1">
              <label className="block text-xs font-semibold text-gray-600 mb-1">To Date</label>
              <input
                type="date"
                value={dateTo}
                onChange={(e) => {
                  setDateTo(e.target.value);
                  setPage(0);
                }}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>
            <button
              type="button"
              onClick={handleResetFilters}
              className="px-3 py-2 text-xs font-semibold text-gray-600 bg-gray-100 hover:bg-gray-200 rounded-lg"
              title="Reset filters"
            >
              <Filter className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-sm text-red-700">
          {error}
        </div>
      )}

      {/* Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
              <tr>
                <th className="px-4 py-3 text-left">GRN #</th>
                <th className="px-4 py-3 text-left">Received Date</th>
                <th className="px-4 py-3 text-left">Supplier</th>
                <th className="px-4 py-3 text-left">Invoice #</th>
                <th className="px-4 py-3 text-center">Status</th>
                <th className="px-4 py-3 text-center">Payment</th>
                <th className="px-4 py-3 text-right">Total (LKR)</th>
                <th className="px-4 py-3 text-center">Attachment</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {loading ? (
                <tr>
                  <td colSpan={8} className="px-4 py-8 text-center text-gray-500">
                    Loading Goods Received Notes...
                  </td>
                </tr>
              ) : grns.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-8 text-center text-gray-500">
                    No Goods Received Notes found for the active branch.
                  </td>
                </tr>
              ) : (
                grns.map((grn) => (
                  <tr key={grn.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-semibold text-blue-700">
                      <Link to={`/inventory/grns/${grn.id}`} className="hover:underline">
                        {grn.grnNumber}
                      </Link>
                    </td>
                    <td className="px-4 py-3 text-gray-700">{grn.receivedDate}</td>
                    <td className="px-4 py-3 font-medium text-gray-900">{grn.supplierName}</td>
                    <td className="px-4 py-3 text-gray-600">{grn.supplierInvoiceNumber || '—'}</td>
                    <td className="px-4 py-3 text-center">
                      <span
                        className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold uppercase ${
                          grn.status === 'confirmed'
                            ? 'bg-emerald-100 text-emerald-800'
                            : 'bg-amber-100 text-amber-800'
                        }`}
                      >
                        {grn.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-center">
                      {grn.status === 'confirmed' ? (
                        <span
                          className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-semibold ${
                            grn.paymentStatus === 'Paid'
                              ? 'bg-emerald-100 text-emerald-800'
                              : grn.paymentStatus === 'Partially Paid'
                                ? 'bg-blue-100 text-blue-800'
                                : 'bg-rose-100 text-rose-800'
                          }`}
                        >
                          {grn.paymentStatus || 'Unpaid'}
                        </span>
                      ) : (
                        <span className="text-xs text-gray-400">—</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right font-semibold text-gray-900">
                      {Number(grn.totalAmount || 0).toLocaleString('en-US', {
                        minimumFractionDigits: 2,
                        maximumFractionDigits: 2,
                      })}
                    </td>
                    <td className="px-4 py-3 text-center">
                      {grn.hasAttachment ? (
                        <FileText className="w-4 h-4 text-blue-600 inline" title="Invoice attached" />
                      ) : (
                        <span className="text-gray-400">—</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Link
                        to={`/inventory/grns/${grn.id}`}
                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100"
                      >
                        <Eye className="w-3.5 h-3.5" />
                        View
                      </Link>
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
    </div>
  );
}
