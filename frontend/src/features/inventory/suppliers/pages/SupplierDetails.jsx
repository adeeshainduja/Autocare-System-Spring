import React, { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../../../../context/AuthContext';
import { supplierApi } from '../services/supplierApi';
import SupplierForm from '../components/SupplierForm';
import ConfirmActionDialog from '../../../masterData/services/components/ConfirmActionDialog';
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle,
  Edit3,
  Package,
  Power,
  RefreshCw,
  Trash2,
  Truck,
} from 'lucide-react';

export default function SupplierDetails() {
  const { id } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const { isAdmin } = useAuth();

  const [supplier, setSupplier] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState(location.state?.successMessage || '');
  const [editing, setEditing] = useState(false);
  const [confirmStatus, setConfirmStatus] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [actionLoading, setActionLoading] = useState(false);

  const showTempSuccess = (msg) => {
    setSuccessMsg(msg);
    setTimeout(() => setSuccessMsg(''), 4000);
  };

  const loadSupplier = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await supplierApi.getSupplierById(id);
      setSupplier(data);
    } catch (err) {
      setError(
        err.response?.status === 404
          ? 'Supplier not found.'
          : err.response?.data?.message || 'Failed to load supplier details.'
      );
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadSupplier();
  }, [loadSupplier]);

  const handleUpdate = async (payload) => {
    const res = await supplierApi.updateSupplier(id, payload);
    setSupplier(res.data);
    setEditing(false);
    showTempSuccess(res?.message || 'Supplier updated successfully.');
  };

  const handleStatusToggle = async () => {
    setActionLoading(true);
    setError('');
    try {
      const res = await supplierApi.updateSupplierStatus(
        id,
        !supplier.isActive,
        supplier.version
      );
      setSupplier(res.data);
      setConfirmStatus(false);
      showTempSuccess(res?.message || 'Supplier status updated.');
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update supplier status.');
      setConfirmStatus(false);
    } finally {
      setActionLoading(false);
    }
  };

  const handleDelete = async () => {
    setActionLoading(true);
    setError('');
    try {
      await supplierApi.deleteSupplier(id);
      navigate('/inventory/suppliers', { replace: true });
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to delete supplier.');
      setConfirmDelete(false);
    } finally {
      setActionLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="flex-1 flex items-center justify-center py-20">
        <RefreshCw className="w-7 h-7 animate-spin text-[#2563EB]" />
      </div>
    );
  }

  if (error && !supplier) {
    return (
      <div className="flex-1 max-w-3xl w-full mx-auto px-4 py-12">
        <Link
          to="/inventory/suppliers"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-4"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Suppliers
        </Link>
        <div className="p-6 bg-rose-50 border border-rose-200 rounded-xl text-sm text-rose-800 flex items-center gap-3">
          <AlertCircle className="w-5 h-5 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      </div>
    );
  }

  return (
    <div className="flex-1 max-w-4xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div>
        <Link
          to="/inventory/suppliers"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-3"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Suppliers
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

        {error && (
          <div
            role="alert"
            className="mb-4 p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-center gap-2"
          >
            <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0" />
            <span>{error}</span>
          </div>
        )}

        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div className="flex items-start gap-4">
            <div className="p-3 rounded-xl bg-blue-100 text-[#2563EB]">
              <Truck className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-xl font-bold text-[#0B1849]">{supplier.name}</h1>
                <span
                  className={`px-2 py-0.5 rounded-full text-[11px] font-semibold ${
                    supplier.isActive
                      ? 'bg-emerald-50 text-emerald-700'
                      : 'bg-rose-50 text-rose-700'
                  }`}
                >
                  {supplier.isActive ? 'Active' : 'Inactive'}
                </span>
              </div>
              <p className="text-xs text-gray-500 mt-1 font-mono">
                Registration No: {supplier.registrationNumber || 'Not specified'}
              </p>
            </div>
          </div>

          {isAdmin && !editing && (
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => setEditing(true)}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 bg-white hover:bg-gray-50"
              >
                <Edit3 className="w-3.5 h-3.5" />
                Edit
              </button>
              <button
                type="button"
                onClick={() => setConfirmStatus(true)}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 border border-amber-300 rounded-lg text-xs font-semibold text-amber-800 bg-white hover:bg-amber-50"
              >
                <Power className="w-3.5 h-3.5" />
                {supplier.isActive ? 'Deactivate' : 'Activate'}
              </button>
              <button
                type="button"
                onClick={() => setConfirmDelete(true)}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 border border-rose-300 rounded-lg text-xs font-semibold text-rose-700 bg-white hover:bg-rose-50"
              >
                <Trash2 className="w-3.5 h-3.5" />
                Delete
              </button>
            </div>
          )}
        </div>
      </div>

      {editing ? (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6">
          <h2 className="text-base font-bold text-[#0B1849] mb-4">Edit Supplier Profile</h2>
          <SupplierForm
            mode="edit"
            initialData={supplier}
            onSubmit={handleUpdate}
            onCancel={() => setEditing(false)}
          />
        </div>
      ) : (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
          <div>
            <div className="text-gray-400">Mobile</div>
            <div className="font-mono font-semibold text-gray-900">
              {supplier.mobile || 'Not specified'}
            </div>
          </div>
          <div>
            <div className="text-gray-400">Office Phone</div>
            <div className="font-mono font-semibold text-gray-900">
              {supplier.officePhone || 'Not specified'}
            </div>
          </div>
          <div>
            <div className="text-gray-400">Fax</div>
            <div className="font-mono font-semibold text-gray-900">
              {supplier.fax || 'Not specified'}
            </div>
          </div>
          <div>
            <div className="text-gray-400">Address</div>
            <div className="text-gray-900 whitespace-pre-line">
              {supplier.address || 'Not specified'}
            </div>
          </div>
        </div>
      )}

      {/* Future Phase 5.2 / 5.3 / 5.5 Integration Points */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-2">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Package className="w-5 h-5 text-[#2563EB]" />
            <h2 className="text-base font-bold text-[#0B1849]">
              Preferred Products & Branch-Scoped GRNs
            </h2>
          </div>
          <span className="text-[11px] font-semibold px-2.5 py-1 rounded bg-blue-50 text-blue-700">
            Phase 5.2 / 5.3 Integration Point
          </span>
        </div>
        <p className="text-xs text-gray-500">
          Preferred products, branch-scoped Goods Received Notes (GRNs), and supplier payment
          history will appear here once Products (5.2), GRNs (5.3), and Supplier Payments (5.5) are
          implemented.
        </p>
      </div>

      <ConfirmActionDialog
        isOpen={confirmStatus}
        title={supplier.isActive ? 'Deactivate Supplier' : 'Activate Supplier'}
        message={
          supplier.isActive
            ? `Deactivating "${supplier.name}" excludes it from new purchases while preserving historical records.`
            : `Activating "${supplier.name}" makes it available for new purchases.`
        }
        confirmLabel={supplier.isActive ? 'Deactivate' : 'Activate'}
        variant={supplier.isActive ? 'warning' : 'success'}
        loading={actionLoading}
        onConfirm={handleStatusToggle}
        onCancel={() => setConfirmStatus(false)}
      />

      <ConfirmActionDialog
        isOpen={confirmDelete}
        title="Delete Supplier"
        message={`Are you sure you want to delete "${supplier.name}"? Suppliers with purchase/GRN history cannot be deleted.`}
        confirmLabel="Delete"
        variant="danger"
        loading={actionLoading}
        onConfirm={handleDelete}
        onCancel={() => setConfirmDelete(false)}
      />
    </div>
  );
}
