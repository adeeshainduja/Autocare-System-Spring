import React from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { vehicleApi } from '../services/vehicleApi';
import VehicleForm from '../components/VehicleForm';
import { ArrowLeft, Car } from 'lucide-react';

export default function VehicleCreate() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const preselectedCustomerId = searchParams.get('customerId') || '';
  const initialNumber = searchParams.get('number') || '';

  const handleCreate = async (payload) => {
    const res = await vehicleApi.createVehicle(payload);
    const createdId = res?.data?.id;
    if (createdId) {
      navigate(`/vehicles/${createdId}`, {
        state: { successMessage: res?.message || 'Vehicle registered successfully.' },
      });
    } else {
      navigate('/vehicles');
    }
  };

  return (
    <div className="flex-1 max-w-3xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="mb-6">
        <Link
          to="/vehicles"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0B1849] hover:text-[#2563EB] mb-2"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Vehicle Registry
        </Link>
        <div className="flex items-center gap-2.5">
          <div className="p-2 bg-blue-100 rounded-lg text-[#2563EB]">
            <Car className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-bold text-[#0B1849]">Register Vehicle</h1>
            <p className="text-xs text-gray-500">
              Associate a vehicle with a registered customer and active vehicle type.
            </p>
          </div>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 sm:p-8">
        <VehicleForm
          mode="create"
          preselectedCustomerId={preselectedCustomerId}
          initialNumber={initialNumber}
          onSubmit={handleCreate}
          onCancel={() => navigate('/vehicles')}
          submitLabel="Register Vehicle"
        />
      </div>
    </div>
  );
}
