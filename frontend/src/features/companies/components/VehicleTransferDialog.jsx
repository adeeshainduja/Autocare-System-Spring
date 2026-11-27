import { useEffect, useState } from 'react';
import { z } from 'zod';
import { AlertCircle, AlertTriangle, ArrowRight, RefreshCw, ShieldAlert, X } from 'lucide-react';
import { vehicleApi } from '../../vehicles/services/vehicleApi';

const transferReasonSchema = z
  .string()
  .trim()
  .min(1, 'Transfer reason is required.')
  .max(500, 'Transfer reason must not exceed 500 characters.');

/**
 * Confirmation modal for transferring vehicle ownership to a target company (Admin only).
 * Enforces optimistic locking (expectedCurrentCustomerId + expectedVersion) and handles HTTP 409 conflicts.
 */
export default function VehicleTransferDialog({
  isOpen,
  vehicle,
  targetCompany,
  onSuccess,
  onConflictRefresh,
  onClose,
}) {
  const [reason, setReason] = useState('');
  const [confirmed, setConfirmed] = useState(false);
  const [fieldError, setFieldError] = useState('');
  const [submitError, setSubmitError] = useState('');
  const [isConflict, setIsConflict] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (isOpen) {
      setReason('');
      setConfirmed(false);
      setFieldError('');
      setSubmitError('');
      setIsConflict(false);
    }
  }, [isOpen, vehicle?.id, vehicle?.version, targetCompany?.id]);

  if (!isOpen || !vehicle || !targetCompany) {
    return null;
  }

  const currentOwnerName = vehicle.companyName || vehicle.customerName || 'Current Owner';

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFieldError('');
    setSubmitError('');
    setIsConflict(false);

    const parsed = transferReasonSchema.safeParse(reason);
    if (!parsed.success) {
      setFieldError(parsed.error.issues[0]?.message || 'Invalid transfer reason.');
      return;
    }

    if (!confirmed) {
      setFieldError('Please confirm that you want to transfer ownership of this vehicle.');
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        targetCustomerId: Number(targetCompany.id),
        expectedCurrentCustomerId: Number(vehicle.customerId),
        expectedVersion: Number(vehicle.version ?? 0),
        reason: parsed.data,
      };
      const res = await vehicleApi.transferOwnership(vehicle.id, payload);
      onSuccess?.(res?.data, res?.message || 'Vehicle ownership transferred successfully.');
    } catch (err) {
      const status = err.response?.status;
      const message =
        err.response?.data?.message || 'Unable to complete vehicle ownership transfer.';
      if (status === 409) {
        setIsConflict(true);
        setSubmitError(
          message ||
            'Ownership or version conflict detected. The vehicle record has been updated by another user.'
        );
        onConflictRefresh?.();
      } else if (status === 403) {
        setSubmitError(
          message || 'Administrator privileges are required to transfer vehicle ownership.'
        );
      } else {
        setSubmitError(message);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="vehicle-transfer-dialog-title"
    >
      <div className="w-full max-w-lg rounded-2xl bg-white shadow-xl border border-gray-200 overflow-hidden">
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200 bg-[#F6F7F9]">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-5 h-5 text-amber-600" />
            <h2
              id="vehicle-transfer-dialog-title"
              className="text-base font-bold text-[#0B1849]"
            >
              Confirm Vehicle Ownership Transfer
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            aria-label="Close transfer dialog"
            className="p-1 rounded-lg text-gray-500 hover:text-gray-700 hover:bg-gray-200"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900 space-y-2">
            <div className="font-semibold flex items-center gap-1.5">
              <AlertTriangle className="w-4 h-4 text-amber-600 flex-shrink-0" />
              <span>
                Transferring vehicle <strong className="font-mono">{vehicle.vehicleNumber}</strong>
              </span>
            </div>
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span className="px-2 py-1 rounded bg-white border border-amber-200 font-semibold text-gray-800">
                {currentOwnerName}
              </span>
              <ArrowRight className="w-4 h-4 text-amber-700" />
              <span className="px-2 py-1 rounded bg-purple-50 border border-purple-200 font-semibold text-purple-900">
                {targetCompany.companyName}
              </span>
            </div>
            <p className="text-[11px] text-amber-800">
              This preserves the registration number, service history, and appends an immutable
              ownership history entry.
            </p>
          </div>

          {submitError && (
            <div
              role="alert"
              className={`p-3 rounded-lg border text-xs flex items-start gap-2 ${
                isConflict
                  ? 'bg-amber-50 border-amber-300 text-amber-900'
                  : 'bg-rose-50 border-rose-200 text-rose-800'
              }`}
            >
              {isConflict ? (
                <RefreshCw className="w-4 h-4 text-amber-700 flex-shrink-0 mt-0.5" />
              ) : (
                <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0 mt-0.5" />
              )}
              <div>
                <p className="font-semibold">
                  {isConflict ? 'Concurrency Conflict (HTTP 409)' : 'Transfer Failed'}
                </p>
                <p className="mt-0.5">{submitError}</p>
              </div>
            </div>
          )}

          <div>
            <label
              htmlFor="transfer-reason"
              className="block text-xs font-bold text-gray-700 mb-1"
            >
              Transfer Reason <span className="text-rose-500">*</span>
            </label>
            <textarea
              id="transfer-reason"
              rows={3}
              maxLength={500}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="e.g., Fleet acquisition / corporate vehicle reassignment"
              className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
            />
          </div>

          <label className="flex items-start gap-2 text-xs text-gray-700 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={confirmed}
              onChange={(e) => {
                setConfirmed(e.target.checked);
                if (e.target.checked) setFieldError('');
              }}
              className="mt-0.5 rounded border-gray-300 text-[#0B1849] focus:ring-[#2563EB]"
            />
            <span>
              I confirm transferring{' '}
              <strong className="font-mono">{vehicle.vehicleNumber}</strong> from{' '}
              <strong>{currentOwnerName}</strong> to <strong>{targetCompany.companyName}</strong>.
            </span>
          </label>

          {fieldError && (
            <p className="text-xs text-rose-600 font-medium">{fieldError}</p>
          )}

          <div className="flex items-center justify-end gap-2 pt-2 border-t border-gray-100">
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
              disabled={submitting || isConflict}
              className="px-4 py-2 text-xs font-semibold text-white bg-amber-600 hover:bg-amber-700 disabled:opacity-60 rounded-lg"
            >
              {submitting ? 'Transferring...' : 'Confirm Transfer'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
