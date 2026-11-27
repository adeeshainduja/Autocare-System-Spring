import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { customerApi } from '../services/customerApi';
import CustomerForm from '../components/CustomerForm';
import { ArrowLeft, UserPlus } from 'lucide-react';

export default function CustomerCreate() {
  const navigate = useNavigate();

  const handleCreate = async (payload) => {
    const res = await customerApi.createCustomer(payload);
    const createdId = res?.data?.id;
    if (createdId) {
      navigate(`/customers/${createdId}`, {
        state: { successMessage: res?.message || 'Customer registered successfully.' },
      });
    } else {
      navigate('/customers');
    }
  };

  return (
    <div className="flex-1 max-w-3xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="mb-6">
        <Link
          to="/customers"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-2"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Customer Directory
        </Link>
        <div className="flex items-center gap-2.5">
          <div className="p-2 bg-blue-100 rounded-lg text-[#2563EB]">
            <UserPlus className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-bold text-[#0B1849]">New Customer Registration</h1>
            <p className="text-xs text-gray-500">
              Register an individual or corporate customer profile. Phone duplicates are automatically detected.
            </p>
          </div>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 sm:p-8">
        <CustomerForm
          mode="create"
          onSubmit={handleCreate}
          onCancel={() => navigate('/customers')}
          submitLabel="Register Customer"
        />
      </div>
    </div>
  );
}
