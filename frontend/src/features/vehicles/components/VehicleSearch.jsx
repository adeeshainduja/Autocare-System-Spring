import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { vehicleApi } from '../services/vehicleApi';
import { Search, Car, CheckCircle, AlertCircle, ArrowRight } from 'lucide-react';

export default function VehicleSearch() {
  const [plateInput, setPlateInput] = useState('');
  const [searching, setSearching] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [lastSearched, setLastSearched] = useState('');

  const handleInputChange = (e) => {
    setPlateInput(e.target.value);
    if (error) setError('');
  };

  const handleLookup = async (e) => {
    e.preventDefault();
    const trimmed = plateInput.trim();

    if (!trimmed) {
      setError('Please enter a vehicle registration number.');
      setResult(null);
      return;
    }

    if (trimmed.length > 50) {
      setError('Vehicle registration number must not exceed 50 characters.');
      setResult(null);
      return;
    }

    if (!/[A-Za-z0-9]/.test(trimmed)) {
      setError('Vehicle registration number must contain at least one letter or digit.');
      setResult(null);
      return;
    }

    // Prevent unnecessary repeated requests for the exact same query
    if (trimmed === lastSearched && result !== null) {
      return;
    }

    setError('');
    setResult(null);
    setSearching(true);

    try {
      const data = await vehicleApi.searchByNumber(trimmed);
      setResult(data);
      setLastSearched(trimmed);
    } catch (err) {
      setLastSearched('');
      if (!err.response) {
        setError('Network error: unable to reach the server. Please check your connection.');
      } else if (err.response.status === 401) {
        setError('Your session has expired. Please sign in again.');
      } else if (err.response.status === 403) {
        setError('You do not have permission to search vehicles.');
      } else {
        setError(err.response?.data?.message || 'Unable to look up registration number.');
      }
    } finally {
      setSearching(false);
    }
  };

  return (
    <div className="bg-white rounded-xl border border-gray-200 shadow-sm p-4 mb-6">
      <form onSubmit={handleLookup} className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center">
        <div className="flex-1 relative">
          <Car className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            maxLength={50}
            aria-label="Lookup vehicle by registration number"
            value={plateInput}
            onChange={handleInputChange}
            placeholder="Quick lookup by registration number (e.g. CAB-1234 or cab 1234)..."
            className="w-full pl-9 pr-3 py-2 text-xs font-mono border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>
        <button
          type="submit"
          disabled={searching}
          className="inline-flex items-center justify-center gap-1.5 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg transition-colors disabled:opacity-50"
        >
          <Search className="w-3.5 h-3.5" />
          {searching ? 'Checking...' : 'Check Number'}
        </button>
      </form>

      {error && (
        <div role="alert" className="mt-3 text-xs text-rose-700 flex items-center gap-1.5">
          <AlertCircle className="w-3.5 h-3.5" />
          <span>{error}</span>
        </div>
      )}

      {result && (
        <div
          className={`mt-3 p-3 rounded-lg border text-xs flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 ${
            result.exists
              ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
              : 'bg-blue-50 border-blue-200 text-blue-900'
          }`}
        >
          <div className="flex items-center gap-2">
            <CheckCircle className="w-4 h-4 flex-shrink-0" />
            <div>
              <span className="font-bold">{result.message}</span>{' '}
              <span className="font-mono text-[11px] bg-white/70 px-1.5 py-0.5 rounded border border-current/20">
                Normalized: {result.normalized}
              </span>
              {result.exists && result.vehicle && (
                <div className="text-[11px] mt-0.5">
                  Owner: <span className="font-semibold">{result.vehicle.customerName}</span> •{' '}
                  {result.vehicle.vehicleTypeName} • {result.vehicle.makeModel || 'N/A'}
                </div>
              )}
            </div>
          </div>

          {result.exists && result.vehicle ? (
            <Link
              to={`/vehicles/${result.vehicle.id}`}
              className="inline-flex items-center gap-1 font-bold text-[#0B1849] hover:underline self-start sm:self-auto"
            >
              View Vehicle <ArrowRight className="w-3.5 h-3.5" />
            </Link>
          ) : (
            <Link
              to={`/vehicles/new?number=${encodeURIComponent(plateInput.trim())}`}
              className="inline-flex items-center gap-1 font-bold text-[#2563EB] hover:underline self-start sm:self-auto"
            >
              Register This Vehicle <ArrowRight className="w-3.5 h-3.5" />
            </Link>
          )}
        </div>
      )}
    </div>
  );
}
