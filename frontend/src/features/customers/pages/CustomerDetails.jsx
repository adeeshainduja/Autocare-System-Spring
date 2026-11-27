import React, { useState, useEffect, useCallback } from 'react';
import { Link, useParams, useLocation } from 'react-router-dom';
import { useAuth } from '../../../context/AuthContext';
import { customerApi } from '../services/customerApi';
import CustomerForm from '../components/CustomerForm';
import ConfirmActionDialog from '../../masterData/services/components/ConfirmActionDialog';
import {
  ArrowLeft,
  Building2,
  User,
  Phone,
  Mail,
  MapPin,
  FileText,
  Car,
  CheckCircle,
  XCircle,
  Edit3,
  AlertCircle,
  RefreshCw,
  MessageSquare,
} from 'lucide-react';

export default function CustomerDetails() {
  const { id } = useParams();
  const location = useLocation();
  const { isAdmin } = useAuth();

  const [customer, setCustomer] = useState(null);
  const [vehicles, setVehicles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState(location.state?.successMessage || '');
  const [editing, setEditing] = useState(false);

  const [confirmStatus, setConfirmStatus] = useState({
    isOpen: false,
    loading: false,
  });

  const loadDetails = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [custData, vehicleList] = await Promise.all([
        customerApi.getCustomerById(id),
        customerApi.getCustomerVehicles(id),
      ]);
      setCustomer(custData);
      setVehicles(vehicleList || []);
    } catch (err) {
      setError(
        err.response?.status === 404
          ? 'Customer profile not found.'
          : err.response?.data?.message || 'Failed to load customer details.'
      );
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadDetails();
  }, [loadDetails]);

  const handleUpdate = async (payload) => {
    const res = await customerApi.updateCustomer(id, payload);
    setCustomer(res.data);
    setEditing(false);
    setSuccessMsg(res?.message || 'Customer profile updated successfully.');
    setTimeout(() => setSuccessMsg(''), 4000);
  };

  const handleToggleStatus = async () => {
    if (!customer) return;
    const nextStatus = customer.status === 'active' ? 'inactive' : 'active';
    setConfirmStatus({ isOpen: true, loading: true });
    setError('');
    try {
      const res = await customerApi.updateCustomerStatus(customer.id, nextStatus);
      setCustomer(res.data);
      setConfirmStatus({ isOpen: false, loading: false });
      setSuccessMsg(res?.message || `Customer status updated to ${nextStatus}.`);
      setTimeout(() => setSuccessMsg(''), 4000);
    } catch (err) {
      setConfirmStatus({ isOpen: false, loading: false });
      setError(err.response?.data?.message || 'Failed to update customer status.');
    }
  };

  if (loading) {
    return (
      <div className="flex-1 flex items-center justify-center py-20">
        <div className="flex flex-col items-center gap-3">
          <RefreshCw className="w-7 h-7 animate-spin text-[#2563EB]" />
          <span className="text-xs text-gray-500 font-medium">Loading customer profile...</span>
        </div>
      </div>
    );
  }

  if (error && !customer) {
    return (
      <div className="flex-1 max-w-3xl w-full mx-auto px-4 py-12">
        <Link
          to="/customers"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-4"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Customer Directory
        </Link>
        <div className="p-6 bg-rose-50 border border-rose-200 rounded-xl text-sm text-rose-800 flex items-center gap-3">
          <AlertCircle className="w-5 h-5 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      </div>
    );
  }

  const isActive = customer.status === 'active';
  const isCompany = customer.customerType === 'company';

  return (
    <div className="flex-1 max-w-5xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div>
        <Link
          to="/customers"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-3"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Customer Directory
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

        {/* Header Card */}
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div className="flex items-start gap-4">
            <div
              className={`p-3 rounded-xl ${
                isCompany ? 'bg-purple-100 text-purple-700' : 'bg-blue-100 text-[#2563EB]'
              }`}
            >
              {isCompany ? <Building2 className="w-6 h-6" /> : <User className="w-6 h-6" />}
            </div>
            <div>
              <div className="flex flex-wrap items-center gap-2 mb-1">
                <span
                  className={`px-2.5 py-0.5 rounded-full text-[11px] font-semibold ${
                    isCompany ? 'bg-purple-100 text-purple-800' : 'bg-blue-100 text-blue-800'
                  }`}
                >
                  {isCompany ? 'Company' : 'Individual'}
                </span>
                <span
                  className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold ${
                    isActive ? 'bg-emerald-100 text-emerald-800' : 'bg-gray-100 text-gray-600'
                  }`}
                >
                  {isActive ? <CheckCircle className="w-3 h-3" /> : <XCircle className="w-3 h-3" />}
                  {isActive ? 'Active' : 'Inactive'}
                </span>
              </div>
              <h1 className="text-2xl font-bold text-[#0B1849]">{customer.customerName}</h1>
              {customer.companyName && (
                <p className="text-sm font-semibold text-purple-700">{customer.companyName}</p>
              )}
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            {!editing && (
              <button
                type="button"
                onClick={() => setEditing(true)}
                className="inline-flex items-center gap-1.5 px-4 py-2 bg-gray-100 hover:bg-gray-200 text-gray-800 text-xs font-semibold rounded-lg transition-colors"
              >
                <Edit3 className="w-3.5 h-3.5" />
                Edit Profile
              </button>
            )}

            {isAdmin && (
              <button
                type="button"
                onClick={() => setConfirmStatus({ isOpen: true, loading: false })}
                className={`px-4 py-2 text-xs font-semibold rounded-lg border transition-colors ${
                  isActive
                    ? 'text-amber-700 bg-amber-50 hover:bg-amber-100 border-amber-200'
                    : 'text-emerald-700 bg-emerald-50 hover:bg-emerald-100 border-emerald-200'
                }`}
              >
                {isActive ? 'Deactivate' : 'Activate'}
              </button>
            )}
          </div>
        </div>
      </div>

      {/* Edit Mode OR Read-only Profile Grid */}
      {editing ? (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 sm:p-8">
          <h2 className="text-base font-bold text-[#0B1849] mb-4">Edit Customer Information</h2>
          <CustomerForm
            mode="edit"
            initialData={customer}
            onSubmit={handleUpdate}
            onCancel={() => setEditing(false)}
            submitLabel="Save Changes"
          />
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Contact Information */}
          <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
            <h2 className="text-sm font-bold uppercase tracking-wider text-gray-500">
              Contact Details
            </h2>
            <div className="space-y-3 text-xs">
              <div className="flex items-center gap-3">
                <Phone className="w-4 h-4 text-gray-400" />
                <div>
                  <div className="text-gray-400">Phone</div>
                  <div className="font-mono font-semibold text-gray-900">{customer.phone}</div>
                </div>
              </div>

              <div className="flex items-center gap-3">
                <Mail className="w-4 h-4 text-gray-400" />
                <div>
                  <div className="text-gray-400">Email</div>
                  <div className="text-gray-900">{customer.email || 'Not provided'}</div>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <MapPin className="w-4 h-4 text-gray-400 mt-0.5" />
                <div>
                  <div className="text-gray-400">Address</div>
                  <div className="text-gray-900">{customer.address || 'Not provided'}</div>
                </div>
              </div>

              <div className="flex items-center gap-3">
                <MessageSquare className="w-4 h-4 text-gray-400" />
                <div>
                  <div className="text-gray-400">SMS Notifications</div>
                  <div className="font-semibold text-gray-900">
                    {customer.smsConsent ? 'Opted In' : 'Opted Out'}
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Business / Notes */}
          <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
            <h2 className="text-sm font-bold uppercase tracking-wider text-gray-500">
              {isCompany ? 'Company Registration & Notes' : 'Profile Notes'}
            </h2>
            <div className="space-y-3 text-xs">
              {isCompany && (
                <>
                  <div>
                    <div className="text-gray-400">Registration Number</div>
                    <div className="font-mono font-semibold text-gray-900">
                      {customer.registrationNumber || 'Not provided'}
                    </div>
                  </div>
                  <div>
                    <div className="text-gray-400">Tax / VAT Number</div>
                    <div className="font-mono font-semibold text-gray-900">
                      {customer.taxNumber || 'Not provided'}
                    </div>
                  </div>
                </>
              )}

              <div className="flex items-start gap-3">
                <FileText className="w-4 h-4 text-gray-400 mt-0.5" />
                <div>
                  <div className="text-gray-400">Notes</div>
                  <div className="text-gray-800 whitespace-pre-line">
                    {customer.notes || 'No notes recorded.'}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Linked Vehicles Section */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mb-4">
          <div className="flex items-center gap-2">
            <Car className="w-5 h-5 text-[#2563EB]" />
            <h2 className="text-base font-bold text-[#0B1849]">
              Registered Vehicles ({vehicles.length})
            </h2>
          </div>
          <Link
            to={`/vehicles/new?customerId=${customer.id}`}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg transition-colors self-start sm:self-auto"
          >
            + Register Vehicle
          </Link>
        </div>

        {vehicles.length === 0 ? (
          <div className="p-8 rounded-xl border border-dashed border-gray-200 bg-[#F6F7F9] text-center">
            <Car className="w-8 h-8 text-gray-300 mx-auto mb-2" />
            <p className="text-sm font-semibold text-gray-700">No vehicles linked yet</p>
            <p className="text-xs text-gray-500 mt-1">
              Click <strong>+ Register Vehicle</strong> above to link a vehicle to this customer.
            </p>
          </div>
        ) : (
          <div className="divide-y divide-gray-200">
            {vehicles.map((v) => (
              <div
                key={v.id}
                className="py-3.5 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 text-xs"
              >
                <div>
                  <Link
                    to={`/vehicles/${v.id}`}
                    className="font-mono font-bold text-sm text-[#0B1849] hover:text-[#2563EB]"
                  >
                    {v.vehicleNumber}
                  </Link>
                  <div className="text-gray-500 mt-0.5">
                    <span className="px-2 py-0.5 rounded bg-blue-50 text-blue-700 font-semibold mr-2">
                      {v.vehicleTypeName}
                    </span>
                    {v.makeModel || [v.brand, v.model].filter(Boolean).join(' ') || 'Vehicle'}
                    {v.yearOfManufacture ? ` (${v.yearOfManufacture})` : ''}
                  </div>
                </div>
                <div className="flex items-center gap-4">
                  <span className="font-mono text-gray-600">
                    {(v.currentMileage ?? 0).toLocaleString()} km
                  </span>
                  <Link
                    to={`/vehicles/${v.id}`}
                    className="px-3 py-1.5 rounded-md bg-gray-100 hover:bg-gray-200 text-gray-700 font-semibold"
                  >
                    View
                  </Link>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      <ConfirmActionDialog
        isOpen={confirmStatus.isOpen}
        variant={isActive ? 'warning' : 'success'}
        title={isActive ? 'Deactivate Customer' : 'Activate Customer'}
        message={
          isActive
            ? `Are you sure you want to deactivate "${customer.customerName}"? Historical records will remain preserved.`
            : `Are you sure you want to activate "${customer.customerName}"?`
        }
        confirmLabel={isActive ? 'Deactivate' : 'Activate'}
        loading={confirmStatus.loading}
        onConfirm={handleToggleStatus}
        onCancel={() => setConfirmStatus({ isOpen: false, loading: false })}
      />
    </div>
  );
}
