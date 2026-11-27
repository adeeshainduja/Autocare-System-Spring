import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../../context/AuthContext';
import { companyApi } from '../services/companyApi';
import CompanyForm from '../components/CompanyForm';
import { ArrowLeft, Building2 } from 'lucide-react';

export default function CompanyCreate() {
  const navigate = useNavigate();
  const { isAdmin } = useAuth();

  const handleCreate = async (payload) => {
    const res = await companyApi.createCompany(payload);
    const createdId = res?.data?.id;
    if (createdId) {
      navigate(`/companies/${createdId}`, {
        state: { successMessage: res?.message || 'Company registered successfully.' },
      });
    } else {
      navigate('/companies');
    }
  };

  return (
    <div className="flex-1 max-w-3xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="mb-6">
        <Link
          to="/companies"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-2"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Companies
        </Link>
        <div className="flex items-center gap-2.5">
          <div className="p-2 bg-purple-100 rounded-lg text-purple-700">
            <Building2 className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-bold text-[#0B1849]">Register Corporate Customer</h1>
            <p className="text-xs text-gray-500">
              Creates a corporate customer profile and initializes its credit account atomically.
            </p>
          </div>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 sm:p-8">
        <CompanyForm
          mode="create"
          isAdmin={isAdmin}
          onSubmit={handleCreate}
          onCancel={() => navigate('/companies')}
          submitLabel="Register Company"
        />
      </div>
    </div>
  );
}
