import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../../../../context/AuthContext';
import { vehicleTypeApi } from '../services/vehicleTypeApi';
import VehicleTypeFormModal from '../components/VehicleTypeFormModal';
import ConfirmActionDialog from '../../services/components/ConfirmActionDialog';
import {
  AlertCircle,
  Car,
  CheckCircle,
  Edit3,
  Plus,
  Power,
  RefreshCw,
  Search,
  Shield,
} from 'lucide-react';

export default function VehicleTypesPage() {
  const { isAdmin } = useAuth();

  const [vehicleTypes, setVehicleTypes] = useState([]);
  const [pageInfo, setPageInfo] = useState({ number: 0, totalPages: 0, totalElements: 0 });
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [modalMode, setModalMode] = useState('create');
  const [selectedType, setSelectedType] = useState(null);

  const [confirmTarget, setConfirmTarget] = useState(null);
  const [statusLoading, setStatusLoading] = useState(false);

  const showTempSuccess = (msg) => {
    setSuccessMsg(msg);
    setTimeout(() => setSuccessMsg(''), 4000);
  };

  const loadVehicleTypes = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await vehicleTypeApi.listVehicleTypesPaged({
        search,
        status: statusFilter,
        page,
        size: 10,
      });
      setVehicleTypes(Array.isArray(data?.content) ? data.content : []);
      setPageInfo({
        number: data?.page?.number ?? data?.number ?? 0,
        totalPages: data?.page?.totalPages ?? data?.totalPages ?? 0,
        totalElements: data?.page?.totalElements ?? data?.totalElements ?? 0,
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load vehicle types.');
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter, page]);

  useEffect(() => {
    loadVehicleTypes();
  }, [loadVehicleTypes]);

  const handleCreate = async (payload, selectedFile) => {
    const { carpetCategoryIds, ...vtPayload } = payload;
    const res = await vehicleTypeApi.createVehicleType(vtPayload);
    let current = res?.data;

    if (current?.id && vtPayload.enableCarpets) {
      try {
        const csRes = await vehicleTypeApi.updateVehicleTypeCarpetSettings(current.id, {
          enableCarpets: true,
          carpetCategoryIds: carpetCategoryIds || [],
          ...(current.version != null ? { expectedVersion: current.version } : {}),
        });
        if (csRes?.data?.version != null) {
          current = { ...current, version: csRes.data.version };
        }
      } catch (csErr) {
        setModalMode('edit');
        setSelectedType(current);
        await loadVehicleTypes();
        const errMsg = csErr.response?.data?.message || 'Carpet settings could not be saved.';
        throw {
          response: {
            data: {
              message: `Vehicle type '${current.name}' was created, but carpet settings failed: ${errMsg} You can retry saving without creating a duplicate.`,
            },
          },
        };
      }
    }

    if (selectedFile && current?.id) {
      try {
        await vehicleTypeApi.uploadVehicleTypeImage(current.id, selectedFile);
      } catch (uploadErr) {
        setModalMode('edit');
        setSelectedType(current);
        await loadVehicleTypes();
        const errMsg = uploadErr.response?.data?.message || 'Image upload failed.';
        throw {
          response: {
            data: {
              message: `Vehicle type '${current.name}' was saved, but image upload failed: ${errMsg} You can retry uploading the image now.`,
            },
          },
        };
      }
    }
    setModalOpen(false);
    showTempSuccess(res?.message || 'Vehicle type added successfully.');
    await loadVehicleTypes();
  };

  const handleUpdate = async (payload, selectedFile) => {
    const { carpetCategoryIds, expectedVersion, ...vtPayload } = payload;
    const res = await vehicleTypeApi.updateVehicleType(selectedType.id, {
      ...vtPayload,
      ...(expectedVersion != null ? { expectedVersion } : {}),
    });
    let current = res?.data || selectedType;

    try {
      const csRes = await vehicleTypeApi.updateVehicleTypeCarpetSettings(selectedType.id, {
        enableCarpets: Boolean(vtPayload.enableCarpets),
        carpetCategoryIds: vtPayload.enableCarpets ? carpetCategoryIds || [] : [],
        ...(current?.version != null ? { expectedVersion: current.version } : {}),
      });
      if (csRes?.data?.version != null) {
        current = { ...current, version: csRes.data.version };
      }
    } catch (csErr) {
      setSelectedType(current);
      await loadVehicleTypes();
      const errMsg = csErr.response?.data?.message || 'Carpet settings could not be saved.';
      throw {
        response: {
          data: {
            message: `Vehicle type details were saved, but carpet settings failed: ${errMsg} Please review and retry.`,
          },
        },
      };
    }

    if (selectedFile) {
      try {
        await vehicleTypeApi.uploadVehicleTypeImage(selectedType.id, selectedFile);
      } catch (uploadErr) {
        setSelectedType(current);
        await loadVehicleTypes();
        const errMsg = uploadErr.response?.data?.message || 'Image upload failed.';
        throw {
          response: {
            data: {
              message: `Vehicle type & carpet settings were saved, but image upload failed: ${errMsg} You can retry uploading the image.`,
            },
          },
        };
      }
    }
    setModalOpen(false);
    setSelectedType(null);
    showTempSuccess(res?.message || 'Vehicle type updated successfully.');
    await loadVehicleTypes();
  };

  const handleConfirmStatusToggle = async () => {
    if (!confirmTarget) return;
    const nextStatus = confirmTarget.status === 'active' ? 'inactive' : 'active';
    setStatusLoading(true);
    setError('');
    try {
      const res = await vehicleTypeApi.updateVehicleTypeStatus(confirmTarget.id, nextStatus);
      setConfirmTarget(null);
      showTempSuccess(res?.message || 'Vehicle type status updated.');
      await loadVehicleTypes();
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update vehicle type status.');
      setConfirmTarget(null);
    } finally {
      setStatusLoading(false);
    }
  };

  return (
    <div className="flex-1 max-w-6xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Car className="w-6 h-6 text-[#2563EB]" />
            <h1 className="text-2xl font-bold text-[#0B1849]">Vehicle Types</h1>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-100 text-blue-800">
              {pageInfo.totalElements} Total
            </span>
          </div>
          <p className="text-xs text-gray-500 mt-1">
            Manage vehicle categories, carpet tracking flags, and active availability for registration.
          </p>
        </div>

        {isAdmin ? (
          <button
            type="button"
            onClick={() => {
              setModalMode('create');
              setSelectedType(null);
              setModalOpen(true);
            }}
            className="inline-flex items-center gap-1.5 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg self-start sm:self-auto"
          >
            <Plus className="w-4 h-4" />
            Add Vehicle Type
          </button>
        ) : (
          <div className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 text-xs font-medium">
            <Shield className="w-3.5 h-3.5" />
            View-Only Mode
          </div>
        )}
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

      {/* Search & Status Filters */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-4 flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Search vehicle types"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search by vehicle type name or description..."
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

      {/* Vehicle Types Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
        {loading ? (
          <div className="flex items-center justify-center py-14">
            <RefreshCw className="w-6 h-6 animate-spin text-[#2563EB]" />
          </div>
        ) : vehicleTypes.length === 0 ? (
          <div className="py-12 text-center text-xs text-gray-500">
            No vehicle types match the current filter criteria.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-xs">
              <thead className="bg-[#F6F7F9]">
                <tr>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Name
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Description
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Carpet Tracking
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Status
                  </th>
                  {isAdmin && (
                    <th className="px-4 py-3 text-right font-bold text-gray-600 uppercase tracking-wider">
                      Actions
                    </th>
                  )}
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {vehicleTypes.map((vt) => (
                  <tr key={vt.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-semibold text-[#0B1849]">
                      <div className="flex items-center gap-3">
                        {vt.hasImage && vt.imageUrl ? (
                          <img
                            src={vt.imageUrl}
                            alt={vt.name}
                            onError={(e) => {
                              e.currentTarget.style.display = 'none';
                            }}
                            className="w-9 h-9 rounded-lg object-cover border border-gray-200 flex-shrink-0"
                          />
                        ) : (
                          <div className="w-9 h-9 rounded-lg bg-slate-100 border border-gray-200 flex items-center justify-center flex-shrink-0">
                            <Car className="w-4 h-4 text-gray-400" />
                          </div>
                        )}
                        <span>{vt.name}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-gray-600 max-w-md truncate">
                      {vt.description || '—'}
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`px-2 py-0.5 rounded-full text-[11px] font-semibold ${
                          vt.enableCarpets
                            ? 'bg-blue-50 text-blue-700'
                            : 'bg-gray-100 text-gray-600'
                        }`}
                      >
                        {vt.enableCarpets
                          ? `Enabled (${vt.carpetCategoryCount ?? 0})`
                          : 'Disabled'}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`px-2 py-0.5 rounded-full text-[11px] font-semibold capitalize ${
                          vt.status === 'active'
                            ? 'bg-emerald-50 text-emerald-700'
                            : 'bg-rose-50 text-rose-700'
                        }`}
                      >
                        {vt.status}
                      </span>
                    </td>
                    {isAdmin && (
                      <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => {
                            setModalMode('edit');
                            setSelectedType(vt);
                            setModalOpen(true);
                          }}
                          className="inline-flex items-center gap-1 px-2.5 py-1 border border-gray-300 rounded-md text-gray-700 hover:bg-gray-100 font-medium"
                        >
                          <Edit3 className="w-3 h-3" />
                          Edit
                        </button>
                        <button
                          type="button"
                          onClick={() => setConfirmTarget(vt)}
                          className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-md font-medium ${
                            vt.status === 'active'
                              ? 'border border-amber-300 text-amber-800 hover:bg-amber-50'
                              : 'border border-emerald-300 text-emerald-800 hover:bg-emerald-50'
                          }`}
                        >
                          <Power className="w-3 h-3" />
                          {vt.status === 'active' ? 'Deactivate' : 'Activate'}
                        </button>
                      </td>
                    )}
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

      <VehicleTypeFormModal
        isOpen={modalOpen}
        mode={modalMode}
        initialData={selectedType}
        onSubmit={modalMode === 'edit' ? handleUpdate : handleCreate}
        onClose={() => {
          setModalOpen(false);
          setSelectedType(null);
        }}
      />

      <ConfirmActionDialog
        isOpen={Boolean(confirmTarget)}
        title={
          confirmTarget?.status === 'active'
            ? 'Deactivate Vehicle Type'
            : 'Activate Vehicle Type'
        }
        message={
          confirmTarget?.status === 'active'
            ? `Deactivating "${confirmTarget?.name}" will exclude it from new vehicle registrations while preserving all existing vehicles and history.`
            : `Activating "${confirmTarget?.name}" will make it available for new vehicle registrations.`
        }
        confirmLabel={confirmTarget?.status === 'active' ? 'Deactivate' : 'Activate'}
        variant={confirmTarget?.status === 'active' ? 'warning' : 'success'}
        loading={statusLoading}
        onConfirm={handleConfirmStatusToggle}
        onCancel={() => setConfirmTarget(null)}
      />
    </div>
  );
}
