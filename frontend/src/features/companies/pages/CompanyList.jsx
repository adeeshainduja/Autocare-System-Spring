import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { companyApi } from '../services/companyApi';
import {
  Building2,
  Plus,
  Search,
  RefreshCw,
  AlertCircle,
  CheckCircle,
  XCircle,
  Car,
  CreditCard,
  ChevronLeft,
  ChevronRight,
  RotateCcw,
  Eye,
} from 'lucide-react';

export default function CompanyList() {
  const [companies, setCompanies] = useState([]);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadCompanies = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await companyApi.listCompanies({
        search,
        status: statusFilter,
        page,
        size: 15,
        sort: 'companyName,asc',
      });
      const items = data?.content || [];
      setCompanies(items);
      setTotalPages(data?.page?.totalPages ?? data?.totalPages ?? 0);
      setTotalElements(data?.page?.totalElements ?? data?.totalElements ?? items.length);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load company accounts.');
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter, page]);

  useEffect(() => {
    loadCompanies();
  }, [loadCompanies]);

  return (
    <div className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-6">
        <div className="flex items-center gap-2.5">
          <div className="p-2 bg-purple-100 rounded-lg text-purple-700">
            <Building2 className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-bold text-[#0B1849]">Company & Credit Accounts</h1>
            <p className="text-xs text-gray-500">
              Manage corporate customers, credit configurations, and fleet accounts.
            </p>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <span className="inline-flex items-center px-3 py-1.5 rounded-full text-xs font-semibold bg-white text-gray-700 border border-gray-200 shadow-xs">
            Total: {totalElements} {totalElements === 1 ? 'company' : 'companies'}
          </span>

          <Link
            to="/companies/new"
            className="inline-flex items-center gap-2 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg shadow-sm transition-colors"
          >
            <Plus className="w-4 h-4" />
            Register Company
          </Link>
        </div>
      </div>

      {error && (
        <div
          role="alert"
          className="mb-4 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="bg-white p-4 rounded-xl border border-gray-200 shadow-sm mb-6 flex flex-col md:flex-row gap-3 items-center justify-between">
        <div className="relative w-full md:w-96">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Search companies"
            placeholder="Search by company name, reg no, contact, or phone..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            className="w-full pl-9 pr-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div className="flex items-center gap-2.5 w-full md:w-auto">
          <select
            aria-label="Filter companies by status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white text-gray-700 focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          >
            <option value="">All Statuses</option>
            <option value="active">Active Only</option>
            <option value="inactive">Inactive Only</option>
          </select>

          {(search || statusFilter) && (
            <button
              type="button"
              onClick={() => {
                setSearch('');
                setStatusFilter('');
                setPage(0);
              }}
              className="inline-flex items-center gap-1 px-3 py-2 text-xs font-semibold text-gray-600 border border-gray-300 rounded-lg hover:bg-gray-50"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset
            </button>
          )}

          <button
            type="button"
            onClick={loadCompanies}
            aria-label="Refresh companies"
            className="p-2 border border-gray-300 rounded-lg hover:bg-gray-50 text-gray-600 transition-colors"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-left text-xs">
            <thead className="bg-[#F6F7F9] text-gray-600 font-bold uppercase tracking-wider">
              <tr>
                <th scope="col" className="px-6 py-3.5">
                  Company & Registration
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Contact Person
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Credit Limit / Terms
                </th>
                <th scope="col" className="px-6 py-3.5 text-center">
                  Fleet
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
                    <span>Loading companies...</span>
                  </td>
                </tr>
              ) : companies.length === 0 ? (
                <tr>
                  <td colSpan="6" className="px-6 py-12 text-center">
                    <Building2 className="w-8 h-8 text-gray-300 mx-auto mb-2" />
                    <p className="text-sm font-semibold text-gray-800">No companies found.</p>
                  </td>
                </tr>
              ) : (
                companies.map((c) => {
                  const isActive = c.status === 'active';
                  return (
                    <tr key={c.id} className="hover:bg-gray-50/70 transition-colors">
                      <td className="px-6 py-4">
                        <Link
                          to={`/companies/${c.id}`}
                          className="font-bold text-sm text-[#0B1849] hover:text-[#2563EB]"
                        >
                          {c.companyName}
                        </Link>
                        {c.registrationNumber && (
                          <div className="text-[11px] font-mono text-gray-500 mt-0.5">
                            Reg: {c.registrationNumber}
                          </div>
                        )}
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <div className="font-semibold text-gray-900">{c.customerName}</div>
                        <div className="font-mono text-[11px] text-gray-500">{c.phone}</div>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        {c.creditAccount ? (
                          <div>
                            <div className="font-mono font-bold text-gray-900 flex items-center gap-1">
                              <CreditCard className="w-3.5 h-3.5 text-[#2563EB]" />
                              LKR {Number(c.creditAccount.creditLimit).toLocaleString(undefined, { minimumFractionDigits: 2 })}
                            </div>
                            <div className="text-[11px] text-gray-500">
                              {c.creditAccount.paymentTermsLabel} •{' '}
                              <span className="capitalize">{c.creditAccount.status}</span>
                            </div>
                          </div>
                        ) : (
                          <span className="text-[11px] text-amber-600 font-medium">
                            Not Initialized
                          </span>
                        )}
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
                        <Link
                          to={`/companies/${c.id}`}
                          className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold rounded-md text-gray-700 bg-gray-100 hover:bg-gray-200 transition-colors"
                        >
                          <Eye className="w-3.5 h-3.5 text-gray-500" />
                          View
                        </Link>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {totalPages > 1 && (
          <div className="px-6 py-3 bg-[#F6F7F9] border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <div>
              Showing page <span className="font-semibold">{page + 1}</span> of{' '}
              <span className="font-semibold">{totalPages}</span> ({totalElements} total companies)
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => p - 1)}
                className="p-1.5 rounded border border-gray-300 bg-white disabled:opacity-40 hover:bg-gray-50"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
              <button
                type="button"
                disabled={page >= totalPages - 1}
                onClick={() => setPage((p) => p + 1)}
                className="p-1.5 rounded border border-gray-300 bg-white disabled:opacity-40 hover:bg-gray-50"
              >
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
