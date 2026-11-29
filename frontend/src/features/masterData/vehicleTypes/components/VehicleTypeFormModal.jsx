import React, { useEffect, useState } from 'react';
import { z } from 'zod';
import { AlertCircle, Car, X } from 'lucide-react';
import VehicleTypeImageUpload from './VehicleTypeImageUpload';
import CarpetCategorySelector from './CarpetCategorySelector';
import { vehicleTypeApi } from '../services/vehicleTypeApi';

const vehicleTypeSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, 'Vehicle type name is required.')
    .max(100, 'Vehicle type name must not exceed 100 characters.'),
  description: z
    .string()
    .trim()
    .max(1000, 'Description must not exceed 1000 characters.')
    .optional()
    .default(''),
  enableCarpets: z.boolean().default(false),
  status: z.enum(['active', 'inactive']).default('active'),
});

export default function VehicleTypeFormModal({
  isOpen,
  mode = 'create',
  initialData = null,
  onSubmit,
  onClose,
}) {
  const [form, setForm] = useState({
    name: '',
    description: '',
    enableCarpets: false,
    status: 'active',
  });
  const [selectedFile, setSelectedFile] = useState(null);
  const [imageError, setImageError] = useState('');
  const [availableCategories, setAvailableCategories] = useState([]);
  const [selectedCategoryIds, setSelectedCategoryIds] = useState([]);
  const [initialHadAssociations, setInitialHadAssociations] = useState(false);
  const [confirmDisableCarpets, setConfirmDisableCarpets] = useState(false);
  const [loadedVersion, setLoadedVersion] = useState(null);
  const [loadingCategories, setLoadingCategories] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    let cancelled = false;

    if (mode === 'edit' && initialData) {
      setForm({
        name: initialData.name || '',
        description: initialData.description || '',
        enableCarpets: Boolean(initialData.enableCarpets),
        status: initialData.status || 'active',
      });
    } else {
      setForm({
        name: '',
        description: '',
        enableCarpets: false,
        status: 'active',
      });
    }
    setSelectedFile(null);
    setImageError('');
    setSelectedCategoryIds([]);
    setInitialHadAssociations(false);
    setConfirmDisableCarpets(false);
    setLoadedVersion(mode === 'edit' ? (initialData?.version ?? null) : null);
    setFieldErrors({});
    setSubmitError('');

    setLoadingCategories(true);
    const loadPromise =
      mode === 'edit' && initialData?.id
        ? Promise.all([
            vehicleTypeApi.listCarpetCategories(true),
            vehicleTypeApi.getVehicleTypeCarpetSettings(initialData.id).catch(() => null),
          ])
        : Promise.all([vehicleTypeApi.listCarpetCategories(true), Promise.resolve(null)]);

    loadPromise
      .then(([cats, settings]) => {
        if (cancelled) return;
        const activeList = Array.isArray(cats) ? cats : [];
        const assignedList =
          settings && Array.isArray(settings.categories) ? settings.categories : [];
        const merged = [...activeList];
        assignedList.forEach((assigned) => {
          if (!merged.some((c) => Number(c.id) === Number(assigned.id))) {
            merged.push(assigned);
          }
        });
        setAvailableCategories(merged);
        if (settings && Array.isArray(settings.categories)) {
          const ids = settings.categories.map((c) => Number(c.id));
          setSelectedCategoryIds(ids);
          setInitialHadAssociations(ids.length > 0);
        }
        if (settings?.version != null) {
          setLoadedVersion(settings.version);
        }
      })
      .catch(() => {
        if (!cancelled) setAvailableCategories([]);
      })
      .finally(() => {
        if (!cancelled) setLoadingCategories(false);
      });

    return () => {
      cancelled = true;
    };
  }, [isOpen, mode, initialData]);

  if (!isOpen) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFieldErrors({});
    setSubmitError('');

    const parsed = vehicleTypeSchema.safeParse(form);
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

    if (!form.enableCarpets && initialHadAssociations && !confirmDisableCarpets) {
      setFieldErrors((prev) => ({
        ...prev,
        enableCarpets:
          'Please confirm clearing existing carpet category associations for this vehicle type.',
      }));
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        name: parsed.data.name,
        description: parsed.data.description || null,
        enableCarpets: parsed.data.enableCarpets,
        status: parsed.data.status,
        carpetCategoryIds: parsed.data.enableCarpets ? selectedCategoryIds : [],
        ...(mode === 'edit' && loadedVersion != null ? { expectedVersion: loadedVersion } : {}),
      };
      await onSubmit(payload, selectedFile);
    } catch (err) {
      const data = err.response?.data;
      if (Array.isArray(data?.errors) && data.errors.length > 0) {
        const mapped = {};
        data.errors.forEach((item) => {
          if (item.field) mapped[item.field] = item.message;
        });
        setFieldErrors(mapped);
      }
      setSubmitError(data?.message || 'Unable to save vehicle type.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="vehicle-type-modal-title"
    >
      <div className="bg-white rounded-2xl shadow-xl border border-gray-200 w-full max-w-lg overflow-hidden">
        <div className="px-6 py-4 bg-[#F6F7F9] border-b border-gray-200 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Car className="w-5 h-5 text-[#2563EB]" />
            <h2 id="vehicle-type-modal-title" className="text-base font-bold text-[#0B1849]">
              {mode === 'edit' ? 'Edit Vehicle Type' : 'Add Vehicle Type'}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            aria-label="Close vehicle type modal"
            className="p-1 text-gray-500 hover:text-gray-700 rounded-lg hover:bg-gray-200"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} noValidate className="p-6 space-y-4">
          {submitError && (
            <div
              role="alert"
              className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 flex items-start gap-2"
            >
              <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0 mt-0.5" />
              <span>{submitError}</span>
            </div>
          )}

          <div>
            <label htmlFor="vt-name" className="block text-xs font-bold text-gray-700 mb-1">
              Vehicle Type Name <span className="text-rose-500">*</span>
            </label>
            <input
              id="vt-name"
              type="text"
              maxLength={100}
              value={form.name}
              onChange={(e) => {
                setForm((prev) => ({ ...prev, name: e.target.value }));
                if (fieldErrors.name) setFieldErrors((prev) => ({ ...prev, name: '' }));
              }}
              placeholder="e.g., Pickup Truck"
              className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.name ? 'border-rose-400' : 'border-gray-300'
              }`}
            />
            {fieldErrors.name && (
              <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.name}</p>
            )}
          </div>

          <div>
            <label htmlFor="vt-description" className="block text-xs font-bold text-gray-700 mb-1">
              Description
            </label>
            <textarea
              id="vt-description"
              rows={3}
              maxLength={1000}
              value={form.description}
              onChange={(e) => {
                setForm((prev) => ({ ...prev, description: e.target.value }));
                if (fieldErrors.description) {
                  setFieldErrors((prev) => ({ ...prev, description: '' }));
                }
              }}
              placeholder="Optional description of this vehicle category..."
              className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.description ? 'border-rose-400' : 'border-gray-300'
              }`}
            />
            {fieldErrors.description && (
              <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.description}</p>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-center">
            <div>
              <label htmlFor="vt-status" className="block text-xs font-bold text-gray-700 mb-1">
                Status
              </label>
              <select
                id="vt-status"
                value={form.status}
                onChange={(e) => setForm((prev) => ({ ...prev, status: e.target.value }))}
                className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
              >
                <option value="active">Active</option>
                <option value="inactive">Inactive</option>
              </select>
            </div>

            <label className="flex items-center gap-2 text-xs font-semibold text-gray-700 pt-4 cursor-pointer select-none">
              <input
                type="checkbox"
                checked={form.enableCarpets}
                onChange={(e) => {
                  const checked = e.target.checked;
                  setForm((prev) => ({ ...prev, enableCarpets: checked }));
                  setConfirmDisableCarpets(false);
                  if (fieldErrors.enableCarpets) {
                    setFieldErrors((prev) => ({ ...prev, enableCarpets: '' }));
                  }
                }}
                className="rounded border-gray-300 text-[#0B1849] focus:ring-[#2563EB]"
              />
              <span>Enable Carpet Tracking</span>
            </label>
          </div>

          {form.enableCarpets ? (
            <CarpetCategorySelector
              availableCategories={availableCategories}
              selectedIds={selectedCategoryIds}
              onChangeSelected={setSelectedCategoryIds}
              onCategoryCreated={(created) => {
                setAvailableCategories((prev) =>
                  prev.some((c) => Number(c.id) === Number(created.id)) ? prev : [...prev, created]
                );
              }}
              disabled={submitting}
              loading={loadingCategories}
            />
          ) : initialHadAssociations ? (
            <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900 space-y-2">
              <p>
                Disabling carpet tracking will clear the assigned category associations for this
                vehicle type (global carpet categories will remain intact).
              </p>
              <label className="flex items-center gap-2 font-semibold cursor-pointer">
                <input
                  type="checkbox"
                  checked={confirmDisableCarpets}
                  onChange={(e) => {
                    setConfirmDisableCarpets(e.target.checked);
                    if (e.target.checked && fieldErrors.enableCarpets) {
                      setFieldErrors((prev) => ({ ...prev, enableCarpets: '' }));
                    }
                  }}
                  className="rounded border-amber-400 text-amber-700 focus:ring-amber-500"
                />
                <span>Confirm clearing category associations on save</span>
              </label>
              {fieldErrors.enableCarpets && (
                <p className="text-rose-600 font-medium">{fieldErrors.enableCarpets}</p>
              )}
            </div>
          ) : null}

          <VehicleTypeImageUpload
            selectedFile={selectedFile}
            onFileSelect={setSelectedFile}
            existingImageUrl={mode === 'edit' && initialData?.hasImage ? initialData.imageUrl : null}
            disabled={submitting}
            error={imageError}
            onValidationError={setImageError}
          />

          <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-4 py-2 text-xs font-semibold text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 text-xs font-semibold text-white bg-[#0B1849] hover:bg-[#15286e] disabled:opacity-50 rounded-lg"
            >
              {submitting ? 'Saving...' : mode === 'edit' ? 'Save Changes' : 'Add Vehicle Type'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
