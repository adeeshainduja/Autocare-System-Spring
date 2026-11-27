import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../../context/AuthContext';
import { customerApi } from '../services/customerApi';
import ConfirmActionDialog from '../../masterData/services/components/ConfirmActionDialog';
import {
  Users,
  UserPlus,
  Search,
  RefreshCw,
  CheckCircle,
  XCircle,
  AlertCircle,
  Building2,
  User,
  Car,
  ChevronLeft,
  ChevronRight,
  RotateCcw,
  Eye,
} from 'lucide-react';

export default function CustomerList() {
  const { isAdmin } = useAuth();

  const [customers, setCustomers] = useState([]);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const [confirmStatus, setConfirmStatus] = useState({
    isOpen: false,
    customer: null,
    loading: false,
  });

  const loadCustomers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await customerApi.listCustomers({
        search,
        customerType: typeFilter,
        status: statusFilter,
        page,
        size: 15,
        sort: 'id,desc',
      });

      const items = data?.content || [];
      setCustomers(items);
      setTotalPages(data?.page?.totalPages ?? data?.totalPages ?? 0);
      setTotalElements(data?.page?.totalElements ?? data?.totalElements ?? items.length);
    } catch (err) {
      if (err.response?.status === 401) {
        setError('Your session has expired. Please sign in again.');
      } else if (err.response?.status === 403) {
        setError('You do not have permission to view customers.');
      } else {
        setError(err.response?.data?.message || 'Failed to load customers.');
      }
    } finally {
      setLoading(false);
    }
  }, [search, typeFilter, statusFilter, page]);

  useEffect(() => {
    loadCustomers();
  }, [loadCustomers]);

  const handleConfirmToggleStatus = async () => {
    const target = confirmStatus.customer;
    if (!target) return;

    const nextStatus = target.status === 'active' ? 'inactive' : 'active';
    setConfirmStatus((prev) => ({ ...prev, loading: true }));
    setError('');

    try {
      const res = await customerApi.updateCustomerStatus(target.id, nextStatus);
      setConfirmStatus({ isOpen: false, customer: null, loading: false });
      setSuccessMsg(
        res?.message || `Customer '${target.customerName}' is now ${nextStatus}.`
      );
      setTimeout(() => setSuccessMsg(''), 4000);
      loadCustomers();
    } catch (err) {
      setConfirmStatus({ isOpen: false, customer: null, loading: false });
      setError(
        err.response?.status === 403
          ? 'Only administrators can change customer account status.'
          : err.response?.data?.message || 'Failed to update customer status.'
      );
    }
  };

  const resetFilters = () => {
    setSearch('');
    setTypeFilter('');
    setStatusFilter('');
    setPage(0);
  };

  return (
    <div className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-6">
        <div className="flex items-center gap-2.5">
          <div className="p-2 bg-blue-100 rounded-lg text-[#2563EB]">
            <Users className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-bold text-[#0B1849]">Customer Management</h1>
            <p className="text-xs text-gray-500">
              Manage individual and corporate customers, contact profiles, and linked vehicles.
            </p>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <span className="inline-flex items-center px-3 py-1.5 rounded-full text-xs font-semibold bg-white text-gray-700 border border-gray-200 shadow-xs">
            Total: {totalElements} {totalElements === 1 ? 'customer' : 'customers'}
          </span>

          <Link
            to="/customers/new"
            className="inline-flex items-center gap-2 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg shadow-sm transition-colors"
          >
            <UserPlus className="w-4 h-4" />
            New Customer
          </Link>
        </div>
      </div>

      {/* Banners */}
      {successMsg && (
        <div
          role="status"
          className="mb-4 p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-800 flex items-center gap-2"
        >
          <CheckCircle className="w-4 h-4 text-emerald-600 flex-shrink-0" />
          <span>{successMsg}</span>
        </div>
      )}

      {error && (
        <div
          role="alert"
          className="mb-4 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Search & Filters */}
      <div className="bg-white p-4 rounded-xl border border-gray-200 shadow-sm mb-6 flex flex-col lg:flex-row gap-3 items-center justify-between">
        <div className="relative w-full lg:w-96">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Search customers"
            placeholder="Search by name, phone, email, or company..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            className="w-full pl-9 pr-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div className="flex flex-wrap items-center gap-2.5 w-full lg:w-auto">
          <select
            aria-label="Filter by customer type"
            value={typeFilter}
            onChange={(e) => {
              setTypeFilter(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] bg-white text-gray-700"
          >
            <option value="">All Types</option>
            <option value="individual">Individual</option>
            <option value="company">Company</option>
          </select>

          <select
            aria-label="Filter by status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] bg-white text-gray-700"
          >
            <option value="">All Statuses</option>
            <option value="active">Active Only</option>
            <option value="inactive">Inactive Only</option>
          </select>

          {(search || typeFilter || statusFilter) && (
            <button
              type="button"
              onClick={resetFilters}
              className="inline-flex items-center gap-1 px-3 py-2 text-xs font-semibold text-gray-600 border border-gray-300 rounded-lg hover:bg-gray-50"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset
            </button>
          )}

          <button
            type="button"
            onClick={loadCustomers}
            aria-label="Refresh customers"
            title="Refresh list"
            className="p-2 border border-gray-300 rounded-lg hover:bg-gray-50 text-gray-600 transition-colors"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {/* Customers Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-left text-xs">
            <thead className="bg-[#F6F7F9] text-gray-600 font-bold uppercase tracking-wider">
              <tr>
                <th scope="col" className="px-6 py-3.5">
                  Customer / Company
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Phone / Email
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Type
                </th>
                <th scope="col" className="px-6 py-3.5 text-center">
                  Vehicles
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Status
                </th>
                <th scope="col" className="px-6 py-3.5 text-right">
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200 bg-white">
              {loading ? (
                <tr>
                  <td colSpan="6" className="px-6 py-12 text-center text-gray-500">
                    <RefreshCw className="w-6 h-6 animate-spin mx-auto text-[#2563EB] mb-2" />
                    <span>Loading customer directory...</span>
                  </td>
                </tr>
              ) : customers.length === 0 ? (
                <tr>
                  <td colSpan="6" className="px-6 py-12 text-center">
                    <Users className="w-8 h-8 text-gray-300 mx-auto mb-2" />
                    <p className="text-sm font-semibold text-gray-800">No customers found.</p>
                    <p className="text-xs text-gray-500 mt-1">
                      {search || typeFilter || statusFilter
                        ? 'Try adjusting your search or filter criteria.'
                        : 'Get started by registering your first customer.'}
                    </p>
                  </td>
                </tr>
              ) : (
                customers.map((c) => {
                  const isActive = c.status === 'active';
                  const isCompany = c.customerType === 'company';
                  return (
                    <tr key={c.id} className="hover:bg-gray-50/70 transition-colors">
                      <td className="px-6 py-4">
                        <Link
                          to={`/customers/${c.id}`}
                          className="font-bold text-sm text-[#0B1849] hover:text-[#2563EB] transition-colors"
                        >
                          {c.customerName}
                        </Link>
                        {c.companyName && (
                          <div className="text-xs font-medium text-purple-700 mt-0.5">
                            {c.companyName}
                          </div>
                        )}
                        {c.address && (
                          <div className="text-xs text-gray-400 truncate max-w-xs mt-0.5">
                            {c.address}
                          </div>
                        )}
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <div className="font-mono font-semibold text-gray-900">{c.phone}</div>
                        {c.email && <div className="text-[11px] text-gray-500 mt-0.5">{c.email}</div>}
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span
                          className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold ${
                            isCompany
                              ? 'bg-purple-100 text-purple-800'
                              : 'bg-blue-100 text-blue-800'
                          }`}
                        >
                          {isCompany ? (
                            <Building2 className="w-3 h-3" />
                          ) : (
                            <User className="w-3 h-3" />
                          )}
                          {isCompany ? 'Company' : 'Individual'}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap text-center">
                        <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-gray-100 text-gray-800 font-bold text-xs">
                          <Car className="w-3 h-3 text-gray-500" />
                          {c.vehicleCount ?? 0}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span
                          className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold ${
                            isActive
                              ? 'bg-emerald-100 text-emerald-800'
                              : 'bg-gray-100 text-gray-600'
                          }`}
                        >
                          {isActive ? (
                            <CheckCircle className="w-3 h-3" />
                          ) : (
                            <XCircle className="w-3 h-3" />
                          )}
                          {isActive ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap text-right">
                        <div className="inline-flex items-center gap-2">
                          <Link
                            to={`/customers/${c.id}`}
                            className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold rounded-md text-gray-700 bg-gray-100 hover:bg-gray-200 transition-colors"
                          >
                            <Eye className="w-3.5 h-3.5 text-gray-500" />
                            View
                          </Link>

                          {isAdmin && (
                            <button
                              type="button"
                              onClick={() =>
                                setConfirmStatus({ isOpen: true, customer: c, loading: false })
                              }
                              className={`px-3 py-1.5 text-xs font-semibold rounded-md border transition-colors ${
                                isActive
                                  ? 'text-amber-700 bg-amber-50 hover:bg-amber-100 border-amber-200'
                                  : 'text-emerald-700 bg-emerald-50 hover:bg-emerald-100 border-emerald-200'
                              }`}
                            >
                              {isActive ? 'Deactivate' : 'Activate'}
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination */}
        {totalPages > 1 && (
          <div className="px-6 py-3 bg-[#F6F7F9] border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <div>
              Showing page <span className="font-semibold">{page + 1}</span> of{' '}
              <span className="font-semibold">{totalPages}</span> ({totalElements} total customers)
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => p - 1)}
                aria-label="Previous page"
                className="p-1.5 rounded border border-gray-300 bg-white disabled:opacity-40 disabled:cursor-not-allowed hover:bg-gray-50"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
              <button
                type="button"
                disabled={page >= totalPages - 1}
                onClick={() => setPage((p) => p + 1)}
                aria-label="Next page"
                className="p-1.5 rounded border border-gray-300 bg-white disabled:opacity-40 disabled:cursor-not-allowed hover:bg-gray-50"
              >
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>
          </div>
        )}
      </div>

      <ConfirmActionDialog
        isOpen={confirmStatus.isOpen}
        variant={confirmStatus.customer?.status === 'active' ? 'warning' : 'success'}
        title={
          confirmStatus.customer?.status === 'active'
            ? 'Deactivate Customer'
            : 'Activate Customer'
        }
        message={
          confirmStatus.customer?.status === 'active'
            ? `Are you sure you want to deactivate "${confirmStatus.customer?.customerName}"? Historical records will remain preserved.`
            : `Are you sure you want to activate "${confirmStatus.customer?.customerName}"?`
        }
        confirmLabel={
          confirmStatus.customer?.status === 'active' ? 'Deactivate' : 'Activate'
        }
        loading={confirmStatus.loading}
        onConfirm={handleConfirmToggleStatus}
        onCancel={() =>
          setConfirmStatus({ isOpen: false, customer: null, loading: false })
        }
      />
    </div>
  );
}
