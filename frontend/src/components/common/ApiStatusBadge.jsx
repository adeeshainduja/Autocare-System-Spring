import React from 'react';
import { Activity, CheckCircle2, AlertCircle, RefreshCw } from 'lucide-react';

export default function ApiStatusBadge({ data, loading, error, onRetry }) {
  if (loading) {
    return (
      <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full text-xs font-medium bg-blue-50 text-blue-700 border border-blue-200">
        <RefreshCw className="w-3.5 h-3.5 animate-spin text-blue-600" />
        <span>Checking backend status...</span>
      </div>
    );
  }

  if (error) {
    return (
      <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full text-xs font-medium bg-red-50 text-red-700 border border-red-200">
        <AlertCircle className="w-3.5 h-3.5 text-red-600" />
        <span>Backend Disconnected: {error}</span>
        {onRetry && (
          <button
            onClick={onRetry}
            className="ml-1 underline font-semibold hover:text-red-900 transition-colors"
          >
            Retry
          </button>
        )}
      </div>
    );
  }

  if (data?.status === 'UP') {
    return (
      <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full text-xs font-medium bg-emerald-50 text-emerald-700 border border-emerald-200">
        <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
        <span>Connected to {data.application || 'AutoCare'} API (Status: {data.status})</span>
      </div>
    );
  }

  return (
    <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full text-xs font-medium bg-gray-50 text-gray-700 border border-gray-200">
      <Activity className="w-3.5 h-3.5 text-gray-500" />
      <span>Status: Unknown</span>
    </div>
  );
}
