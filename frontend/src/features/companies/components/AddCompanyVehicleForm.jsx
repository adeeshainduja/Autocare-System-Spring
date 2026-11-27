import React, { useState, useEffect } from 'react';
import { z } from 'zod';
import { companyApi } from '../services/companyApi';
import { vehicleApi } from '../../vehicles/services/vehicleApi';
import VehicleTransferDialog from './VehicleTransferDialog';
import { AlertCircle, AlertTriangle, ArrowRightLeft, Building2, Search } from 'lucide-react';

const fleetVehicleSchema = z.object({
  vehicleTypeId: z.coerce.number().int().positive('Please select a vehicle type.'),
  vehicleNumber: z
    .string()
    .trim()
    .min(1, 'Vehicle Registration Number is required.')
    .max(50, 'Vehicle Number must not exceed 50 characters.')
    .refine((v) => /[A-Za-z0-9]/.test(v), {
      message: 'Vehicle registration number must contain at least one letter or digit.',
    }),
  brand: z.string().trim().max(100, 'Brand must not exceed 100 characters.').optional().default(''),
  model: z.string().trim().max(100, 'Model must not exceed 100 characters.').optional().default(''),
  yearOfManufacture: z
    .string()
    .trim()
    .max(10, 'Year must not exceed 10 characters.')
    .optional()
    .default(''),
  driverName: z
    .string()
    .trim()
    .max(150, 'Driver Name must not exceed 150 characters.')
    .optional()
    .default(''),
  driverMobile: z
    .string()
    .trim()
    .max(50, 'Driver Mobile must not exceed 50 characters.')
    .optional()
    .default(''),
  currentMileage: z.coerce
    .number({ invalid_type_error: 'Current mileage must be a number.' })
    .int('Current mileage must be a whole number.')
    .min(0, 'Current mileage cannot be negative.'),
  nextServiceMileage: z
    .union([z.literal(''), z.coerce.number().int().min(0, 'Next service mileage cannot be negative.')])
    .optional()
    .default(''),
  notes: z.string().trim().max(1000, 'Notes must not exceed 1000 characters.').optional().default(''),
});

