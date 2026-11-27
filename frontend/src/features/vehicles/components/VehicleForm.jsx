import React, { useState, useEffect } from 'react';
import { z } from 'zod';
import { vehicleApi } from '../services/vehicleApi';
import { customerApi } from '../../customers/services/customerApi';
import { AlertCircle, Search, User } from 'lucide-react';

const vehicleSchema = z.object({
  customerId: z.coerce.number().int().positive('Please select a registered customer.'),
  vehicleTypeId: z.coerce.number().int().positive('Please select a vehicle type.'),
  vehicleNumber: z
    .string()
    .trim()
    .min(1, 'Vehicle Registration Number is required.')
    .max(50, 'Vehicle Number must not exceed 50 characters.')
    .refine((val) => /[A-Za-z0-9]/.test(val), {
      message: 'Vehicle registration number must contain at least one letter or digit.',
    }),
  brand: z.string().trim().max(100, 'Brand must not exceed 100 characters.').optional().default(''),
  model: z.string().trim().max(100, 'Model must not exceed 100 characters.').optional().default(''),
  makeModel: z
    .string()
    .trim()
    .max(100, 'Make/Model must not exceed 100 characters.')
    .optional()
    .default(''),
  yearOfManufacture: z
    .string()
    .trim()
    .max(10, 'Year must not exceed 10 characters.')
    .optional()
    .default(''),
  color: z.string().trim().max(50, 'Color must not exceed 50 characters.').optional().default(''),
  chassisNumber: z
    .string()
    .trim()
    .max(100, 'Chassis Number must not exceed 100 characters.')
    .optional()
    .default(''),
  engineNumber: z
    .string()
    .trim()
    .max(100, 'Engine Number must not exceed 100 characters.')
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
  notes: z.string().trim().max(2000, 'Notes must not exceed 2000 characters.').optional().default(''),
});

