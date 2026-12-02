import React, { useState, useEffect, useCallback } from 'react';
import { useAuth } from '../../../../context/AuthContext';
import { servicesApi } from '../servicesApi';
import ServiceFormModal from '../components/ServiceFormModal';
import ServiceVehiclePricesModal from '../components/ServiceVehiclePricesModal';
import ConfirmActionDialog from '../components/ConfirmActionDialog';
import {
  Wrench,
  Plus,
  Search,
  RefreshCw,
  CheckCircle,
  XCircle,
  AlertCircle,
  Edit3,
  Trash2,
  ChevronLeft,
  ChevronRight,
  RotateCcw,
  DollarSign,
} from 'lucide-react';

export default function ServicesPage() {
  const { isAdmin } = useAuth();

  const [services, setServices] = useState([]);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMessage, setSuccessMessage] = useState('');
  const [policyOfferService, setPolicyOfferService] = useState(null);

  // Create / Edit modal state
  const [formModal, setFormModal] = useState({
    isOpen: false,
    mode: 'create',
    service: null,
  });

  // Vehicle Type Pricing modal state
  const [pricingModal, setPricingModal] = useState({
    isOpen: false,
    service: null,
  });

  // Confirmation modal state (status toggle or delete attempt)
  const [confirmState, setConfirmState] = useState({
    isOpen: false,
    type: null, // 'toggle' | 'delete'
    service: null,
    loading: false,
  });

  const loadServices = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await servicesApi.listServices({
        search,
        status: statusFilter,
        page,
        size: 10,
        sort: 'name,asc',
      });

      const items = data?.content || [];
      setServices(items);
      setTotalPages(data?.page?.totalPages ?? data?.totalPages ?? 0);
      setTotalElements(data?.page?.totalElements ?? data?.totalElements ?? items.length);
    } catch (err) {
      if (err.response?.status === 401) {
        setError('Your session has expired. Please sign in again.');
      } else if (err.response?.status === 403) {
        setError('You do not have permission to view services.');
      } else {
        setError(err.response?.data?.message || 'Failed to load workshop services.');
      }
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter, page]);

  useEffect(() => {
    loadServices();
  }, [loadServices]);

  const showTemporarySuccess = (msg) => {
    setSuccessMessage(msg);
    setPolicyOfferService(null);
    setTimeout(() => setSuccessMessage(''), 4500);
  };

  const handleFormSuccess = (msg) => {
    setFormModal({ isOpen: false, mode: 'create', service: null });
    showTemporarySuccess(msg);
    loadServices();
  };

  const openConfirmToggle = (svc) => {
    setConfirmState({
      isOpen: true,
      type: 'toggle',
      service: svc,
      loading: false,
    });
  };

  const openConfirmDelete = (svc) => {
    setConfirmState({
      isOpen: true,
      type: 'delete',
      service: svc,
      loading: false,
    });
  };

  const handleConfirmAction = async () => {
    const target = confirmState.service;
    if (!target) return;

    setConfirmState((prev) => ({ ...prev, loading: true }));
    setError('');
    setPolicyOfferService(null);

    try {
      if (confirmState.type === 'toggle') {
        const res = await servicesApi.toggleServiceStatus(target.id);
        setConfirmState({ isOpen: false, type: null, service: null, loading: false });
        showTemporarySuccess(
          res?.message || `Updated status for '${target.name}'.`
        );
        loadServices();
      } else if (confirmState.type === 'delete') {
        await servicesApi.deleteService(target.id);
        setConfirmState({ isOpen: false, type: null, service: null, loading: false });
        showTemporarySuccess(`Service '${target.name}' deleted.`);
        loadServices();
      }
    } catch (err) {
      setConfirmState({ isOpen: false, type: null, service: null, loading: false });
      const status = err.response?.status;
      const msg = err.response?.data?.message;

      if (status === 403) {
        setError('Unauthorized: Administrator access is required for this action.');
      } else if (status === 409 && confirmState.type === 'delete') {
        setError(
          msg ||
            'Services cannot be permanently deleted once created. You may deactivate the service instead.'
        );
        if (target.status === 'active') {
          setPolicyOfferService(target);
        }
      } else {
        setError(msg || 'Failed to complete the requested operation.');
      }
    }
  };

  const handleDeactivateFromBanner = async () => {
    if (!policyOfferService) return;
    try {
      const res = await servicesApi.toggleServiceStatus(policyOfferService.id, 'inactive');
      setError('');
      setPolicyOfferService(null);
      showTemporarySuccess(
        res?.message || `Service '${policyOfferService.name}' has been deactivated.`
      );
      loadServices();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to deactivate service.');
    }
  };

  const resetFilters = () => {
    setSearch('');
    setStatusFilter('');
    setPage(0);
  };

  return (
    <div className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-6">
        <div>
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-blue-100 rounded-lg text-[#2563EB]">
              <Wrench className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-2xl font-bold text-[#0B1849]">Service Lists</h1>
              <p className="text-xs text-gray-500">
                Manage master workshop auto care services and availability.
              </p>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <span className="inline-flex items-center px-3 py-1.5 rounded-full text-xs font-semibold bg-white text-gray-700 border border-gray-200 shadow-xs">
            Total: {totalElements} {totalElements === 1 ? 'service' : 'services'}
          </span>

          {isAdmin && (
            <button
              type="button"
              onClick={() => setFormModal({ isOpen: true, mode: 'create', service: null })}
              className="inline-flex items-center gap-2 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg shadow-sm transition-colors"
            >
              <Plus className="w-4 h-4" />
              Add Service
            </button>
          )}
        </div>
      </div>

      {/* Feedback Banners */}
      {successMessage && (
        <div
          role="status"
          className="mb-4 p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-800 flex items-center gap-2"
        >
          <CheckCircle className="w-4 h-4 text-emerald-600 flex-shrink-0" />
          <span>{successMessage}</span>
        </div>
      )}

      {error && (
        <div
          role="alert"
          className="mb-4 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3"
        >
          <div className="flex items-center gap-2">
            <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0" />
            <span>{error}</span>
          </div>
          {policyOfferService && (
            <button
              type="button"
              onClick={handleDeactivateFromBanner}
              className="px-3 py-1.5 rounded-lg bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold transition-colors self-start sm:self-auto"
            >
              Deactivate "{policyOfferService.name}" Instead
            </button>
          )}
        </div>
      )}

      {/* Search & Filter Toolbar */}
      <div className="bg-white p-4 rounded-xl border border-gray-200 shadow-sm mb-6 flex flex-col md:flex-row gap-3 items-center justify-between">
        <div className="relative w-full md:w-96">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Search services"
            placeholder="Search by code, name, or description..."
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
            aria-label="Filter by status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] bg-white text-gray-700 flex-1 md:flex-none"
          >
            <option value="">All Statuses</option>
            <option value="active">Active Only</option>
            <option value="inactive">Inactive Only</option>
          </select>

          {(search || statusFilter) && (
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
            onClick={loadServices}
            title="Refresh list"
            aria-label="Refresh services"
            className="p-2 border border-gray-300 rounded-lg hover:bg-gray-50 text-gray-600 transition-colors"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {/* Services Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-left text-xs">
            <thead className="bg-[#F6F7F9] text-gray-600 font-bold uppercase tracking-wider">
              <tr>
                <th scope="col" className="px-6 py-3.5">
                  Service Code
                </th>
                <th scope="col" className="px-6 py-3.5">
                  Service Name & Description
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
                  <td colSpan="4" className="px-6 py-12 text-center text-gray-500">
                    <RefreshCw className="w-6 h-6 animate-spin mx-auto text-[#2563EB] mb-2" />
                    <span>Loading workshop services...</span>
                  </td>
                </tr>
              ) : services.length === 0 ? (
                <tr>
                  <td colSpan="4" className="px-6 py-12 text-center">
                    <div className="max-w-sm mx-auto">
                      <Wrench className="w-8 h-8 text-gray-300 mx-auto mb-2" />
                      <p className="text-sm font-semibold text-gray-800">No services found.</p>
                      <p className="text-xs text-gray-500 mt-1">
                        {search || statusFilter
                          ? 'Try adjusting your search or status filter criteria.'
                          : 'Get started by adding your first workshop service.'}
                      </p>
                      {isAdmin && !search && !statusFilter && (
                        <button
                          type="button"
                          onClick={() =>
                            setFormModal({ isOpen: true, mode: 'create', service: null })
                          }
                          className="mt-4 inline-flex items-center gap-1.5 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg"
                        >
                          <Plus className="w-3.5 h-3.5" />
                          Add Service
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ) : (
                services.map((svc) => {
                  const isActive = svc.status === 'active';
                  return (
                    <tr key={svc.id} className="hover:bg-gray-50/70 transition-colors">
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span className="font-mono text-xs font-bold text-gray-900 bg-gray-100 px-2.5 py-1 rounded">
                          {svc.code}
                        </span>
                      </td>
                      <td className="px-6 py-4">
                        <div className="font-bold text-gray-900 text-sm">{svc.name}</div>
                        {svc.description && (
                          <div className="text-xs text-gray-500 mt-0.5 line-clamp-2 max-w-xl">
                            {svc.description}
                          </div>
                        )}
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
                          <button
                            type="button"
                            onClick={() => setPricingModal({ isOpen: true, service: svc })}
                            className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold rounded-md text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 transition-colors"
                          >
                            <DollarSign className="w-3.5 h-3.5" />
                            Pricing
                          </button>

                          {isAdmin ? (
                            <>
                              <button
                                type="button"
                                onClick={() =>
                                  setFormModal({ isOpen: true, mode: 'edit', service: svc })
                                }
                                className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold rounded-md text-gray-700 bg-gray-100 hover:bg-gray-200 transition-colors"
                              >
                                <Edit3 className="w-3.5 h-3.5 text-gray-500" />
                                Edit
                              </button>

                              <button
                                type="button"
                                onClick={() => openConfirmToggle(svc)}
                                className={`px-3 py-1.5 text-xs font-semibold rounded-md border transition-colors ${
                                  isActive
                                    ? 'text-amber-700 bg-amber-50 hover:bg-amber-100 border-amber-200'
                                    : 'text-emerald-700 bg-emerald-50 hover:bg-emerald-100 border-emerald-200'
                                }`}
                              >
                                {isActive ? 'Deactivate' : 'Activate'}
                              </button>

                              <button
                                type="button"
                                onClick={() => openConfirmDelete(svc)}
                                aria-label={`Delete ${svc.name}`}
                                title="Delete service"
                                className="inline-flex items-center p-1.5 text-rose-600 hover:bg-rose-50 rounded-md border border-transparent hover:border-rose-200 transition-colors"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            </>
                          ) : (
                            <span className="text-xs text-gray-400 italic">View Only</span>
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

        {/* Pagination Bar */}
        {totalPages > 1 && (
          <div className="px-6 py-3 bg-[#F6F7F9] border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <div>
              Showing page <span className="font-semibold">{page + 1}</span> of{' '}
              <span className="font-semibold">{totalPages}</span> ({totalElements} total services)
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

      {/* Create / Edit Service Modal */}
      <ServiceFormModal
        isOpen={formModal.isOpen}
        mode={formModal.mode}
        service={formModal.service}
        onClose={() => setFormModal({ isOpen: false, mode: 'create', service: null })}
        onSuccess={handleFormSuccess}
      />

      {/* Destructive / Status Change Confirmation Dialog */}
      <ConfirmActionDialog
        isOpen={confirmState.isOpen}
        variant={
          confirmState.type === 'delete'
            ? 'danger'
            : confirmState.service?.status === 'active'
            ? 'warning'
            : 'success'
        }
        title={
          confirmState.type === 'delete'
            ? 'Delete Service'
            : confirmState.service?.status === 'active'
            ? 'Deactivate Service'
            : 'Activate Service'
        }
        message={
          confirmState.type === 'delete'
            ? `Are you sure you want to delete "${confirmState.service?.name}" (${confirmState.service?.code})? Note: Services referenced by historical records or subject to retention policies cannot be permanently deleted and should be deactivated instead.`
            : confirmState.service?.status === 'active'
            ? `Are you sure you want to deactivate "${confirmState.service?.name}"? Deactivated services cannot be added to new job cards while preserving historical records.`
            : `Are you sure you want to activate "${confirmState.service?.name}" so it becomes available in workshop operations?`
        }
        confirmLabel={
          confirmState.type === 'delete'
            ? 'Delete Service'
            : confirmState.service?.status === 'active'
            ? 'Deactivate'
            : 'Activate'
        }
        loading={confirmState.loading}
        onConfirm={handleConfirmAction}
        onCancel={() =>
          setConfirmState({ isOpen: false, type: null, service: null, loading: false })
        }
      />

      <ServiceVehiclePricesModal
        isOpen={pricingModal.isOpen}
        service={pricingModal.service}
        isAdmin={isAdmin}
        onClose={() => setPricingModal({ isOpen: false, service: null })}
        onSaved={(msg) => showTemporarySuccess(msg)}
      />
    </div>
  );
}
