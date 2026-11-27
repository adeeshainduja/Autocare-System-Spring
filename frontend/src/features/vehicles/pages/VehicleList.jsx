import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { vehicleApi } from '../services/vehicleApi';
import VehicleSearch from '../components/VehicleSearch';
import {
  Car,
  Plus,
  Search,
  RefreshCw,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  RotateCcw,
  Eye,
  Gauge,
} from 'lucide-react';

export default function VehicleList() {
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

  const loadVehicles = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await vehicleApi.listVehicles({
        search,
        vehicleTypeId: typeFilter,
        page,
        size: 15,
        sort: 'id,desc',
      });
      const items = data?.content || [];
      setVehicles(items);
      setTotalPages(data?.page?.totalPages ?? data?.totalPages ?? 0);
      setTotalElements(data?.page?.totalElements ?? data?.totalElements ?? items.length);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load registered vehicles.');
    } finally {
      setLoading(false);
    }
  }, [search, typeFilter, page]);

  useEffect(() => {
    loadVehicles();
  }, [loadVehicles]);

  return (
    <div className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-6">
        <div className="flex items-center gap-2.5">
          <div className="p-2 bg-blue-100 rounded-lg text-[#2563EB]">
            <Car className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-bold text-[#0B1849]">Vehicle Registry</h1>
            <p className="text-xs text-gray-500">
              Search registered vehicles by plate number, manage technical details, and link to owners.
            </p>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <span className="inline-flex items-center px-3 py-1.5 rounded-full text-xs font-semibold bg-white text-gray-700 border border-gray-200 shadow-xs">
            Total: {totalElements} {totalElements === 1 ? 'vehicle' : 'vehicles'}
          </span>

          <Link
            to="/vehicles/new"
            className="inline-flex items-center gap-2 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg shadow-sm transition-colors"
          >
            <Plus className="w-4 h-4" />
            Register Vehicle
          </Link>
        </div>
      </div>

      {/* Normalized Plate Lookup */}
      <VehicleSearch />

      {error && (
        <div
          role="alert"
          className="mb-4 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Filter Bar */}
      <div className="bg-white p-4 rounded-xl border border-gray-200 shadow-sm mb-6 flex flex-col md:flex-row gap-3 items-center justify-between">
        <div className="relative w-full md:w-96">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Filter vehicles"
            placeholder="Filter by plate, brand, model, owner, or driver..."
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
            aria-label="Filter by vehicle type"
            value={typeFilter}
            onChange={(e) => {
              setTypeFilter(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] bg-white text-gray-700"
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
              className="inline-flex items-center gap-1 px-3 py-2 text-xs font-semibold text-gray-600 border border-gray-300 rounded-lg hover:bg-gray-50"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset
            </button>
          )}

          <button
            type="button"
            onClick={loadVehicles}
            aria-label="Refresh vehicles"
            className="p-2 border border-gray-300 rounded-lg hover:bg-gray-50 text-gray-600 transition-colors"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {/* Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-left text-xs">
            <thead className="bg-[#F6F7F9] text-gray-600 font-bold uppercase tracking-wider">
              <tr>
                <th scope="col" className="px-6 py-3.5">
                  Registration
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Vehicle Details
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Owner
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Mileage
                </th>
                <th scope="col" className="px-6 py-3.5 text-right">
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200 bg-white">
              {loading ? (
                <tr>
                  <td colSpan="5" className="px-6 py-12 text-center text-gray-500">
                    <RefreshCw className="w-6 h-6 animate-spin mx-auto text-[#2563EB] mb-2" />
                    <span>Loading vehicles...</span>
                  </td>
                </tr>
              ) : vehicles.length === 0 ? (
                <tr>
                  <td colSpan="5" className="px-6 py-12 text-center">
                    <Car className="w-8 h-8 text-gray-300 mx-auto mb-2" />
                    <p className="text-sm font-semibold text-gray-800">No vehicles found.</p>
                    <p className="text-xs text-gray-500 mt-1">
                      Register a vehicle or adjust your search filter.
                    </p>
                  </td>
                </tr>
              ) : (
                vehicles.map((v) => (
                  <tr key={v.id} className="hover:bg-gray-50/70 transition-colors">
                    <td className="px-6 py-4 whitespace-nowrap">
                      <Link
                        to={`/vehicles/${v.id}`}
                        className="font-mono font-bold text-sm text-[#0B1849] hover:text-[#2563EB]"
                      >
                        {v.vehicleNumber}
                      </Link>
                      <div className="text-[11px] font-mono text-gray-400">
                        Norm: {v.vehicleNumberNormalized}
                      </div>
                    </td>
                    <td className="px-6 py-4">
                      <div className="font-semibold text-gray-900">
                        {v.makeModel || [v.brand, v.model].filter(Boolean).join(' ') || 'Unspecified'}
                      </div>
                      <div className="text-[11px] text-gray-500 mt-0.5">
                        <span className="px-2 py-0.5 rounded bg-blue-50 text-blue-700 font-semibold mr-2">
                          {v.vehicleTypeName}
                        </span>
                        {v.yearOfManufacture && <span>{v.yearOfManufacture} • </span>}
                        {v.color}
                      </div>
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      <Link
                        to={`/customers/${v.customerId}`}
                        className="font-semibold text-[#0B1849] hover:underline"
                      >
                        {v.customerName}
                      </Link>
                      {v.companyName && (
                        <div className="text-[11px] text-purple-700">{v.companyName}</div>
                      )}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap font-mono text-gray-700">
                      <span className="inline-flex items-center gap-1">
                        <Gauge className="w-3.5 h-3.5 text-gray-400" />
                        {(v.currentMileage ?? 0).toLocaleString()} km
                      </span>
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-right">
                      <Link
                        to={`/vehicles/${v.id}`}
                        className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold rounded-md text-gray-700 bg-gray-100 hover:bg-gray-200 transition-colors"
                      >
                        <Eye className="w-3.5 h-3.5 text-gray-500" />
                        View
                      </Link>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {totalPages > 1 && (
          <div className="px-6 py-3 bg-[#F6F7F9] border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <div>
              Showing page <span className="font-semibold">{page + 1}</span> of{' '}
              <span className="font-semibold">{totalPages}</span> ({totalElements} total vehicles)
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