export default function VehicleForm({
  mode = 'create',
  initialData = null,
  preselectedCustomerId = '',
  initialNumber = '',
  onSubmit,
  onCancel,
  submitLabel,
}) {
  const [form, setForm] = useState({
    customerId: preselectedCustomerId || '',
    vehicleTypeId: '',
    vehicleNumber: initialNumber || '',
    brand: '',
    model: '',
    makeModel: '',
    yearOfManufacture: '',
    color: '',
    chassisNumber: '',
    engineNumber: '',
    driverName: '',
    driverMobile: '',
    currentMileage: '0',
    nextServiceMileage: '',
    notes: '',
  });

  const [vehicleTypes, setVehicleTypes] = useState([]);
  const [customerSearch, setCustomerSearch] = useState('');
  const [customerOptions, setCustomerOptions] = useState([]);
  const [selectedCustomerLabel, setSelectedCustomerLabel] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Load active vehicle types
  useEffect(() => {
    vehicleApi
      .getVehicleTypes(mode === 'create')
      .then((types) => setVehicleTypes(types))
      .catch(() => setVehicleTypes([]));
  }, [mode]);

  // Populate edit data or preselected customer
  useEffect(() => {
    if (initialData) {
      setForm({
        customerId: String(initialData.customerId || ''),
        vehicleTypeId: String(initialData.vehicleTypeId || ''),
        vehicleNumber: initialData.vehicleNumber || '',
        brand: initialData.brand || '',
        model: initialData.model || '',
        makeModel: initialData.makeModel || '',
        yearOfManufacture: initialData.yearOfManufacture || '',
        color: initialData.color || '',
        chassisNumber: initialData.chassisNumber || '',
        engineNumber: initialData.engineNumber || '',
        driverName: initialData.driverName || '',
        driverMobile: initialData.driverMobile || '',
        currentMileage: String(initialData.currentMileage ?? 0),
        nextServiceMileage:
          initialData.nextServiceMileage != null ? String(initialData.nextServiceMileage) : '',
        notes: initialData.notes || '',
      });
      setSelectedCustomerLabel(
        initialData.companyName
          ? `${initialData.companyName} (${initialData.customerName})`
          : initialData.customerName || `Customer #${initialData.customerId}`
      );
    } else if (preselectedCustomerId) {
      customerApi
        .getCustomerById(preselectedCustomerId)
        .then((c) => {
          if (c) {
            setForm((prev) => ({ ...prev, customerId: String(c.id) }));
            setSelectedCustomerLabel(
              c.companyName ? `${c.companyName} (${c.customerName})` : `${c.customerName} (${c.phone})`
            );
          }
        })
        .catch(() => {});
    }
  }, [initialData, preselectedCustomerId]);

  // Paginated/searchable customer lookup (avoids loading all customers)
  useEffect(() => {
    if (mode !== 'create') return;
    let cancelled = false;
    customerApi
      .listCustomers({ search: customerSearch, page: 0, size: 10, status: 'active' })
      .then((data) => {
        if (!cancelled) {
          setCustomerOptions(data?.content || []);
        }
      })
      .catch(() => {
        if (!cancelled) setCustomerOptions([]);
      });
    return () => {
      cancelled = true;
    };
  }, [customerSearch, mode]);

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: '' }));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');

    const parsed = vehicleSchema.safeParse(form);
    if (!parsed.success) {
      const nextErrors = {};
      parsed.error.issues.forEach((issue) => {
        const key = issue.path[0];
        if (key && !nextErrors[key]) {
          nextErrors[key] = issue.message;
        }
      });
      setFieldErrors(nextErrors);
      return;
    }

    const v = parsed.data;
    const basePayload = {
      vehicleTypeId: v.vehicleTypeId,
      vehicleNumber: v.vehicleNumber,
      brand: v.brand || null,
      model: v.model || null,
      makeModel: v.makeModel || null,
      yearOfManufacture: v.yearOfManufacture || null,
      color: v.color || null,
      chassisNumber: v.chassisNumber || null,
      engineNumber: v.engineNumber || null,
      driverName: v.driverName || null,
      driverMobile: v.driverMobile || null,
      currentMileage: v.currentMileage,
      nextServiceMileage: v.nextServiceMileage === '' ? null : v.nextServiceMileage,
      notes: v.notes || null,
    };

    const payload =
      mode === 'create'
        ? { ...basePayload, customerId: v.customerId }
        : {
            ...basePayload,
            ...(initialData?.version != null ? { expectedVersion: initialData.version } : {}),
          };

    setSubmitting(true);
    try {
      await onSubmit(payload);
    } catch (err) {
      const data = err.response?.data;
      if (Array.isArray(data?.errors) && data.errors.length > 0) {
        const mapped = {};
        data.errors.forEach((item) => {
          if (item.field) mapped[item.field] = item.message;
        });
        setFieldErrors(mapped);
      }

      if (err.response?.status === 403) {
        setSubmitError('You do not have permission to save vehicle records.');
      } else {
        setSubmitError(data?.message || 'Unable to save vehicle. Please verify your inputs.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-5">
      {submitError && (
        <div
          role="alert"
          className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-start gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0 mt-0.5" />
          <span>{submitError}</span>
        </div>
      )}

      {/* Customer Selection (Create) or Locked Owner (Edit) */}
      <div>
        <label
          htmlFor="vehicle-customer"
          className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
        >
          Vehicle Owner (Customer) <span className="text-rose-500">*</span>
        </label>
        {mode === 'edit' ? (
          <div className="px-3 py-2.5 text-xs bg-gray-50 border border-gray-200 rounded-lg text-gray-700 flex items-center gap-2">
            <User className="w-4 h-4 text-gray-400" />
            <span className="font-semibold">{selectedCustomerLabel}</span>
            <span className="text-[11px] text-gray-400 ml-auto">
              Ownership transfers are managed separately
            </span>
          </div>
        ) : (
          <div className="space-y-2">
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
              <input
                type="text"
                aria-label="Filter customer options"
                placeholder="Search customer by name or phone..."
                value={customerSearch}
                onChange={(e) => setCustomerSearch(e.target.value)}
                className="w-full pl-8 pr-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
              />
            </div>
            <select
              id="vehicle-customer"
              name="customerId"
              value={form.customerId}
              onChange={(e) => handleChange('customerId', e.target.value)}
              className={`w-full px-3 py-2 text-xs border rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.customerId ? 'border-rose-400' : 'border-gray-300'
              }`}
            >
              <option value="">-- Select Customer --</option>
              {preselectedCustomerId &&
                !customerOptions.some((c) => String(c.id) === String(preselectedCustomerId)) && (
                  <option value={preselectedCustomerId}>
                    {selectedCustomerLabel || `Customer #${preselectedCustomerId}`}
                  </option>
                )}
              {customerOptions.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.companyName ? `${c.companyName} — ` : ''}
                  {c.customerName} ({c.phone})
                </option>
              ))}
            </select>
            {fieldErrors.customerId && (
              <p className="text-xs text-rose-600 font-medium">{fieldErrors.customerId}</p>
            )}
          </div>
        )}
      </div>

      {/* Registration Number & Vehicle Type */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label
            htmlFor="vehicle-number"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Registration Number <span className="text-rose-500">*</span>
          </label>
          <input
            id="vehicle-number"
            name="vehicleNumber"
            type="text"
            maxLength={50}
            required
            value={form.vehicleNumber}
            onChange={(e) => handleChange('vehicleNumber', e.target.value)}
            placeholder="e.g. CAB-1234"
            className={`w-full px-3 py-2 text-xs font-mono uppercase border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.vehicleNumber ? 'border-rose-400 bg-rose-50/30' : 'border-gray-300'
            }`}
          />
          {fieldErrors.vehicleNumber && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.vehicleNumber}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="vehicle-type"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Vehicle Type <span className="text-rose-500">*</span>
          </label>
          <select
            id="vehicle-type"
            name="vehicleTypeId"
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
      </div>

      {/* Brand, Model, Year, Color */}
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div>
          <label htmlFor="vehicle-brand" className="block text-xs font-bold text-gray-700 mb-1">
            Brand
          </label>
          <input
            id="vehicle-brand"
            type="text"
            maxLength={100}
            value={form.brand}
            onChange={(e) => handleChange('brand', e.target.value)}
            placeholder="e.g. Toyota"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
        <div>
          <label htmlFor="vehicle-model" className="block text-xs font-bold text-gray-700 mb-1">
            Model
          </label>
          <input
            id="vehicle-model"
            type="text"
            maxLength={100}
            value={form.model}
            onChange={(e) => handleChange('model', e.target.value)}
            placeholder="e.g. Corolla"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
        <div>
          <label htmlFor="vehicle-year" className="block text-xs font-bold text-gray-700 mb-1">
            Year
          </label>
          <input
            id="vehicle-year"
            type="text"
            maxLength={10}
            value={form.yearOfManufacture}
            onChange={(e) => handleChange('yearOfManufacture', e.target.value)}
            placeholder="e.g. 2021"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
        <div>
          <label htmlFor="vehicle-color" className="block text-xs font-bold text-gray-700 mb-1">
            Color
          </label>
          <input
            id="vehicle-color"
            type="text"
            maxLength={50}
            value={form.color}
            onChange={(e) => handleChange('color', e.target.value)}
            placeholder="e.g. White"
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
      </div>

      {/* Mileage */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label
            htmlFor="vehicle-current-mileage"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Current Mileage (km)
          </label>
          <input
            id="vehicle-current-mileage"
            name="currentMileage"
            type="number"
            min="0"
            value={form.currentMileage}
            onChange={(e) => handleChange('currentMileage', e.target.value)}
            className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.currentMileage ? 'border-rose-400' : 'border-gray-300'
            }`}
          />
          {fieldErrors.currentMileage && (
            <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.currentMileage}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="vehicle-next-mileage"
            className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
          >
            Next Service Mileage (km)
          </label>
          <input
            id="vehicle-next-mileage"
            name="nextServiceMileage"
            type="number"
            min="0"
            value={form.nextServiceMileage}
            onChange={(e) => handleChange('nextServiceMileage', e.target.value)}
            placeholder="Optional"
            className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
              fieldErrors.nextServiceMileage ? 'border-rose-400' : 'border-gray-300'
            }`}
          />
          {fieldErrors.nextServiceMileage && (
            <p className="mt-1 text-xs text-rose-600 font-medium">
              {fieldErrors.nextServiceMileage}
            </p>
          )}
        </div>
      </div>

      {/* Chassis, Engine, Driver */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="vehicle-chassis" className="block text-xs font-bold text-gray-700 mb-1">
            Chassis Number
          </label>
          <input
            id="vehicle-chassis"
            type="text"
            maxLength={100}
            value={form.chassisNumber}
            onChange={(e) => handleChange('chassisNumber', e.target.value)}
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
        <div>
          <label htmlFor="vehicle-engine" className="block text-xs font-bold text-gray-700 mb-1">
            Engine Number
          </label>
          <input
            id="vehicle-engine"
            type="text"
            maxLength={100}
            value={form.engineNumber}
            onChange={(e) => handleChange('engineNumber', e.target.value)}
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="vehicle-driver-name" className="block text-xs font-bold text-gray-700 mb-1">
            Driver Name <span className="text-gray-400 font-normal">(Optional)</span>
          </label>
          <input
            id="vehicle-driver-name"
            type="text"
            maxLength={150}
            value={form.driverName}
            onChange={(e) => handleChange('driverName', e.target.value)}
            className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
        <div>
          <label htmlFor="vehicle-driver-mobile" className="block text-xs font-bold text-gray-700 mb-1">
            Driver Mobile <span className="text-gray-400 font-normal">(Optional)</span>
          </label>
          <input
            id="vehicle-driver-mobile"
            type="text"
            maxLength={50}
            value={form.driverMobile}
            onChange={(e) => handleChange('driverMobile', e.target.value)}
            className="w-full px-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
      </div>

      <div>
        <label htmlFor="vehicle-notes" className="block text-xs font-bold text-gray-700 mb-1">
          Notes
        </label>
        <textarea
          id="vehicle-notes"
          rows={2}
          maxLength={2000}
          value={form.notes}
          onChange={(e) => handleChange('notes', e.target.value)}
          className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
        />
      </div>

      <div className="pt-4 border-t border-gray-100 flex items-center justify-end gap-3">
        {onCancel && (
          <button
            type="button"
            disabled={submitting}
            onClick={onCancel}
            className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
          >
            Cancel
          </button>
        )}
        <button
          type="submit"
          disabled={submitting}
          className="px-5 py-2.5 bg-[#0B1849] hover:bg-[#15286e] text-white rounded-lg text-xs font-semibold shadow-sm transition-colors disabled:opacity-50"
        >
          {submitting
            ? 'Saving...'
            : submitLabel || (mode === 'edit' ? 'Update Vehicle' : 'Register Vehicle')}
        </button>
      </div>
    </form>
  );
}
