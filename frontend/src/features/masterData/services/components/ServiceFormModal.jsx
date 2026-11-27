import React, { useState, useEffect } from 'react';
import { servicesApi } from '../servicesApi';
import { AlertCircle, Wrench, X } from 'lucide-react';

const INITIAL_FORM = {
  code: '',
  name: '',
  description: '',
  status: 'active',
};

export default function ServiceFormModal({
  isOpen,
  mode = 'create',
  service = null,
  onClose,
  onSuccess,
}) {
  const [form, setForm] = useState(INITIAL_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!isOpen) return;

    setFieldErrors({});
    setSubmitError('');

    if (mode === 'edit' && service) {
      setForm({
        code: service.code || '',
        name: service.name || '',
        description: service.description || '',
        status: service.status || 'active',
      });
    } else {
      setForm(INITIAL_FORM);
      let cancelled = false;
      servicesApi
        .getSuggestedCode()
        .then((suggestedCode) => {
          if (!cancelled && suggestedCode) {
            setForm((prev) => (prev.code ? prev : { ...prev, code: suggestedCode }));
          }
        })
        .catch(() => {
          // Non-critical suggestion failure should not block creation
        });
      return () => {
        cancelled = true;
      };
    }
  }, [isOpen, mode, service]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && !submitting) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, submitting, onClose]);

  if (!isOpen) return null;

  const validateClient = () => {
    const errors = {};
    const trimmedCode = form.code.trim();
    const trimmedName = form.name.trim();
    const trimmedDesc = form.description.trim();

    if (!trimmedCode) {
      errors.code = 'Service Code is required.';
    } else if (trimmedCode.length > 50) {
      errors.code = 'Service Code must not exceed 50 characters.';
    }

    if (!trimmedName) {
      errors.name = 'Service Name is required.';
    } else if (trimmedName.length > 150) {
      errors.name = 'Service Name must not exceed 150 characters.';
    }

    if (trimmedDesc.length > 1000) {
      errors.description = 'Description must not exceed 1000 characters.';
    }

    if (!['active', 'inactive'].includes(form.status)) {
      errors.status = 'Status must be either Active or Inactive.';
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');

    if (!validateClient()) {
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        code: form.code.trim(),
        name: form.name.trim(),
        description: form.description.trim() || null,
        status: form.status,
      };

      const response =
        mode === 'edit' && service
          ? await servicesApi.updateService(service.id, payload)
          : await servicesApi.createService(payload);

      onSuccess(
        response?.message ||
          (mode === 'edit' ? 'Service updated successfully.' : 'Service added successfully.')
      );
    } catch (err) {
      const data = err.response?.data;
      if (Array.isArray(data?.errors) && data.errors.length > 0) {
        const mapped = {};
        data.errors.forEach((item) => {
          if (item.field) {
            mapped[item.field] = item.message;
          }
        });
        setFieldErrors(mapped);
      }

      if (err.response?.status === 403) {
        setSubmitError('You do not have administrator permission to modify services.');
      } else {
        setSubmitError(data?.message || 'Unable to save service. Please review your inputs.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: '' }));
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="service-modal-title"
    >
      <div className="bg-white rounded-2xl shadow-xl border border-gray-200 w-full max-w-lg overflow-hidden">
        <div className="px-6 py-4 bg-[#0B1849] text-white flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Wrench className="w-5 h-5 text-blue-400" />
            <h3 id="service-modal-title" className="text-base font-bold">
              {mode === 'edit' ? 'Edit Service' : 'Add Service'}
            </h3>
          </div>
          <button
            type="button"
            disabled={submitting}
            onClick={onClose}
            aria-label="Close modal"
            className="text-gray-300 hover:text-white disabled:opacity-50"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {submitError && (
          <div
            role="alert"
            className="mx-6 mt-4 p-3 bg-rose-50 border border-rose-200 rounded-lg text-xs font-medium text-rose-700 flex items-center gap-2"
          >
            <AlertCircle className="w-4 h-4 flex-shrink-0" />
            <span>{submitError}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate className="p-6 space-y-4">
          {/* Service Code */}
          <div>
            <label
              htmlFor="service-code"
              className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
            >
              Service Code <span className="text-rose-500">*</span>
            </label>
            <input
              id="service-code"
              name="code"
              type="text"
              maxLength={50}
              required
              value={form.code}
              onChange={(e) => handleChange('code', e.target.value)}
              placeholder="e.g. SRV-001"
              className={`w-full px-3 py-2 text-xs font-mono border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.code ? 'border-rose-400 bg-rose-50/40' : 'border-gray-300'
              }`}
            />
            {fieldErrors.code && (
              <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.code}</p>
            )}
          </div>

          {/* Service Name */}
          <div>
            <label
              htmlFor="service-name"
              className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
            >
              Service Name <span className="text-rose-500">*</span>
            </label>
            <input
              id="service-name"
              name="name"
              type="text"
              maxLength={150}
              required
              value={form.name}
              onChange={(e) => handleChange('name', e.target.value)}
              placeholder="e.g. Full Service, Oil Change, Brake Repair"
              className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.name ? 'border-rose-400 bg-rose-50/40' : 'border-gray-300'
              }`}
            />
            {fieldErrors.name && (
              <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.name}</p>
            )}
          </div>

          {/* Description */}
          <div>
            <label
              htmlFor="service-description"
              className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
            >
              Description <span className="text-gray-400 font-normal normal-case">(Optional)</span>
            </label>
            <textarea
              id="service-description"
              name="description"
              rows={3}
              maxLength={1000}
              value={form.description}
              onChange={(e) => handleChange('description', e.target.value)}
              placeholder="Brief description of what this service includes..."
              className={`w-full px-3 py-2 text-xs border rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] ${
                fieldErrors.description ? 'border-rose-400 bg-rose-50/40' : 'border-gray-300'
              }`}
            />
            <div className="mt-1 flex justify-between items-center">
              {fieldErrors.description ? (
                <p className="text-xs text-rose-600 font-medium">{fieldErrors.description}</p>
              ) : (
                <span />
              )}
              <span className="text-[11px] text-gray-400">
                {form.description.length}/1000
              </span>
            </div>
          </div>

          {/* Status */}
          <div>
            <label
              htmlFor="service-status"
              className="block text-xs font-bold uppercase tracking-wider text-gray-700 mb-1"
            >
              Status <span className="text-rose-500">*</span>
            </label>
            <select
              id="service-status"
              name="status"
              value={form.status}
              onChange={(e) => handleChange('status', e.target.value)}
              className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB] bg-white"
            >
              <option value="active">Active</option>
              <option value="inactive">Inactive</option>
            </select>
            {fieldErrors.status && (
              <p className="mt-1 text-xs text-rose-600 font-medium">{fieldErrors.status}</p>
            )}
          </div>

          <div className="pt-3 border-t border-gray-100 flex justify-end gap-3">
            <button
              type="button"
              disabled={submitting}
              onClick={onClose}
              className="px-4 py-2 border border-gray-300 rounded-lg text-xs font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-5 py-2 bg-[#2563EB] hover:bg-blue-700 text-white rounded-lg text-xs font-semibold shadow-sm transition-colors disabled:opacity-50"
            >
              {submitting
                ? 'Saving...'
                : mode === 'edit'
                ? 'Update Service'
                : 'Save Service'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
