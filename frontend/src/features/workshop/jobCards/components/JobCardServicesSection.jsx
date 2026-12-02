import React, { useEffect, useState } from 'react';
import { Wrench, Plus, Minus, Trash2, Edit3, Check, X, AlertCircle, DollarSign } from 'lucide-react';
import { servicesApi } from '../../../masterData/services/servicesApi';
import { jobCardApi } from '../services/jobCardApi';

function formatLkr(value) {
  const num = Number(value || 0);
  return `LKR ${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export default function JobCardServicesSection({
  jobCard,
  isAdmin,
  technicians = [],
  onUpdated,
  onError,
}) {
  const isFinishedOrCancelled = ['completed', 'delivered', 'cancelled'].includes(jobCard.status);

  const [catalogServices, setCatalogServices] = useState([]);
  const [catalogSearch, setCatalogSearch] = useState('');
  const [selectedServiceId, setSelectedServiceId] = useState('');
  const [priceResolution, setPriceResolution] = useState(null);
  const [quantity, setQuantity] = useState('1');
  const [customPrice, setCustomPrice] = useState('');
  const [technicianName, setTechnicianName] = useState(jobCard.assignedToName || '');
  const [notes, setNotes] = useState('');
  const [adding, setAdding] = useState(false);
  const [busyItemId, setBusyItemId] = useState(null);

  // Inline edit state for an existing service line
  const [editingItemId, setEditingItemId] = useState(null);
  const [editForm, setEditForm] = useState({
    customPrice: '',
    technicianName: '',
    notes: '',
  });

  useEffect(() => {
    setTechnicianName((prev) => prev || jobCard.assignedToName || '');
  }, [jobCard.assignedToName]);

  useEffect(() => {
    if (isFinishedOrCancelled) return;
    let cancelled = false;
    servicesApi
      .listServices({ search: catalogSearch, status: 'active', page: 0, size: 25, sort: 'name,asc' })
      .then((data) => {
        if (!cancelled) {
          setCatalogServices(data?.content || []);
        }
      })
      .catch(() => {
        if (!cancelled) setCatalogServices([]);
      });
    return () => {
      cancelled = true;
    };
  }, [catalogSearch, isFinishedOrCancelled]);

  const handleSelectService = async (serviceId) => {
    setSelectedServiceId(serviceId);
    setPriceResolution(null);
    setCustomPrice('');
    if (!serviceId) return;
    try {
      const resolved = await jobCardApi.getServicePrice(jobCard.id, serviceId);
      setPriceResolution(resolved);
    } catch {
      setPriceResolution(null);
    }
  };

  const handleAddService = async (e) => {
    e.preventDefault();
    if (!selectedServiceId || isFinishedOrCancelled) return;
    setAdding(true);
    try {
      const payload = {
        serviceId: Number(selectedServiceId),
        quantity: quantity ? Number(quantity) : 1,
        technicianName: technicianName.trim() || null,
        notes: notes.trim() || null,
        customPrice: isAdmin && customPrice.trim() !== '' ? Number(customPrice) : null,
        expectedVersion: jobCard.version,
      };
      const res = await jobCardApi.addServiceLine(jobCard.id, payload);
      setSelectedServiceId('');
      setPriceResolution(null);
      setQuantity('1');
      setCustomPrice('');
      setNotes('');
      onUpdated(res);
    } catch (err) {
      onError(err.response?.data?.message || 'Failed to add service to job card.');
    } finally {
      setAdding(false);
    }
  };

  const handleQuantityStep = async (item, action) => {
    if (isFinishedOrCancelled) return;
    setBusyItemId(item.id);
    try {
      const res = await jobCardApi.updateServiceLine(jobCard.id, item.id, {
        action,
        expectedVersion: jobCard.version,
      });
      onUpdated(res);
    } catch (err) {
      onError(err.response?.data?.message || 'Failed to update service quantity.');
    } finally {
      setBusyItemId(null);
    }
  };

  const handleRemove = async (item) => {
    if (isFinishedOrCancelled) return;
    setBusyItemId(item.id);
    try {
      const res = await jobCardApi.removeServiceLine(jobCard.id, item.id, jobCard.version);
      onUpdated(res);
    } catch (err) {
      onError(err.response?.data?.message || 'Failed to remove service line.');
    } finally {
      setBusyItemId(null);
    }
  };

  const startEdit = (item) => {
    setEditingItemId(item.id);
    setEditForm({
      customPrice: item.pricePending ? '' : String(item.unitPrice ?? ''),
      technicianName: item.technicianName || '',
      notes: item.notes || '',
    });
  };

  const handleSaveEdit = async (item) => {
    setBusyItemId(item.id);
    try {
      const canEditPrice = isAdmin || item.pricePending;
      const payload = {
        technicianName: editForm.technicianName,
        notes: editForm.notes,
        customPrice:
          canEditPrice && editForm.customPrice.trim() !== ''
            ? Number(editForm.customPrice)
            : null,
        expectedVersion: jobCard.version,
      };
      const res = await jobCardApi.updateServiceLine(jobCard.id, item.id, payload);
      setEditingItemId(null);
      onUpdated(res);
    } catch (err) {
      onError(err.response?.data?.message || 'Failed to update service item.');
    } finally {
      setBusyItemId(null);
    }
  };

  const services = jobCard.services || [];

  return (
    <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-gray-100 pb-4">
        <div className="flex items-center gap-2.5">
          <div className="p-2 bg-blue-50 text-blue-600 rounded-xl">
            <Wrench className="w-4 h-4" />
          </div>
          <div>
            <h2 className="text-base font-semibold text-gray-900">Services &amp; Labor</h2>
            <p className="text-xs text-gray-500">
              Vehicle-type pricing for <span className="font-semibold">{jobCard.vehicleTypeName}</span>
            </p>
          </div>
        </div>

        <div className="flex items-center gap-4 text-xs">
          <div className="bg-gray-50 border border-gray-200 rounded-xl px-3.5 py-2">
            <span className="text-gray-500">Service Total: </span>
            <span className="font-bold text-gray-900">{formatLkr(jobCard.serviceTotal)}</span>
          </div>
          <div className="bg-blue-50 border border-blue-200 rounded-xl px-3.5 py-2">
            <span className="text-blue-700">Grand Total: </span>
            <span className="font-bold text-blue-900">{formatLkr(jobCard.grandTotal)}</span>
          </div>
        </div>
      </div>

      {!isFinishedOrCancelled && (
        <form onSubmit={handleAddService} className="bg-gray-50 border border-gray-200 rounded-xl p-4 space-y-3">
          <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
            <div className="md:col-span-2 space-y-1.5">
              <label className="block text-xs font-semibold text-gray-700">Search &amp; Select Service</label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={catalogSearch}
                  onChange={(e) => setCatalogSearch(e.target.value)}
                  placeholder="Filter services..."
                  aria-label="Filter catalog services"
                  className="w-1/2 px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white"
                />
                <select
                  value={selectedServiceId}
                  onChange={(e) => handleSelectService(e.target.value)}
                  aria-label="Select Service"
                  className="w-1/2 px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white"
                >
                  <option value="">-- Choose service --</option>
                  {catalogServices.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.code} — {s.name}
                    </option>
                  ))}
                </select>
              </div>
              {priceResolution && (
                <div className="text-xs flex items-center gap-1.5 pt-0.5">
                  {priceResolution.configured ? (
                    <span className="inline-flex items-center gap-1 text-emerald-700 font-medium">
                      <DollarSign className="w-3.5 h-3.5" />
                      Configured Price: {formatLkr(priceResolution.price)}
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 text-amber-700 font-medium">
                      <AlertCircle className="w-3.5 h-3.5" />
                      {priceResolution.message} (Will add as Price Pending)
                    </span>
                  )}
                </div>
              )}
            </div>

            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1.5">Quantity</label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                value={quantity}
                onChange={(e) => setQuantity(e.target.value)}
                className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white"
              />
            </div>

            {isAdmin ? (
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">
                  Custom Price Override (LKR)
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  placeholder="Optional (Admin)"
                  value={customPrice}
                  onChange={(e) => setCustomPrice(e.target.value)}
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white"
                />
              </div>
            ) : (
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Technician</label>
                <input
                  type="text"
                  list="job-card-tech-names"
                  value={technicianName}
                  onChange={(e) => setTechnicianName(e.target.value)}
                  placeholder="Technician name"
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white"
                />
              </div>
            )}
          </div>

          <div className="grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
            {isAdmin && (
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">Technician</label>
                <input
                  type="text"
                  list="job-card-tech-names"
                  value={technicianName}
                  onChange={(e) => setTechnicianName(e.target.value)}
                  placeholder="Technician name"
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white"
                />
              </div>
            )}
            <div className={isAdmin ? 'md:col-span-2' : 'md:col-span-3'}>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Line Notes</label>
              <input
                type="text"
                maxLength={500}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                placeholder="Optional service remarks..."
                className="w-full px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white"
              />
            </div>
            <div className="flex justify-end">
              <button
                type="submit"
                disabled={!selectedServiceId || adding}
                className="w-full inline-flex items-center justify-center gap-1.5 px-4 py-2 rounded-lg text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 disabled:opacity-50"
              >
                <Plus className="w-4 h-4" />
                {adding ? 'Adding...' : 'Add Service'}
              </button>
            </div>
          </div>

          <datalist id="job-card-tech-names">
            {technicians.map((t) => (
              <option key={t.id} value={t.name} />
            ))}
          </datalist>
        </form>
      )}

      {services.length === 0 ? (
        <div className="text-center py-8 text-xs text-gray-500 border border-dashed border-gray-200 rounded-xl">
          No services added to this job card yet.
        </div>
      ) : (
        <div className="overflow-x-auto border border-gray-200 rounded-xl">
          <table className="min-w-full divide-y divide-gray-200 text-xs">
            <thead className="bg-gray-50 text-gray-600 font-semibold uppercase">
              <tr>
                <th className="px-4 py-3 text-left">Service</th>
                <th className="px-4 py-3 text-right">Unit Price</th>
                <th className="px-4 py-3 text-center">Qty</th>
                <th className="px-4 py-3 text-right">Line Total</th>
                <th className="px-4 py-3 text-left">Technician / Notes</th>
                {!isFinishedOrCancelled && <th className="px-4 py-3 text-right">Actions</th>}
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100 bg-white">
              {services.map((item) => {
                const isEditing = editingItemId === item.id;
                const isBusy = busyItemId === item.id;
                return (
                  <tr key={item.id}>
                    <td className="px-4 py-3">
                      <div className="font-semibold text-gray-900">{item.serviceName}</div>
                      <div className="text-[11px] font-mono text-gray-500">{item.serviceCode || '—'}</div>
                    </td>
                    <td className="px-4 py-3 text-right whitespace-nowrap">
                      {isEditing && (isAdmin || item.pricePending) ? (
                        <input
                          type="number"
                          step="0.01"
                          min="0"
                          aria-label={`Edit price for ${item.serviceName}`}
                          value={editForm.customPrice}
                          onChange={(e) =>
                            setEditForm((prev) => ({ ...prev, customPrice: e.target.value }))
                          }
                          className="w-28 px-2 py-1 text-right border border-gray-300 rounded-lg text-xs"
                        />
                      ) : item.pricePending ? (
                        <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-100 text-amber-800">
                          Price Pending
                        </span>
                      ) : (
                        <div>
                          <span className="font-medium text-gray-900">{formatLkr(item.unitPrice)}</span>
                          {item.priceCustom && (
                            <span className="ml-1.5 inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-semibold bg-purple-100 text-purple-800">
                              Custom
                            </span>
                          )}
                        </div>
                      )}
                    </td>
                    <td className="px-4 py-3 text-center whitespace-nowrap">
                      {isFinishedOrCancelled ? (
                        <span className="font-semibold text-gray-900">{item.quantity}</span>
                      ) : (
                        <div className="inline-flex items-center gap-1.5">
                          <button
                            type="button"
                            disabled={isBusy}
                            onClick={() => handleQuantityStep(item, 'decrease')}
                            aria-label={`Decrease quantity for ${item.serviceName}`}
                            className="p-1 rounded border border-gray-200 hover:bg-gray-100 disabled:opacity-50"
                          >
                            <Minus className="w-3 h-3" />
                          </button>
                          <span className="min-w-[2.5rem] text-center font-semibold text-gray-900">
                            {item.quantity}
                          </span>
                          <button
                            type="button"
                            disabled={isBusy}
                            onClick={() => handleQuantityStep(item, 'increase')}
                            aria-label={`Increase quantity for ${item.serviceName}`}
                            className="p-1 rounded border border-gray-200 hover:bg-gray-100 disabled:opacity-50"
                          >
                            <Plus className="w-3 h-3" />
                          </button>
                        </div>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right font-bold text-gray-900 whitespace-nowrap">
                      {formatLkr(item.lineTotal)}
                    </td>
                    <td className="px-4 py-3">
                      {isEditing ? (
                        <div className="space-y-1.5">
                          <input
                            type="text"
                            placeholder="Technician"
                            value={editForm.technicianName}
                            onChange={(e) =>
                              setEditForm((prev) => ({ ...prev, technicianName: e.target.value }))
                            }
                            className="w-full px-2 py-1 border border-gray-300 rounded text-xs"
                          />
                          <input
                            type="text"
                            placeholder="Notes"
                            value={editForm.notes}
                            onChange={(e) =>
                              setEditForm((prev) => ({ ...prev, notes: e.target.value }))
                            }
                            className="w-full px-2 py-1 border border-gray-300 rounded text-xs"
                          />
                        </div>
                      ) : (
                        <div>
                          <div className="text-gray-800">{item.technicianName || '—'}</div>
                          {item.notes && <div className="text-[11px] text-gray-500">{item.notes}</div>}
                        </div>
                      )}
                    </td>
                    {!isFinishedOrCancelled && (
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        {isEditing ? (
                          <div className="inline-flex items-center gap-1">
                            <button
                              type="button"
                              disabled={isBusy}
                              onClick={() => handleSaveEdit(item)}
                              aria-label={`Save edits for ${item.serviceName}`}
                              className="p-1.5 rounded bg-emerald-600 text-white hover:bg-emerald-700"
                            >
                              <Check className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => setEditingItemId(null)}
                              aria-label="Cancel service edit"
                              className="p-1.5 rounded bg-gray-100 text-gray-700 hover:bg-gray-200"
                            >
                              <X className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        ) : (
                          <div className="inline-flex items-center gap-1">
                            <button
                              type="button"
                              disabled={isBusy}
                              onClick={() => startEdit(item)}
                              aria-label={`Edit ${item.serviceName}`}
                              className="p-1.5 rounded text-gray-600 hover:bg-gray-100"
                            >
                              <Edit3 className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              disabled={isBusy}
                              onClick={() => handleRemove(item)}
                              aria-label={`Remove ${item.serviceName}`}
                              className="p-1.5 rounded text-rose-600 hover:bg-rose-50"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        )}
                      </td>
                    )}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
