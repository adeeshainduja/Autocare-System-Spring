import React, { useState, useEffect, useCallback } from 'react';
import { Link, useParams, useLocation } from 'react-router-dom';
import { useAuth } from '../../../context/AuthContext';
import { companyApi } from '../services/companyApi';
import CompanyForm from '../components/CompanyForm';
import CreditAccountForm from '../components/CreditAccountForm';
import CompanyFleetTable from '../components/CompanyFleetTable';
import AddCompanyVehicleForm from '../components/AddCompanyVehicleForm';
import {
  ArrowLeft,
  Building2,
  CreditCard,
  Car,
  Edit3,
  CheckCircle,
  XCircle,
  AlertCircle,
  RefreshCw,
  Shield,
  Plus,
} from 'lucide-react';

export default function CompanyDetails() {
  const { id } = useParams();
  const location = useLocation();
  const { isAdmin } = useAuth();

  const [company, setCompany] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState(location.state?.successMessage || '');
  const [editingProfile, setEditingProfile] = useState(false);
  const [editingCredit, setEditingCredit] = useState(false);
  const [showAddVehicle, setShowAddVehicle] = useState(false);
  const [fleetRefreshKey, setFleetRefreshKey] = useState(0);

  const loadCompany = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await companyApi.getCompanyById(id);
      setCompany(data);
    } catch (err) {
      setError(
        err.response?.status === 404
          ? 'Company account not found.'
          : err.response?.data?.message || 'Failed to load company details.'
      );
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadCompany();
  }, [loadCompany]);

  const showTempSuccess = (msg) => {
    setSuccessMsg(msg);
    setTimeout(() => setSuccessMsg(''), 4500);
  };

  const handleUpdateProfile = async (payload) => {
    const res = await companyApi.updateCompany(id, payload);
    setCompany(res.data);
    setEditingProfile(false);
    showTempSuccess(res?.message || 'Company profile updated successfully.');
  };

  const handleUpdateCredit = async (payload) => {
    const res = await companyApi.updateCreditAccount(id, payload);
    setCompany((prev) => (prev ? { ...prev, creditAccount: res.data } : prev));
    setEditingCredit(false);
    showTempSuccess(res?.message || 'Credit account configuration updated.');
  };

  const handleVehicleAdded = (msg) => {
    setShowAddVehicle(false);
    setFleetRefreshKey((k) => k + 1);
    setCompany((prev) =>
      prev ? { ...prev, vehicleCount: (prev.vehicleCount ?? 0) + 1 } : prev
    );
    showTempSuccess(msg || 'Vehicle added to company fleet.');
  };

  const handleInitializeCredit = async () => {
    setError('');
    try {
      const res = await companyApi.initializeCreditAccount(id);
      setCompany((prev) => (prev ? { ...prev, creditAccount: res.data } : prev));
      showTempSuccess(res?.message || 'Credit account initialized.');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to initialize credit account.');
    }
  };

  if (loading) {
    return (
      <div className="flex-1 flex items-center justify-center py-20">
        <RefreshCw className="w-7 h-7 animate-spin text-[#2563EB]" />
      </div>
    );
  }

  if (error && !company) {
    return (
      <div className="flex-1 max-w-3xl w-full mx-auto px-4 py-12">
        <Link
          to="/companies"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-4"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Companies
        </Link>
        <div className="p-6 bg-rose-50 border border-rose-200 rounded-xl text-sm text-rose-800 flex items-center gap-3">
          <AlertCircle className="w-5 h-5 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      </div>
    );
  }

  const isActive = company.status === 'active';
  const credit = company.creditAccount;

  return (
    <div className="flex-1 max-w-5xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div>
        <Link
          to="/companies"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-3"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Companies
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
            <div className="p-3 rounded-xl bg-purple-100 text-purple-700">
              <Building2 className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2 mb-1">
                <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-purple-100 text-purple-800">
                  Corporate Account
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
              <h1 className="text-2xl font-bold text-[#0B1849]">{company.companyName}</h1>
              <p className="text-xs text-gray-500 mt-0.5">
                Contact: <span className="font-semibold text-gray-800">{company.customerName}</span> •{' '}
                <span className="font-mono">{company.phone}</span>
              </p>
            </div>
          </div>

          {!editingProfile && (
            <button
              type="button"
              onClick={() => setEditingProfile(true)}
              className="inline-flex items-center gap-1.5 px-4 py-2 bg-gray-100 hover:bg-gray-200 text-gray-800 text-xs font-semibold rounded-lg transition-colors self-start sm:self-auto"
            >
              <Edit3 className="w-3.5 h-3.5" />
              Edit Profile
            </button>
          )}
        </div>
      </div>

      {/* Company Profile Edit OR Read-Only */}
      {editingProfile && (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 sm:p-8">
          <h2 className="text-base font-bold text-[#0B1849] mb-4">Edit Company Profile</h2>
          <CompanyForm
            mode="edit"
            initialData={company}
            isAdmin={isAdmin}
            onSubmit={handleUpdateProfile}
            onCancel={() => setEditingProfile(false)}
          />
        </div>
      )}

      {/* Credit Account Card (Admin Only) */}
      {isAdmin && (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div className="flex items-center gap-2">
              <CreditCard className="w-5 h-5 text-[#2563EB]" />
              <h2 className="text-base font-bold text-[#0B1849]">Credit Account Configuration</h2>
            </div>

            {!editingCredit && (
              credit ? (
                <button
                  type="button"
                  onClick={() => setEditingCredit(true)}
                  className="inline-flex items-center gap-1.5 px-3.5 py-1.5 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg self-start sm:self-auto"
                >
                  <Shield className="w-3.5 h-3.5" />
                  Configure Credit
                </button>
              ) : (
                <button
                  type="button"
                  onClick={handleInitializeCredit}
                  className="inline-flex items-center gap-1.5 px-3.5 py-1.5 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg self-start sm:self-auto"
                >
                  Initialize Credit Account
                </button>
              )
            )}
          </div>

          {editingCredit && credit ? (
            <CreditAccountForm
              creditAccount={credit}
              onSubmit={handleUpdateCredit}
              onCancel={() => setEditingCredit(false)}
            />
          ) : credit ? (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs">
              <div className="p-3.5 rounded-xl bg-[#F6F7F9] border border-gray-200">
                <div className="text-gray-500">Credit Limit</div>
                <div className="text-base font-mono font-bold text-[#0B1849] mt-0.5">
                  LKR {Number(credit.creditLimit).toLocaleString(undefined, { minimumFractionDigits: 2 })}
                </div>
              </div>
              <div className="p-3.5 rounded-xl bg-[#F6F7F9] border border-gray-200">
                <div className="text-gray-500">Payment Terms</div>
                <div className="text-base font-bold text-[#0B1849] mt-0.5">
                  {credit.paymentTermsLabel}
                </div>
              </div>
              <div className="p-3.5 rounded-xl bg-[#F6F7F9] border border-gray-200">
                <div className="text-gray-500">Opening Balance</div>
                <div className="text-base font-mono font-bold text-gray-800 mt-0.5">
                  LKR {Number(credit.openingBalance).toLocaleString(undefined, { minimumFractionDigits: 2 })}
                </div>
              </div>
              <div className="p-3.5 rounded-xl bg-[#F6F7F9] border border-gray-200">
                <div className="text-gray-500">Credit Status</div>
                <div className="text-base font-bold capitalize text-gray-900 mt-0.5">
                  {credit.status}
                </div>
              </div>
            </div>
          ) : (
            <div className="p-4 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-800">
              No credit account is initialized for this company yet.
            </div>
          )}
        </div>
      )}

      {/* Company Fleet Management (Section 4.4.2) */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="flex items-center gap-2">
            <Car className="w-5 h-5 text-[#2563EB]" />
            <h2 className="text-base font-bold text-[#0B1849]">
              Company Fleet ({company.vehicleCount ?? 0})
            </h2>
          </div>

          {!showAddVehicle && isActive && (
            <button
              type="button"
              onClick={() => setShowAddVehicle(true)}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg self-start sm:self-auto"
            >
              <Plus className="w-3.5 h-3.5" />
              Add Vehicle to Fleet
            </button>
          )}
        </div>

        {showAddVehicle && (
          <AddCompanyVehicleForm
            company={company}
            isAdmin={isAdmin}
            onSuccess={handleVehicleAdded}
            onCancel={() => setShowAddVehicle(false)}
          />
        )}

        <CompanyFleetTable companyId={company.id} refreshKey={fleetRefreshKey} />
      </div>
    </div>
  );
}
