import React, { useEffect, useState } from 'react';
import { X, DollarSign, Save, AlertCircle, CheckCircle } from 'lucide-react';
import { servicesApi } from '../servicesApi';

export default function ServiceVehiclePricesModal({ isOpen, service, isAdmin, onClose, onSaved }) {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!isOpen || !service?.id) return;
    let cancelled = false;
    setLoading(true);
    setError('');

    servicesApi
      .getServiceVehiclePrices(service.id)
      .then((data) => {
        if (!cancelled) {
          setRows(
            (data || []).map((item) => ({
              vehicleTypeId: item.vehicleTypeId,
              vehicleTypeName: item.vehicleTypeName,
              servicePrice: item.servicePrice !== null && item.servicePrice !== undefined ? String(item.servicePrice) : '',
              serviceCost: item.serviceCost !== null && item.serviceCost !== undefined ? String(item.serviceCost) : '',
              configured: item.configured,
            }))
          );
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err.response?.data?.message || 'Failed to load vehicle type prices.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [isOpen, service?.id]);

  if (!isOpen || !service) return null;

  const handleFieldChange = (vehicleTypeId, field, value) => {
    setRows((prev) =>
      prev.map((row) => (row.vehicleTypeId === vehicleTypeId ? { ...row, [field]: value } : row))
    );
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!isAdmin) return;
    setSaving(true);
    setError('');
    try {
      const payload = rows.map((r) => ({
        vehicleTypeId: r.vehicleTypeId,
        servicePrice: r.servicePrice.trim() === '' ? null : Number(r.servicePrice),
        serviceCost: r.serviceCost.trim() === '' ? null : Number(r.serviceCost),
      }));

      for (const entry of payload) {
        if (entry.servicePrice !== null && (Number.isNaN(entry.servicePrice) || entry.servicePrice < 0)) {
          setError('Service price must be a non-negative number.');
          setSaving(false);
          return;
        }
        if (entry.serviceCost !== null && (Number.isNaN(entry.serviceCost) || entry.serviceCost < 0)) {
          setError('Service cost must be a non-negative number.');
          setSaving(false);
          return;
        }
      }

      const res = await servicesApi.updateServiceVehiclePrices(service.id, payload);
      if (onSaved) onSaved(res.message || 'Service prices and costs updated successfully.');
      onClose();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to save vehicle type prices.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-gray-900/60 flex items-center justify-center p-4 overflow-y-auto">
      <div className="bg-white rounded-2xl shadow-xl max-w-2xl w-full overflow-hidden">
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200 bg-gray-50">
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-blue-100 text-blue-700 rounded-lg">
              <DollarSign className="w-4 h-4" />
            </div>
            <div>
              <h2 className="text-base font-bold text-gray-900">
                Vehicle Type Pricing — {service.name}
              </h2>
              <p className="text-xs text-gray-500">
                Code: <span className="font-mono font-semibold">{service.code}</span>
                {!isAdmin && ' • Read-only view'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-gray-500 hover:bg-gray-200"
            aria-label="Close pricing modal"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSave} className="p-6 space-y-4">
          {error && (
            <div className="bg-rose-50 border border-rose-200 text-rose-700 px-4 py-2.5 rounded-xl text-xs flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {loading ? (
            <div className="py-10 text-center text-xs text-gray-500">Loading vehicle type pricing...</div>
          ) : rows.length === 0 ? (
            <div className="py-8 text-center text-xs text-gray-500">
              No active vehicle types configured. Add vehicle types first.
            </div>
          ) : (
            <div className="max-h-96 overflow-y-auto border border-gray-200 rounded-xl">
              <table className="min-w-full divide-y divide-gray-200 text-xs">
                <thead className="bg-gray-50 text-gray-600 font-semibold uppercase">
                  <tr>
                    <th className="px-4 py-3 text-left">Vehicle Type</th>
                    <th className="px-4 py-3 text-right">Selling Price (LKR)</th>
                    {isAdmin && <th className="px-4 py-3 text-right">Internal Cost (LKR)</th>}
                    <th className="px-4 py-3 text-center">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100 bg-white">
                  {rows.map((row) => {
                    const hasPrice = row.servicePrice !== '';
                    return (
                      <tr key={row.vehicleTypeId}>
                        <td className="px-4 py-3 font-semibold text-gray-900">{row.vehicleTypeName}</td>
                        <td className="px-4 py-3 text-right">
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            disabled={!isAdmin}
                            placeholder="Not set"
                            aria-label={`Price for ${row.vehicleTypeName}`}
                            value={row.servicePrice}
                            onChange={(e) =>
                              handleFieldChange(row.vehicleTypeId, 'servicePrice', e.target.value)
                            }
                            className="w-32 px-2.5 py-1.5 text-right border border-gray-300 rounded-lg text-xs disabled:bg-gray-50"
                          />
                        </td>
                        {isAdmin && (
                          <td className="px-4 py-3 text-right">
                            <input
                              type="number"
                              step="0.01"
                              min="0"
                              placeholder="Optional"
                              aria-label={`Cost for ${row.vehicleTypeName}`}
                              value={row.serviceCost}
                              onChange={(e) =>
                                handleFieldChange(row.vehicleTypeId, 'serviceCost', e.target.value)
                              }
                              className="w-32 px-2.5 py-1.5 text-right border border-gray-300 rounded-lg text-xs"
                            />
                          </td>
                        )}
                        <td className="px-4 py-3 text-center">
                          {hasPrice ? (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-100 text-emerald-800">
                              <CheckCircle className="w-3 h-3" />
                              Configured
                            </span>
                          ) : (
                            <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium bg-gray-100 text-gray-600">
                              Pending
                            </span>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}

          <div className="flex items-center justify-end gap-3 pt-2 border-t border-gray-100">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-xs font-semibold text-gray-700 bg-gray-100 hover:bg-gray-200 rounded-lg"
            >
              Close
            </button>
            {isAdmin && (
              <button
                type="submit"
                disabled={saving || loading || rows.length === 0}
                className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-white bg-blue-600 hover:bg-blue-700 rounded-lg disabled:opacity-50"
              >
                <Save className="w-3.5 h-3.5" />
                {saving ? 'Saving...' : 'Save Pricing'}
              </button>
            )}
          </div>
        </form>
      </div>
    </div>
  );
}