export default function AddCompanyVehicleForm({ company, isAdmin = false, onSuccess, onCancel }) {
  const [form, setForm] = useState({
    vehicleTypeId: '',
    vehicleNumber: '',
    brand: '',
    model: '',
    yearOfManufacture: '',
    driverName: '',
    driverMobile: '',
    currentMileage: '0',
    nextServiceMileage: '',
    notes: '',
  });
  const [vehicleTypes, setVehicleTypes] = useState([]);
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [existingWarning, setExistingWarning] = useState(null);
  const [checkingPlate, setCheckingPlate] = useState(false);
  const [showTransferDialog, setShowTransferDialog] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    vehicleApi
      .getVehicleTypes(true)
      .then((types) => setVehicleTypes(types))
      .catch(() => setVehicleTypes([]));
  }, []);

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: '' }));
    }
    if (field === 'vehicleNumber' && existingWarning) {
      setExistingWarning(null);
    }
  };

  const handleCheckRegistration = async () => {
    const trimmed = form.vehicleNumber.trim();
    if (!trimmed || !/[A-Za-z0-9]/.test(trimmed)) {
      setFieldErrors((prev) => ({
        ...prev,
        vehicleNumber: 'Enter a valid registration number to check.',
      }));
      return;
    }

    setCheckingPlate(true);
    setExistingWarning(null);
    try {
      const res = await vehicleApi.searchByNumber(trimmed);
      if (res?.exists && res.vehicle) {
        const isSameCompany = Number(res.vehicle.customerId) === Number(company.id);
        setExistingWarning({
          isSameCompany,
          vehicleNumber: res.vehicle.vehicleNumber,
          ownerName: res.vehicle.companyName || res.vehicle.customerName,
          vehicle: res.vehicle,
        });
      }
    } catch {
      // Lookup error does not block form validation
    } finally {
      setCheckingPlate(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');

    const parsed = fleetVehicleSchema.safeParse(form);
    if (!parsed.success) {
      const next = {};
      parsed.error.issues.forEach((issue) => {
        const key = issue.path[0];
        if (key && !next[key]) next[key] = issue.message;
      });
      setFieldErrors(next);
      return;
    }

    const v = parsed.data;
    const payload = {
      vehicleTypeId: v.vehicleTypeId,
      vehicleNumber: v.vehicleNumber,
      brand: v.brand || null,
      model: v.model || null,
      yearOfManufacture: v.yearOfManufacture || null,
      driverName: v.driverName || null,
      driverMobile: v.driverMobile || null,
      currentMileage: v.currentMileage,
      nextServiceMileage: v.nextServiceMileage === '' ? null : v.nextServiceMileage,
      notes: v.notes || null,
    };

    setSubmitting(true);
    try {
      const res = await companyApi.registerCompanyVehicle(company.id, payload);
      onSuccess(res?.message || 'Vehicle added to company fleet.', res?.data);
    } catch (err) {
      const data = err.response?.data;
      if (Array.isArray(data?.errors) && data.errors.length > 0) {
        const mapped = {};
        data.errors.forEach((item) => {
          if (item.field) mapped[item.field] = item.message;
        });
        setFieldErrors(mapped);
      }
      setSubmitError(data?.message || 'Unable to register vehicle under this company.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
    <form onSubmit={handleSubmit} noValidate className="p-4 rounded-xl bg-[#F6F7F9] border border-gray-200 space-y-4">
      <div className="flex items-center justify-between border-b border-gray-200 pb-2.5">
        <div className="flex items-center gap-2 text-xs font-bold text-[#0B1849]">
          <Building2 className="w-4 h-4 text-purple-700" />
          Register Vehicle Under: <span className="text-purple-700">{company.companyName}</span>
        </div>
      </div>

      {submitError && (
        <div
          role="alert"
          className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 flex-shrink-0" />
          <span>{submitError}</span>
        </div>
      )}

      {existingWarning && (
        <div
          role="status"
          className="p-3 rounded-lg bg-amber-50 border border-amber-200 text-xs text-amber-900 flex items-start gap-2"
        >
          <AlertTriangle className="w-4 h-4 text-amber-600 flex-shrink-0 mt-0.5" />
          <div>
            {existingWarning.isSameCompany ? (
              <span>
                Vehicle <strong className="font-mono">{existingWarning.vehicleNumber}</strong> is
                already registered under this company.
              </span>
            ) : (
              <div className="space-y-2">
                <span>
                  Vehicle <strong className="font-mono">{existingWarning.vehicleNumber}</strong>{' '}
                  already belongs to <strong>{existingWarning.ownerName}</strong>.
                </span>
                {isAdmin ? (
                  <div>
                    <button
                      type="button"
                      onClick={() => setShowTransferDialog(true)}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-white bg-amber-600 hover:bg-amber-700 rounded-lg"
                    >
                      <ArrowRightLeft className="w-3.5 h-3.5" />
                      Transfer Ownership to {company.companyName}
                    </button>
                  </div>
                ) : (
                  <p className="text-[11px] font-medium text-amber-800">
                    Administrator access is required to transfer vehicle ownership.
                  </p>
                )}
              </div>
            )}
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="fleet-vehicle-number" className="block text-xs font-bold text-gray-700 mb-1">
            Registration Number <span className="text-rose-500">*</span>
          </label>
          <div className="flex gap-2">
            <input
              id="fleet-vehicle-number"
              type="text"
              maxLength={50}
              value={form.vehicleNumber}
              onChange={(e) => handleChange('vehicleNumber', e.target.value)}
              placeholder="e.g. CAB-1234"
              className={`flex-1 px-3 py-2 text-xs font-mono uppercase border rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.vehicleNumber ? 'border-rose-400' : 'border-gray-300'
              }`}
            />
            <button
              type="button"
              disabled={checkingPlate}
              onClick={handleCheckRegistration}
              className="inline-flex items-center gap-1 px-3 py-2 text-xs font-semibold border border-gray-300 bg-white hover:bg-gray-50 rounded-lg text-gray-700"
            >
              <Search className="w-3.5 h-3.5" />
              {checkingPlate ? '...' : 'Check'}
            </button>
          </div>
          {fieldErrors.vehicleNumber && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.vehicleNumber}</p>
          )}
        </div>

        <div>
          <label htmlFor="fleet-vehicle-type" className="block text-xs font-bold text-gray-700 mb-1">
            Vehicle Type <span className="text-rose-500">*</span>
          </label>
          <select
            id="fleet-vehicle-type"
            value={form.vehicleTypeId}
            onChange={(e) => handleChange('vehicleTypeId', e.target.value)}
            className={`w-full px-3 py-2 text-xs border rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.vehicleTypeId ? 'border-rose-400' : 'border-gray-300'
            }`}
          >
            <option value="">-- Select Vehicle Type --</option>
            {vehicleTypes.map((vt) => (
              <option key={vt.id} value={vt.id}>
                {vt.name}
              </option>
            ))}
          </select>
          {fieldErrors.vehicleTypeId && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.vehicleTypeId}</p>
          )}
        </div>

        <div>
          <label htmlFor="fleet-brand" className="block text-xs font-bold text-gray-700 mb-1">
            Brand
          </label>
          <input
            id="fleet-brand"
            type="text"
            maxLength={100}
            value={form.brand}
            onChange={(e) => handleChange('brand', e.target.value)}
            placeholder="e.g. Toyota"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label htmlFor="fleet-model" className="block text-xs font-bold text-gray-700 mb-1">
            Model
          </label>
          <input
            id="fleet-model"
            type="text"
            maxLength={100}
            value={form.model}
            onChange={(e) => handleChange('model', e.target.value)}
            placeholder="e.g. Hiace"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label htmlFor="fleet-driver-name" className="block text-xs font-bold text-gray-700 mb-1">
            Driver Name
          </label>
          <input
            id="fleet-driver-name"
            type="text"
            maxLength={150}
            value={form.driverName}
            onChange={(e) => handleChange('driverName', e.target.value)}
            placeholder="Assigned driver name"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label htmlFor="fleet-driver-mobile" className="block text-xs font-bold text-gray-700 mb-1">
            Driver Mobile
          </label>
          <input
            id="fleet-driver-mobile"
            type="text"
            maxLength={50}
            value={form.driverMobile}
            onChange={(e) => handleChange('driverMobile', e.target.value)}
            placeholder="0771234567"
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <div>
          <label htmlFor="fleet-current-mileage" className="block text-xs font-bold text-gray-700 mb-1">
            Current Mileage (km)
          </label>
          <input
            id="fleet-current-mileage"
            type="number"
            min="0"
            value={form.currentMileage}
            onChange={(e) => handleChange('currentMileage', e.target.value)}
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
          {fieldErrors.currentMileage && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.currentMileage}</p>
          )}
        </div>

        <div>
          <label htmlFor="fleet-next-mileage" className="block text-xs font-bold text-gray-700 mb-1">
            Next Service Mileage (km)
          </label>
          <input
            id="fleet-next-mileage"
            type="number"
            min="0"
            value={form.nextServiceMileage}
            onChange={(e) => handleChange('nextServiceMileage', e.target.value)}
            placeholder="Optional"
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
      </div>

      <div className="flex justify-end gap-3 pt-2">
        <button
          type="button"
          disabled={submitting}
          onClick={onCancel}
          className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 bg-white hover:bg-gray-50"
        >
          Cancel
        </button>
        <button
          type="submit"
          disabled={submitting}
          className="px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white rounded-lg text-xs font-semibold disabled:opacity-50"
        >
          {submitting ? 'Adding...' : 'Add Vehicle to Fleet'}
        </button>
      </div>
    </form>

    <VehicleTransferDialog
      isOpen={showTransferDialog}
      vehicle={existingWarning?.vehicle}
      targetCompany={company}
      onSuccess={(_transferredVehicle, msg) => {
        setShowTransferDialog(false);
        setExistingWarning(null);
        onSuccess?.(msg || 'Vehicle ownership transferred successfully.');
      }}
      onConflictRefresh={() => {
        handleCheckRegistration();
      }}
      onClose={() => setShowTransferDialog(false)}
    />
    </>
  );
}
