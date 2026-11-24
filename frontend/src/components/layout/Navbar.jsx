import React from 'react';
import { ShieldCheck, Wrench } from 'lucide-react';
import ApiStatusBadge from '../common/ApiStatusBadge';

export default function Navbar({ healthState }) {
  return (
    <header className="bg-[#0B1849] text-white shadow-md sticky top-0 z-50">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16">
          <div className="flex items-center space-x-3">
            <div className="p-2 bg-blue-600 rounded-lg shadow-inner">
              <Wrench className="w-5 h-5 text-white" />
            </div>
            <div>
              <span className="text-lg font-bold tracking-tight text-white">AutoCare</span>
              <span className="ml-2 text-xs font-semibold px-2 py-0.5 rounded bg-blue-900 text-blue-200">
                Phase 1 Core
              </span>
            </div>
          </div>

          <div className="flex items-center space-x-4">
            <ApiStatusBadge
              data={healthState?.data}
              loading={healthState?.loading}
              error={healthState?.error}
              onRetry={healthState?.refetch}
            />
          </div>
        </div>
      </div>
    </header>
  );
}
