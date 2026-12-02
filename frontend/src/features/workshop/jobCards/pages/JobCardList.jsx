import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Wrench, Plus, Search, Eye, Clock, CheckCircle2, Truck, XCircle } from 'lucide-react';
import { jobCardApi } from '../services/jobCardApi';

const STATUS_BADGES = {
  pending: 'bg-amber-100 text-amber-800',
  in_progress: 'bg-blue-100 text-blue-800',
  completed: 'bg-emerald-100 text-emerald-800',
  delivered: 'bg-purple-100 text-purple-800',
  cancelled: 'bg-rose-100 text-rose-800',
};

export default function JobCardList() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [dateFilter, setDateFilter] = useState('');
  const [page, setPage] = useState(0);

  const loadJobs = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await jobCardApi.listJobCards({
        search,
        status,
        dateFilter,
        page,
        size: 15,
      });
      setData(res);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load branch job cards.');
    } finally {
      setLoading(false);
    }
  }, [search, status, dateFilter, page]);

  useEffect(() => {
    loadJobs();
  }, [loadJobs]);

  const selectTab = (nextStatus, nextDateFilter) => {
    setStatus(nextStatus);
    setDateFilter(nextDateFilter);
    setPage(0);
  };

  const jobs = data?.content || [];

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2.5">
            <Wrench className="w-7 h-7 text-blue-600" />
            Workshop Job Cards
          </h1>
          <p className="text-sm text-gray-600 mt-1">
            Branch-scoped vehicle intake, carpet tracking, technician assignment, and lifecycle management.
          </p>
        </div>
        <Link
          to="/workshop/job-cards/new"
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl text-sm font-semibold text-white bg-blue-600 hover:bg-blue-700 shadow-sm"
        >
          <Plus className="w-4 h-4" />
          New Job Card
        </Link>
      </div>

      {/* Quick Filter Tabs */}
      <div className="flex flex-wrap gap-2">
        {[
          { label: `All (${data?.allCount ?? 0})`, s: '', d: '' },
          { label: `Today (${data?.todayCount ?? 0})`, s: '', d: 'today' },
          { label: `Pending (${data?.pendingCount ?? 0})`, s: 'pending', d: '' },
          { label: `In Progress (${data?.inProgressCount ?? 0})`, s: 'in_progress', d: '' },
          { label: `Completed (${data?.completedCount ?? 0})`, s: 'completed', d: '' },
          { label: `Previous Pending (${data?.previousPendingCount ?? 0})`, s: '', d: 'previous_pending' },
        ].map((tab) => {
          const active = status === tab.s && dateFilter === tab.d;
          return (
            <button
              key={tab.label}
              type="button"
              onClick={() => selectTab(tab.s, tab.d)}
              className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold border transition-colors ${
                active
                  ? 'bg-blue-600 text-white border-blue-600'
                  : 'bg-white text-gray-700 border-gray-200 hover:bg-gray-50'
              }`}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {/* Search & Status Dropdown */}
      <div className="bg-white rounded-2xl border border-gray-200 p-4 shadow-sm flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5" />
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search Job #, vehicle plate #, customer name or phone..."
            className="w-full pl-9 pr-3 py-2 text-sm border border-gray-300 rounded-lg"
          />
        </div>
        <select
          value={status}
          onChange={(e) => {
            setStatus(e.target.value);
            setDateFilter('');
            setPage(0);
          }}
          className="px-3 py-2 text-sm border border-gray-300 rounded-lg sm:w-48"
        >
          <option value="">All Statuses</option>
          <option value="pending">Pending</option>
          <option value="in_progress">In Progress</option>
          <option value="completed">Completed</option>
          <option value="delivered">Delivered</option>
          <option value="cancelled">Cancelled</option>
        </select>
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
                <th className="px-4 py-3 text-left">Job #</th>
                <th className="px-4 py-3 text-left">Date</th>
                <th className="px-4 py-3 text-left">Vehicle</th>
                <th className="px-4 py-3 text-left">Customer</th>
                <th className="px-4 py-3 text-left">Technician</th>
                <th className="px-4 py-3 text-center">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {loading ? (
                <tr>
                  <td colSpan={7} className="px-4 py-8 text-center text-gray-500">
                    Loading Job Cards...
                  </td>
                </tr>
              ) : jobs.length === 0 ? (
                <tr>
                  <td colSpan={7} className="px-4 py-8 text-center text-gray-500">
                    No Job Cards found for the active branch.
                  </td>
                </tr>
              ) : (
                jobs.map((job) => (
                  <tr key={job.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-semibold text-blue-700">
                      <Link to={`/workshop/job-cards/${job.id}`} className="hover:underline">
                        {job.jobNumber}
                      </Link>
                    </td>
                    <td className="px-4 py-3 text-gray-700">{job.jobDate}</td>
                    <td className="px-4 py-3">
                      <div className="font-semibold text-gray-900">{job.vehicleNumber}</div>
                      <div className="text-xs text-gray-500">{job.vehicleTypeName}</div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="font-medium text-gray-900">{job.customerName}</div>
                      <div className="text-xs text-gray-500">{job.customerPhone || '—'}</div>
                    </td>
                    <td className="px-4 py-3 text-gray-700">{job.assignedToName || 'Unassigned'}</td>
                    <td className="px-4 py-3 text-center">
                      <span
                        className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold uppercase ${
                          STATUS_BADGES[job.status] || 'bg-gray-100 text-gray-700'
                        }`}
                      >
                        {job.status === 'pending' && <Clock className="w-3 h-3" />}
                        {job.status === 'completed' && <CheckCircle2 className="w-3 h-3" />}
                        {job.status === 'delivered' && <Truck className="w-3 h-3" />}
                        {job.status === 'cancelled' && <XCircle className="w-3 h-3" />}
                        {job.status?.replace('_', ' ')}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Link
                        to={`/workshop/job-cards/${job.id}`}
                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-blue-50 text-blue-700 hover:bg-blue-100"
                      >
                        <Eye className="w-3.5 h-3.5" />
                        Open
                      </Link>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {data && data.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <span>
              Page {data.number + 1} of {data.totalPages} ({data.totalElements} job cards)
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={data.number <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="px-3 py-1 rounded border border-gray-300 disabled:opacity-40"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={data.number + 1 >= data.totalPages}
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
