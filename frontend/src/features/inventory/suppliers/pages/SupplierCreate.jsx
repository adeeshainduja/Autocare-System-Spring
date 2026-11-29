import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { supplierApi } from '../services/supplierApi';
import SupplierForm from '../components/SupplierForm';
import { ArrowLeft, Truck } from 'lucide-react';

export default function SupplierCreate() {
  const navigate = useNavigate();

  const handleCreate = async (payload) => {
    const res = await supplierApi.createSupplier(payload);
    navigate(`/inventory/suppliers/${res.data.id}`, {
      state: { successMessage: res?.message || 'Supplier created successfully.' },
    });
  };

  return (
    <div className="flex-1 max-w-3xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div>
        <Link
          to="/inventory/suppliers"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-3"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Suppliers
        </Link>
        <div className="flex items-center gap-2">
          <Truck className="w-6 h-6 text-[#2563EB]" />
          <h1 className="text-2xl font-bold text-[#0B1849]">Register Supplier</h1>
        </div>
        <p className="text-xs text-gray-500 mt-1">
          Add a new global supplier to the AutoCare inventory directory.
        </p>
      </div>

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6">
        <SupplierForm
          mode="create"
          onSubmit={handleCreate}
          onCancel={() => navigate('/inventory/suppliers')}
        />
      </div>
    </div>
  );
}
