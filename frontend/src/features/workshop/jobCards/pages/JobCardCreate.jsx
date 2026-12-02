import React, { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import { ArrowLeft, Car, AlertCircle, Wrench } from 'lucide-react';
import { vehicleApi } from '../../../vehicles/services/vehicleApi';
import { jobCardApi } from '../services/jobCardApi';

const intakeSchema = z
  .object({
    vehicleId: z.string().min(1, 'Please select a vehicle.'),
    jobDate: z.string().min(1, 'Job date is required.'),
    currentMileage: z.coerce.number().int().min(0, 'Current mileage cannot be negative.'),
    nextServiceMileage: z
      .union([z.literal(''), z.coerce.number().int().min(0, 'Next service mileage cannot be negative.')])
      .optional(),
  })
  .refine(
    (data) =>
      data.nextServiceMileage === '' ||
      data.nextServiceMileage === undefined ||
      Number(data.nextServiceMileage) >= Number(data.currentMileage),
    {
      message: 'Next service mileage cannot be less than current mileage.',
      path: ['nextServiceMileage'],
    }
  );

export default function JobCardCreate() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const preselectedVehicleId = searchParams.get('vehicleId') || '';

  const [vehicles, setVehicles] = useState([]);
  const [technicians, setTechnicians] = useState([]);
  const [vehicleSearch, setVehicleSearch] = useState('');
  const [loadingInit, setLoadingInit] = useState(true);

  const [vehicleId, setVehicleId] = useState(preselectedVehicleId);
  const [jobDate, setJobDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [currentMileage, setCurrentMileage] = useState('0');
  const [nextServiceMileage, setNextServiceMileage] = useState('');
  const [assignedToUserId, setAssignedToUserId] = useState('');
  const [driverName, setDriverName] = useState('');
  const [driverMobile, setDriverMobile] = useState('');
  const [customerNotes, setCustomerNotes] = useState('');
  const [serviceNotes, setServiceNotes] = useState('');

  const [carpetCategories, setCarpetCategories] = useState([]);
  const [carpetsEnabled, setCarpetsEnabled] = useState(false);
  const [carpetQuantities, setCarpetQuantities] = useState({});

  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoadingInit(true);
      try {
        const [vehRes, techRes] = await Promise.all([
          vehicleApi.listVehicles({ page: 0, size: 100 }),
          jobCardApi.listBranchTechnicians(),
        ]);
        if (!active) return;
        setVehicles(vehRes?.content || []);
        setTechnicians(techRes || []);
      } catch {
        // Handled cleanly
      } finally {
        if (active) setLoadingInit(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, []);

  const selectedVehicle = useMemo(
    () => vehicles.find((v) => String(v.id) === String(vehicleId)) || null,
    [vehicles, vehicleId]
  );

  useEffect(() => {
    if (!selectedVehicle) {
      setCarpetsEnabled(false);
      setCarpetCategories([]);
      setCarpetQuantities({});
      return;
    }

    setCurrentMileage(String(selectedVehicle.currentMileage ?? 0));
    setNextServiceMileage(
      selectedVehicle.nextServiceMileage ? String(selectedVehicle.nextServiceMileage) : ''
    );
    setDriverName(selectedVehicle.driverName || '');
    setDriverMobile(selectedVehicle.driverMobile || '');

    let active = true;
    if (selectedVehicle.vehicleTypeId) {
      jobCardApi
        .getVehicleTypeCarpets(selectedVehicle.vehicleTypeId)
        .then((res) => {
          if (!active) return;
          const enabled = Boolean(res?.enableCarpets);
          setCarpetsEnabled(enabled);
          setCarpetCategories(enabled ? res?.carpetCategories || [] : []);
          setCarpetQuantities({});
        })
        .catch(() => {
          if (!active) return;
          setCarpetsEnabled(false);
          setCarpetCategories([]);
        });
    }
    return () => {
      active = false;
    };
  }, [selectedVehicle]);

  const filteredVehicles = useMemo(() => {
    const term = vehicleSearch.trim().toLowerCase();
    if (!term) return vehicles;
    return vehicles.filter(
      (v) =>
        v.vehicleNumber?.toLowerCase().includes(term) ||
        v.customerName?.toLowerCase().includes(term)
    );
  }, [vehicles, vehicleSearch]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (isSubmitting) return;

    const parsed = intakeSchema.safeParse({
      vehicleId,
      jobDate,
      currentMileage,
      nextServiceMileage,
    });

    if (!parsed.success) {
      const nextErrors = {};
      parsed.error.issues.forEach((issue) => {
        nextErrors[issue.path[0]] = issue.message;
      });
      setErrors(nextErrors);
      return;
    }

    setErrors({});
    setServerError('');
    setIsSubmitting(true);

    const carpetsPayload = carpetsEnabled
      ? Object.entries(carpetQuantities)
          .filter(([, qty]) => Number(qty) > 0)
          .map(([catId, qty]) => ({
            carpetCategoryId: Number(catId),
            quantity: Number(qty),
          }))
      : [];

    try {
      const res = await jobCardApi.createJobCard({
        vehicleId: Number(vehicleId),
        jobDate,
        currentMileage: Number(currentMileage),
        nextServiceMileage: nextServiceMileage === '' ? null : Number(nextServiceMileage),
        assignedToUserId: assignedToUserId ? Number(assignedToUserId) : null,
        driverName: driverName.trim() || null,
        driverMobile: driverMobile.trim() || null,
        customerNotes: customerNotes.trim() || null,
        serviceNotes: serviceNotes.trim() || null,
        carpets: carpetsPayload,
      });
      navigate(`/workshop/job-cards/${res.data.id}`, {
        state: { flashSuccess: res.message },
      });
    } catch (err) {
      setServerError(err.response?.data?.message || 'Unable to create Job Card.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div>
        <Link
          to="/workshop/job-cards"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-600 hover:underline mb-2"
        >
          <ArrowLeft className="w-4 h-4" />
          Back to Job Cards
        </Link>
        <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2.5">
          <Wrench className="w-7 h-7 text-blue-600" />
          New Job Card (Vehicle Intake)
        </h1>
      </div>

      {serverError && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm flex items-start gap-2">
          <AlertCircle className="w-5 h-5 shrink-0 mt-0.5" />
          <span>{serverError}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-6" noValidate>
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
          <h2 className="text-base font-semibold text-gray-900 flex items-center gap-2">
            <Car className="w-4 h-4 text-blue-600" />
            1. Vehicle &amp; Intake Details
          </h2>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label htmlFor="jc-vehicle-search" className="block text-xs font-semibold text-gray-600 mb-1">
                Filter Vehicles (Plate / Owner)
              </label>
              <input
                id="jc-vehicle-search"
                type="text"
                value={vehicleSearch}
                onChange={(e) => setVehicleSearch(e.target.value)}
                placeholder="Type plate # or customer name..."
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>

            <div>
              <label htmlFor="jc-vehicle" className="block text-xs font-semibold text-gray-700 mb-1">
                Vehicle <span className="text-red-500">*</span>
              </label>
              <select
                id="jc-vehicle"
                value={vehicleId}
                onChange={(e) => setVehicleId(e.target.value)}
                disabled={loadingInit || isSubmitting}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              >
                <option value="">{loadingInit ? 'Loading vehicles...' : 'Select vehicle'}</option>
                {filteredVehicles.map((v) => (
                  <option key={v.id} value={v.id}>
                    {v.vehicleNumber} — {v.customerName} ({v.vehicleTypeName})
                  </option>
                ))}
              </select>
              {errors.vehicleId && <p className="mt-1 text-xs text-red-600">{errors.vehicleId}</p>}
            </div>
          </div>

          {selectedVehicle && (
            <div className="bg-blue-50 rounded-xl p-3.5 text-xs text-blue-900 flex flex-wrap gap-6">
              <div>
                <span className="font-semibold">Owner:</span> {selectedVehicle.customerName}
              </div>
              <div>
                <span className="font-semibold">Vehicle Type:</span> {selectedVehicle.vehicleTypeName}
              </div>
              <div>
                <span className="font-semibold">Last Recorded Mileage:</span>{' '}
                {Number(selectedVehicle.currentMileage || 0).toLocaleString('en-US')} km
              </div>
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div>
              <label htmlFor="jc-date" className="block text-xs font-semibold text-gray-700 mb-1">
                Intake Date <span className="text-red-500">*</span>
              </label>
              <input
                id="jc-date"
                type="date"
                value={jobDate}
                onChange={(e) => setJobDate(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
              {errors.jobDate && <p className="mt-1 text-xs text-red-600">{errors.jobDate}</p>}
            </div>

            <div>
              <label htmlFor="jc-mileage" className="block text-xs font-semibold text-gray-700 mb-1">
                Current Mileage (km) <span className="text-red-500">*</span>
              </label>
              <input
                id="jc-mileage"
                type="number"
                min="0"
                value={currentMileage}
                onChange={(e) => setCurrentMileage(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
              {errors.currentMileage && <p className="mt-1 text-xs text-red-600">{errors.currentMileage}</p>}
            </div>

            <div>
              <label htmlFor="jc-next-mileage" className="block text-xs font-semibold text-gray-700 mb-1">
                Next Service Mileage (km)
              </label>
              <input
                id="jc-next-mileage"
                type="number"
                min="0"
                value={nextServiceMileage}
                onChange={(e) => setNextServiceMileage(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
              {errors.nextServiceMileage && (
                <p className="mt-1 text-xs text-red-600">{errors.nextServiceMileage}</p>
              )}
            </div>

            <div>
              <label htmlFor="jc-tech" className="block text-xs font-semibold text-gray-700 mb-1">
                Assign Technician
              </label>
              <select
                id="jc-tech"
                value={assignedToUserId}
                onChange={(e) => setAssignedToUserId(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              >
                <option value="">Unassigned</option>
                {technicians.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.name} ({t.role})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="jc-driver" className="block text-xs font-semibold text-gray-700 mb-1">
                Driver Name
              </label>
              <input
                id="jc-driver"
                type="text"
                maxLength={150}
                value={driverName}
                onChange={(e) => setDriverName(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>

            <div>
              <label htmlFor="jc-driver-mobile" className="block text-xs font-semibold text-gray-700 mb-1">
                Driver Mobile
              </label>
              <input
                id="jc-driver-mobile"
                type="text"
                maxLength={50}
                value={driverMobile}
                onChange={(e) => setDriverMobile(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label htmlFor="jc-cust-notes" className="block text-xs font-semibold text-gray-700 mb-1">
                Customer Notes / Complaints
              </label>
              <textarea
                id="jc-cust-notes"
                rows={2}
                maxLength={1000}
                value={customerNotes}
                onChange={(e) => setCustomerNotes(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>
            <div>
              <label htmlFor="jc-svc-notes" className="block text-xs font-semibold text-gray-700 mb-1">
                Service Intake Notes
              </label>
              <textarea
                id="jc-svc-notes"
                rows={2}
                maxLength={1000}
                value={serviceNotes}
                onChange={(e) => setServiceNotes(e.target.value)}
                className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>
          </div>
        </div>

        {/* Carpet Tracking */}
        {carpetsEnabled && carpetCategories.length > 0 && (
          <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-3">
            <h2 className="text-base font-semibold text-gray-900">2. Carpet Intake Tracking</h2>
            <p className="text-xs text-gray-500">
              Record quantities for vehicle carpets received at intake (stored as historical snapshots).
            </p>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              {carpetCategories.map((cat) => (
                <div key={cat.id} className="border border-gray-200 rounded-xl p-3 flex items-center justify-between">
                  <span className="text-sm font-medium text-gray-800">{cat.name}</span>
                  <input
                    aria-label={`Carpet ${cat.name} quantity`}
                    type="number"
                    min="0"
                    value={carpetQuantities[cat.id] ?? 0}
                    onChange={(e) =>
                      setCarpetQuantities((prev) => ({
                        ...prev,
                        [cat.id]: Math.max(0, Number(e.target.value || 0)),
                      }))
                    }
                    className="w-20 px-2 py-1 text-sm text-right border border-gray-300 rounded-lg"
                  />
                </div>
              ))}
            </div>
          </div>
        )}

        <div className="flex justify-end gap-3">
          <Link
            to="/workshop/job-cards"
            className="px-4 py-2.5 rounded-xl text-sm font-semibold bg-gray-100 text-gray-700 hover:bg-gray-200"
          >
            Cancel
          </Link>
          <button
            type="submit"
            disabled={isSubmitting || loadingInit}
            className="px-5 py-2.5 rounded-xl text-sm font-semibold text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-50 shadow-sm"
          >
            {isSubmitting ? 'Creating Job Card...' : 'Create Job Card'}
          </button>
        </div>
      </form>
    </div>
  );
}
