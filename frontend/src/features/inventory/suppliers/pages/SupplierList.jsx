import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../../../context/AuthContext';
import { supplierApi } from '../services/supplierApi';
import ConfirmActionDialog from '../../../masterData/services/components/ConfirmActionDialog';
import {
  AlertCircle,
  CheckCircle,
  Download,
  Eye,
  Plus,
  Power,
  RefreshCw,
  Search,
  Shield,
  Trash2,
  Truck,
} from 'lucide-react';

export default function SupplierList() {
  const { isAdmin } = useAuth();

  const [suppliers, setSuppliers] = useState([]);
  const [pageInfo, setPageInfo] = useState({ number: 0, totalPages: 0, totalElements: 0 });
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const [statusTarget, setStatusTarget] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [actionLoading, setActionLoading] = useState(false);

  const showTempSuccess = (msg) => {
    setSuccessMsg(msg);
    setTimeout(() => setSuccessMsg(''), 4000);
  };

  const loadSuppliers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await supplierApi.listSuppliers({
        search,
        status: statusFilter,
        page,
        size: 10,
      });
      setSuppliers(Array.isArray(data?.content) ? data.content : []);
      setPageInfo({
        number: data?.page?.number ?? data?.number ?? 0,
        totalPages: data?.page?.totalPages ?? data?.totalPages ?? 0,
        totalElements: data?.page?.totalElements ?? data?.totalElements ?? 0,
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load suppliers.');
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter, page]);

  useEffect(() => {
    loadSuppliers();
  }, [loadSuppliers]);

  const handleConfirmStatus = async () => {
    if (!statusTarget) return;
    setActionLoading(true);
    setError('');
    try {
      const res = await supplierApi.updateSupplierStatus(
        statusTarget.id,
        !statusTarget.isActive,
        statusTarget.version
      );
      setStatusTarget(null);
      showTempSuccess(res?.message || 'Supplier status updated.');
      await loadSuppliers();
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update supplier status.');
      setStatusTarget(null);
    } finally {
      setActionLoading(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setActionLoading(true);
    setError('');
    try {
      const res = await supplierApi.deleteSupplier(deleteTarget.id);
      setDeleteTarget(null);
      showTempSuccess(res?.message || 'Supplier deleted successfully.');
      await loadSuppliers();
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to delete supplier.');
      setDeleteTarget(null);
    } finally {
      setActionLoading(false);
    }
  };

  return (
    <div className="flex-1 max-w-6xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Truck className="w-6 h-6 text-[#2563EB]" />
            <h1 className="text-2xl font-bold text-[#0B1849]">Suppliers</h1>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-100 text-blue-800">
              {pageInfo.totalElements} Total
            </span>
          </div>
          <p className="text-xs text-gray-500 mt-1">
            Global supplier directory shared across all AutoCare branches.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {isAdmin ? (
            <>
              <a
                href={supplierApi.getExportUrl({ search, status: statusFilter })}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 border border-gray-300 bg-white hover:bg-gray-50 text-gray-700 text-xs font-semibold rounded-lg"
              >
                <Download className="w-4 h-4" />
                Export CSV
              </a>
              <Link
                to="/inventory/suppliers/new"
                className="inline-flex items-center gap-1.5 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg"
              >
                <Plus className="w-4 h-4" />
                Add Supplier
              </Link>
            </>
          ) : (
            <div className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 text-xs font-medium">
              <Shield className="w-3.5 h-3.5" />
              View-Only Mode
            </div>
          )}
        </div>
      </div>

      {successMsg && (
        <div
          role="status"
          className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-800 flex items-center gap-2"
        >
          <CheckCircle className="w-4 h-4 text-emerald-600 flex-shrink-0" />
          <span>{successMsg}</span>
        </div>
      )}

      {error && (
        <div
          role="alert"
          className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-4 flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Search suppliers"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search by name, mobile, registration no, office phone, or address..."
            className="w-full pl-9 pr-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <select
          aria-label="Filter by status"
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
          className="px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
        >
          <option value="">All Statuses</option>
          <option value="active">Active</option>
          <option value="inactive">Inactive</option>
        </select>
      </div>

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
        {loading ? (
          <div className="flex items-center justify-center py-14">
            <RefreshCw className="w-6 h-6 animate-spin text-[#2563EB]" />
          </div>
        ) : suppliers.length === 0 ? (
          <div className="py-12 text-center text-xs text-gray-500">
            No suppliers match the current filter criteria.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-xs">
              <thead className="bg-[#F6F7F9]">
                <tr>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Supplier Name
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Reg. No
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Mobile
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Office Phone
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Status
                  </th>
                  <th className="px-4 py-3 text-right font-bold text-gray-600 uppercase tracking-wider">
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {suppliers.map((s) => (
                  <tr key={s.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-semibold text-[#0B1849]">
                      <Link to={`/inventory/suppliers/${s.id}`} className="hover:text-[#2563EB]">
                        {s.name}
                      </Link>
                    </td>
                    <td className="px-4 py-3 font-mono text-gray-600">
                      {s.registrationNumber || '—'}
                    </td>
                    <td className="px-4 py-3 font-mono text-gray-700">{s.mobile || '—'}</td>
                    <td className="px-4 py-3 font-mono text-gray-700">{s.officePhone || '—'}</td>
                    <td className="px-4 py-3">
                      <span
                        className={`px-2 py-0.5 rounded-full text-[11px] font-semibold ${
                          s.isActive
                            ? 'bg-emerald-50 text-emerald-700'
                            : 'bg-rose-50 text-rose-700'
                        }`}
                      >
                        {s.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                      <Link
                        to={`/inventory/suppliers/${s.id}`}
                        className="inline-flex items-center gap-1 px-2.5 py-1 border border-gray-300 rounded-md text-gray-700 hover:bg-gray-100 font-medium"
                      >
                        <Eye className="w-3 h-3" />
                        View
                      </Link>
                      {isAdmin && (
                        <>
                          <button
                            type="button"
                            onClick={() => setStatusTarget(s)}
                            className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-md font-medium ${
                              s.isActive
                                ? 'border border-amber-300 text-amber-800 hover:bg-amber-50'
                                : 'border border-emerald-300 text-emerald-800 hover:bg-emerald-50'
                            }`}
                          >
                            <Power className="w-3 h-3" />
                            {s.isActive ? 'Deactivate' : 'Activate'}
                          </button>
                          <button
                            type="button"
                            onClick={() => setDeleteTarget(s)}
                            className="inline-flex items-center gap-1 px-2.5 py-1 border border-rose-300 rounded-md text-rose-700 hover:bg-rose-50 font-medium"
                          >
                            <Trash2 className="w-3 h-3" />
                            Delete
                          </button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {pageInfo.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-gray-200 flex items-center justify-between text-xs">
            <span className="text-gray-500">
              Page {pageInfo.number + 1} of {pageInfo.totalPages}
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={pageInfo.number <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="px-3 py-1 border border-gray-300 rounded-md text-gray-700 disabled:opacity-50"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={pageInfo.number + 1 >= pageInfo.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="px-3 py-1 border border-gray-300 rounded-md text-gray-700 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      <ConfirmActionDialog
        isOpen={Boolean(statusTarget)}
        title={statusTarget?.isActive ? 'Deactivate Supplier' : 'Activate Supplier'}
        message={
          statusTarget?.isActive
            ? `Deactivating "${statusTarget?.name}" will exclude it from future Goods Received Notes while preserving historical records.`
            : `Activating "${statusTarget?.name}" will make it available for new purchase orders and GRNs.`
        }
        confirmLabel={statusTarget?.isActive ? 'Deactivate' : 'Activate'}
        variant={statusTarget?.isActive ? 'warning' : 'success'}
        loading={actionLoading}
        onConfirm={handleConfirmStatus}
        onCancel={() => setStatusTarget(null)}
      />

      <ConfirmActionDialog
        isOpen={Boolean(deleteTarget)}
        title="Delete Supplier"
        message={`Are you sure you want to delete "${deleteTarget?.name}"? Suppliers with purchase/GRN or stock batch history cannot be deleted.`}
        confirmLabel="Delete"
        variant="danger"
        loading={actionLoading}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}
