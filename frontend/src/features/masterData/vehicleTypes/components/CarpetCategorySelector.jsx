import React, { useState } from 'react';
import { z } from 'zod';
import { vehicleTypeApi } from '../services/vehicleTypeApi';
import { AlertCircle, Plus } from 'lucide-react';

const newCategorySchema = z
  .string()
  .trim()
  .min(1, 'Carpet category name is required.')
  .max(100, 'Carpet category name must not exceed 100 characters.');

/**
 * Multi-select Carpet Category configurator with inline category creation (Admin only).
 */
export default function CarpetCategorySelector({
  availableCategories = [],
  selectedIds = [],
  onChangeSelected,
  onCategoryCreated,
  disabled = false,
  loading = false,
}) {
  const [newName, setNewName] = useState('');
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState('');

  const selectedSet = new Set(selectedIds.map((id) => Number(id)));

  const handleToggle = (categoryId) => {
    const numericId = Number(categoryId);
    if (selectedSet.has(numericId)) {
      onChangeSelected(selectedIds.filter((id) => Number(id) !== numericId));
    } else {
      onChangeSelected([...selectedIds, numericId]);
    }
  };

  const handleCreateCategory = async () => {
    if (creating || disabled) return;
    setCreateError('');

    const parsed = newCategorySchema.safeParse(newName);
    if (!parsed.success) {
      setCreateError(parsed.error.issues[0]?.message || 'Invalid category name.');
      return;
    }

    setCreating(true);
    try {
      const res = await vehicleTypeApi.createCarpetCategory(parsed.data);
      const created = res?.data;
      if (created?.id) {
        onCategoryCreated?.(created);
        if (!selectedSet.has(Number(created.id))) {
          onChangeSelected([...selectedIds, Number(created.id)]);
        }
      }
      setNewName('');
    } catch (err) {
      setCreateError(err.response?.data?.message || 'Unable to create carpet category.');
    } finally {
      setCreating(false);
    }
  };

  return (
    <div className="p-3.5 rounded-xl border border-blue-200 bg-blue-50/40 space-y-3">
      <div className="flex items-center justify-between">
        <span className="text-xs font-bold text-[#0B1849]">
          Applicable Carpet Categories ({selectedSet.size} selected)
        </span>
      </div>

      {loading ? (
        <p className="text-xs text-gray-500">Loading carpet categories...</p>
      ) : availableCategories.length === 0 ? (
        <p className="text-xs text-gray-500">No active carpet categories available yet.</p>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
          {availableCategories.map((cat) => {
            const checked = selectedSet.has(Number(cat.id));
            return (
              <label
                key={cat.id}
                className={`flex items-center gap-2 px-2.5 py-1.5 rounded-lg border text-xs cursor-pointer select-none ${
                  checked
                    ? 'bg-white border-[#2563EB] text-[#0B1849] font-semibold'
                    : 'bg-white/70 border-gray-200 text-gray-700'
                }`}
              >
                <input
                  type="checkbox"
                  disabled={disabled}
                  checked={checked}
                  onChange={() => handleToggle(cat.id)}
                  className="rounded border-gray-300 text-[#0B1849] focus:ring-[#2563EB]"
                />
                <span>{cat.name}</span>
                {cat.status === 'inactive' && (
                  <span className="ml-auto px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 text-[10px] font-semibold">
                    Inactive (retained)
                  </span>
                )}
              </label>
            );
          })}
        </div>
      )}

      <div className="pt-2 border-t border-blue-100 space-y-1.5">
        <label htmlFor="new-carpet-category-input" className="block text-[11px] font-bold text-gray-700">
          Add New Carpet Category
        </label>
        <div className="flex gap-2">
          <input
            id="new-carpet-category-input"
            type="text"
            maxLength={100}
            disabled={disabled || creating}
            value={newName}
            onChange={(e) => {
              setNewName(e.target.value);
              if (createError) setCreateError('');
            }}
            placeholder="e.g., Third Row Carpet"
            className="flex-1 px-2.5 py-1.5 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
          <button
            type="button"
            disabled={disabled || creating}
            onClick={handleCreateCategory}
            className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold text-white bg-[#2563EB] hover:bg-blue-700 disabled:opacity-50 rounded-lg"
          >
            <Plus className="w-3.5 h-3.5" />
            {creating ? 'Adding...' : 'Add Category'}
          </button>
        </div>
        {createError && (
          <p role="alert" className="text-xs text-rose-600 font-medium flex items-center gap-1">
            <AlertCircle className="w-3.5 h-3.5 flex-shrink-0" />
            <span>{createError}</span>
          </p>
        )}
      </div>
    </div>
  );
}
