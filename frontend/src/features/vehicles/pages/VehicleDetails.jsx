import React, { useState, useEffect, useCallback } from 'react';
import { Link, useParams, useLocation } from 'react-router-dom';
import { useAuth } from '../../../context/AuthContext';
import { vehicleApi } from '../services/vehicleApi';
import VehicleForm from '../components/VehicleForm';
import {
  ArrowLeft,
  Car,
  User,
  Gauge,
  Edit3,
  CheckCircle,
  AlertCircle,
  RefreshCw,
  FileText,
  Briefcase,
  History,
  ArrowRight,
} from 'lucide-react';

export default function VehicleDetails() {
  const { id } = useParams();
  const location = useLocation();
  const { isAdmin } = useAuth();

  const [vehicle, setVehicle] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState(location.state?.successMessage || '');
  const [editing, setEditing] = useState(false);
  const [ownershipHistoryPage, setOwnershipHistoryPage] = useState({ content: [], number: 0, totalPages: 0 });
  const [historyPageNum, setHistoryPageNum] = useState(0);
  const [loadingHistory, setLoadingHistory] = useState(false);

  const loadVehicle = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await vehicleApi.getVehicleById(id);
      setVehicle(data);
    } catch (err) {
      setError(
        err.response?.status === 404
          ? 'Vehicle record not found.'
          : err.response?.data?.message || 'Failed to load vehicle details.'
      );
    } finally {
      setLoading(false);
    }
  }, [id]);

  const loadOwnershipHistory = useCallback(async () => {
    if (!isAdmin) {
      setOwnershipHistoryPage({ content: [], number: 0, totalPages: 0 });
      return;
    }
    setLoadingHistory(true);
    try {
      const pageData = await vehicleApi.getOwnershipHistory(id, { page: historyPageNum, size: 10 });
      setOwnershipHistoryPage(
        pageData && Array.isArray(pageData.content)
          ? {
              content: pageData.content,
              number: pageData.page?.number ?? pageData.number ?? 0,
              totalPages: pageData.page?.totalPages ?? pageData.totalPages ?? 0,
            }
          : { content: [], number: 0, totalPages: 0 }
      );
    } catch {
      setOwnershipHistoryPage({ content: [], number: 0, totalPages: 0 });
    } finally {
      setLoadingHistory(false);
    }
  }, [id, isAdmin, historyPageNum]);

  useEffect(() => {
    loadVehicle();
    loadOwnershipHistory();
  }, [loadVehicle, loadOwnershipHistory]);

  const handleUpdate = async (payload) => {
    const res = await vehicleApi.updateVehicle(id, payload);
    setVehicle(res.data);
    setEditing(false);
    setSuccessMsg(res?.message || 'Vehicle details updated successfully.');
    setTimeout(() => setSuccessMsg(''), 4000);
  };

  if (loading) {
    return (
      <div className="flex-1 flex items-center justify-center py-20">
        <RefreshCw className="w-7 h-7 animate-spin text-[#2563EB]" />
      </div>
    );
  }

  if (error && !vehicle) {
    return (
      <div className="flex-1 max-w-3xl w-full mx-auto px-4 py-12">
        <Link
          to="/vehicles"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-4"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Vehicle Registry
        </Link>
        <div className="p-6 bg-rose-50 border border-rose-200 rounded-xl text-sm text-rose-800 flex items-center gap-3">
          <AlertCircle className="w-5 h-5 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      </div>
    );
  }

  return (
    <div className="flex-1 max-w-5xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div>
        <Link
          to="/vehicles"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-3"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Vehicle Registry
        </Link>

        {successMsg && (
          <div
            role="status"
            className="mb-4 p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-800 flex items-center gap-2"
          >
            <CheckCircle className="w-4 h-4 text-emerald-600 flex-shrink-0" />
            <span>{successMsg}</span>
          </div>
        )}

        {/* Header */}
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div className="flex items-start gap-4">
            <div className="p-3 rounded-xl bg-blue-100 text-[#2563EB]">
              <Car className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2 mb-1">
                <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-blue-100 text-blue-800">
                  {vehicle.vehicleTypeName}
                </span>
                <span className="font-mono text-[11px] px-2 py-0.5 rounded bg-gray-100 text-gray-600">
                  Normalized: {vehicle.vehicleNumberNormalized}
                </span>
              </div>
              <h1 className="text-2xl font-bold font-mono text-[#0B1849]">
                {vehicle.vehicleNumber}
              </h1>
              <p className="text-sm text-gray-600">
                {vehicle.makeModel || [vehicle.brand, vehicle.model].filter(Boolean).join(' ') || 'Vehicle'}
                {vehicle.yearOfManufacture ? ` (${vehicle.yearOfManufacture})` : ''}
              </p>
            </div>
          </div>

          {!editing && (
            <button
              type="button"
              onClick={() => setEditing(true)}
              className="inline-flex items-center gap-1.5 px-4 py-2 bg-gray-100 hover:bg-gray-200 text-gray-800 text-xs font-semibold rounded-lg transition-colors self-start sm:self-auto"
            >
              <Edit3 className="w-3.5 h-3.5" />
              Edit Vehicle
            </button>
          )}
        </div>
      </div>

      {editing ? (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 sm:p-8">
          <h2 className="text-base font-bold text-[#0B1849] mb-4">Edit Vehicle Information</h2>
          <VehicleForm
            mode="edit"
            initialData={vehicle}
            onSubmit={handleUpdate}
            onCancel={() => setEditing(false)}
            submitLabel="Save Vehicle Changes"
          />
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Owner & Driver */}
          <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
            <h2 className="text-sm font-bold uppercase tracking-wider text-gray-500">
              Owner & Driver
            </h2>
            <div className="space-y-3 text-xs">
              <div className="flex items-start gap-3">
                <User className="w-4 h-4 text-gray-400 mt-0.5" />
                <div>
                  <div className="text-gray-400">Registered Customer</div>
                  <Link
                    to={`/customers/${vehicle.customerId}`}
                    className="font-bold text-sm text-[#2563EB] hover:underline"
                  >
                    {vehicle.customerName}
                  </Link>
                  {vehicle.companyName && (
                    <div className="text-purple-700 font-medium">{vehicle.companyName}</div>
                  )}
                </div>
              </div>

              <div>
                <div className="text-gray-400">Driver Name</div>
                <div className="font-semibold text-gray-900">
                  {vehicle.driverName || 'Not specified'}
                </div>
              </div>

              <div>
                <div className="text-gray-400">Driver Mobile</div>
                <div className="font-mono font-semibold text-gray-900">
                  {vehicle.driverMobile || 'Not specified'}
                </div>
              </div>
            </div>
          </div>

          {/* Technical Specs & Mileage */}
          <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
            <h2 className="text-sm font-bold uppercase tracking-wider text-gray-500">
              Technical & Mileage Details
            </h2>
            <div className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <div className="text-gray-400">Current Mileage</div>
                <div className="font-mono font-bold text-gray-900 flex items-center gap-1">
                  <Gauge className="w-3.5 h-3.5 text-[#2563EB]" />
                  {(vehicle.currentMileage ?? 0).toLocaleString()} km
                </div>
              </div>
              <div>
                <div className="text-gray-400">Next Service Mileage</div>
                <div className="font-mono font-semibold text-gray-900">
                  {vehicle.nextServiceMileage != null
                    ? `${vehicle.nextServiceMileage.toLocaleString()} km`
                    : 'Not set'}
                </div>
              </div>
              <div>
                <div className="text-gray-400">Color</div>
                <div className="text-gray-900">{vehicle.color || 'N/A'}</div>
              </div>
              <div>
                <div className="text-gray-400">Chassis Number</div>
                <div className="font-mono text-gray-900">{vehicle.chassisNumber || 'N/A'}</div>
              </div>
              <div>
                <div className="text-gray-400">Engine Number</div>
                <div className="font-mono text-gray-900">{vehicle.engineNumber || 'N/A'}</div>
              </div>
            </div>
            {vehicle.notes && (
              <div className="pt-2 border-t border-gray-100 text-xs flex items-start gap-2">
                <FileText className="w-4 h-4 text-gray-400 mt-0.5" />
                <div className="text-gray-700 whitespace-pre-line">{vehicle.notes}</div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Immutable Ownership Transfer History (Section 4.4.3) */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <History className="w-5 h-5 text-[#2563EB]" />
            <h2 className="text-base font-bold text-[#0B1849]">Ownership Transfer History</h2>
          </div>
          <span className="text-[11px] font-semibold px-2.5 py-1 rounded bg-slate-100 text-slate-700">
            Immutable Audit Log
          </span>
        </div>

        {!isAdmin ? (
          <p className="text-xs text-gray-500">
            Administrator privileges are required to view vehicle ownership transfer history.
          </p>
        ) : loadingHistory ? (
          <p className="text-xs text-gray-500">Loading ownership history...</p>
        ) : ownershipHistoryPage.content.length === 0 ? (
          <p className="text-xs text-gray-500">
            No ownership transfers recorded for{' '}
            <span className="font-mono font-semibold">{vehicle.vehicleNumber}</span>.
          </p>
        ) : (
          <div className="space-y-3">
            <div className="divide-y divide-gray-100">
              {ownershipHistoryPage.content.map((entry) => (
                <div key={entry.id} className="py-3 first:pt-0 last:pb-0 text-xs space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-1.5 font-semibold text-gray-900">
                      <span>{entry.previousOwnerName || `Customer #${entry.previousCustomerId}`}</span>
                      <ArrowRight className="w-3.5 h-3.5 text-gray-400" />
                      <span className="text-purple-800">
                        {entry.newOwnerName || `Customer #${entry.newCustomerId}`}
                      </span>
                    </div>
                    <span className="text-[11px] text-gray-500 font-mono">
                      {entry.transferredAt ? new Date(entry.transferredAt).toLocaleString() : ''}
                    </span>
                  </div>
                  <div className="text-[11px] text-gray-600 flex flex-wrap gap-x-4 gap-y-1">
                    <span>
                      Authorized by: <strong>{entry.transferredByName || 'System'}</strong>
                    </span>
                    {entry.reason && <span>Reason: {entry.reason}</span>}
                  </div>
                </div>
              ))}
            </div>
            {ownershipHistoryPage.totalPages > 1 && (
              <div className="flex items-center justify-between pt-2 border-t border-gray-100 text-xs">
                <span className="text-gray-500">
                  Page {ownershipHistoryPage.number + 1} of {ownershipHistoryPage.totalPages}
                </span>
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={ownershipHistoryPage.number <= 0}
                    onClick={() => setHistoryPageNum((p) => Math.max(0, p - 1))}
                    className="px-2.5 py-1 border border-gray-300 rounded text-gray-700 disabled:opacity-50"
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    disabled={ownershipHistoryPage.number + 1 >= ownershipHistoryPage.totalPages}
                    onClick={() => setHistoryPageNum((p) => p + 1)}
                    className="px-2.5 py-1 border border-gray-300 rounded text-gray-700 disabled:opacity-50"
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Future Job Card & Service History Integration Point */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6">
        <div className="flex items-center justify-between mb-3">
          <div className="flex items-center gap-2">
            <Briefcase className="w-5 h-5 text-[#2563EB]" />
            <h2 className="text-base font-bold text-[#0B1849]">Service History & Job Cards</h2>
          </div>
          <span className="text-[11px] font-semibold px-2.5 py-1 rounded bg-blue-50 text-blue-700">
            Phase 5 Integration Point
          </span>
        </div>
        <p className="text-xs text-gray-500">
          Ongoing job cards and completed service history for{' '}
          <span className="font-mono font-semibold">{vehicle.vehicleNumber}</span> will appear here
          once the Job Card module (Phase 5) is implemented.
        </p>
      </div>
    </div>
  );
}
