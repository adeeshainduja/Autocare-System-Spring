import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { companyApi } from '../services/companyApi';
import { vehicleApi } from '../../vehicles/services/vehicleApi';
import {
  Car,
  Search,
  RefreshCw,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  RotateCcw,
  Gauge,
  User,
  Eye,
} from 'lucide-react';

export default function CompanyFleetTable({ companyId, refreshKey = 0 }) {
  const [vehicles, setVehicles] = useState([]);
  const [vehicleTypes, setVehicleTypes] = useState([]);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    vehicleApi
      .getVehicleTypes(false)
      .then((types) => setVehicleTypes(types))
      .catch(() => {});
  }, []);

  const loadFleet = useCallback(async () => {
    if (!companyId) return;
    setLoading(true);
    setError('');
    try {
      const data = await companyApi.listCompanyVehicles(companyId, {
        search,
        vehicleTypeId: typeFilter,
        page,
        size: 10,
        sort: 'vehicleNumber,asc',
      });
      const items = data?.content || [];
      setVehicles(items);
      setTotalPages(data?.page?.totalPages ?? data?.totalPages ?? 0);
      setTotalElements(data?.page?.totalElements ?? data?.totalElements ?? items.length);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load company fleet vehicles.');
    } finally {
      setLoading(false);
    }
  }, [companyId, search, typeFilter, page, refreshKey]);

  useEffect(() => {
    loadFleet();
  }, [loadFleet]);

  return (
    <div className="space-y-4">
      {/* Search & Filter */}
      <div className="flex flex-col sm:flex-row gap-3 items-center justify-between">
        <div className="relative w-full sm:w-80">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Search company fleet"
            placeholder="Search fleet by plate, brand, model, or driver..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            className="w-full pl-9 pr-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div className="flex items-center gap-2 w-full sm:w-auto">
          <select
            aria-label="Filter fleet by vehicle type"
            value={typeFilter}
            onChange={(e) => {
              setTypeFilter(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white text-gray-700 focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          >
            <option value="">All Vehicle Types</option>
            {vehicleTypes.map((vt) => (
              <option key={vt.id} value={vt.id}>
                {vt.name}
              </option>
            ))}
          </select>

          {(search || typeFilter) && (
            <button
              type="button"
              onClick={() => {
                setSearch('');
                setTypeFilter('');
                setPage(0);
              }}
              className="inline-flex items-center gap-1 px-2.5 py-2 text-xs font-semibold text-gray-600 border border-gray-300 rounded-lg hover:bg-gray-50"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset
            </button>
          )}
        </div>
      </div>

      {error && (
        <div
          role="alert"
          className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 flex-shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Fleet Table */}
      <div className="border border-gray-200 rounded-xl overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-left text-xs">
            <thead className="bg-[#F6F7F9] text-gray-600 font-bold uppercase tracking-wider">
              <tr>
                <th scope="col" className="px-4 py-3">
                  Registration
                </th>
                <th scope="col" className="px-4 py-3">
                  Type & Model
                </th>
                <th scope="col" className="px-4 py-3">
                  Assigned Driver
                </th>
                <th scope="col" className="px-4 py-3">
                  Mileage
                </th>
                <th scope="col" className="px-4 py-3 text-right">
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200 bg-white">
              {loading ? (
                <tr>
                  <td colSpan="5" className="px-4 py-8 text-center text-gray-500">
                    <RefreshCw className="w-5 h-5 animate-spin mx-auto text-[#2563EB] mb-1.5" />
                    <span>Loading fleet vehicles...</span>
                  </td>
                </tr>
              ) : vehicles.length === 0 ? (
                <tr>
                  <td colSpan="5" className="px-4 py-8 text-center text-gray-500">
                    <Car className="w-7 h-7 text-gray-300 mx-auto mb-1.5" />
                    <p className="font-semibold text-gray-700">No fleet vehicles found.</p>
                    <p className="text-[11px] text-gray-400 mt-0.5">
                      Use &ldquo;Add Vehicle to Fleet&rdquo; above to register a vehicle under this company.
                    </p>
                  </td>
                </tr>
              ) : (
                vehicles.map((v) => (
                  <tr key={v.id} className="hover:bg-gray-50/70 transition-colors">
                    <td className="px-4 py-3 whitespace-nowrap">
                      <Link
                        to={`/vehicles/${v.id}`}
                        className="font-mono font-bold text-[#0B1849] hover:text-[#2563EB]"
                      >
                        {v.vehicleNumber}
                      </Link>
                      <div className="text-[11px] font-mono text-gray-400">
                        {v.vehicleNumberNormalized}
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <span className="px-2 py-0.5 rounded bg-blue-50 text-blue-700 font-semibold text-[11px]">
                        {v.vehicleTypeName}
                      </span>
                      <div className="text-gray-800 font-medium mt-0.5">
                        {v.makeModel || [v.brand, v.model].filter(Boolean).join(' ') || 'Unspecified'}
                        {v.yearOfManufacture ? ` (${v.yearOfManufacture})` : ''}
                      </div>
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      {v.driverName ? (
                        <div>
                          <div className="font-semibold text-gray-800 flex items-center gap-1">
                            <User className="w-3 h-3 text-gray-400" />
                            {v.driverName}
                          </div>
                          {v.driverMobile && (
                            <div className="font-mono text-[11px] text-gray-500">
                              {v.driverMobile}
                            </div>
                          )}
                        </div>
                      ) : (
                        <span className="text-gray-400 italic">Unassigned</span>
                      )}
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap font-mono text-gray-700">
                      <span className="inline-flex items-center gap-1">
                        <Gauge className="w-3.5 h-3.5 text-gray-400" />
                        {(v.currentMileage ?? 0).toLocaleString()} km
                      </span>
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap text-right">
                      <Link
                        to={`/vehicles/${v.id}`}
                        className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-semibold rounded-md text-gray-700 bg-gray-100 hover:bg-gray-200"
                      >
                        <Eye className="w-3.5 h-3.5 text-gray-500" />
                        Details
                      </Link>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {totalPages > 1 && (
          <div className="px-4 py-2.5 bg-[#F6F7F9] border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <div>
              Page <span className="font-semibold">{page + 1}</span> of{' '}
              <span className="font-semibold">{totalPages}</span> ({totalElements} vehicles)
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => p - 1)}
                aria-label="Previous fleet page"
                className="p-1 rounded border border-gray-300 bg-white disabled:opacity-40 hover:bg-gray-50"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
              <button
                type="button"
                disabled={page >= totalPages - 1}
                onClick={() => setPage((p) => p + 1)}
                aria-label="Next fleet page"
                className="p-1 rounded border border-gray-300 bg-white disabled:opacity-40 hover:bg-gray-50"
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
