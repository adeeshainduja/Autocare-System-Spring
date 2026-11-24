import React from 'react';
import { ShieldCheck, Database, Layers, Server, RefreshCw, CheckCircle, ArrowRight } from 'lucide-react';

export default function LandingPage({ healthState }) {
  const { data, loading, error, refetch } = healthState;

  return (
    <div className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 sm:py-12">
      {/* Hero Section */}
      <div className="bg-white rounded-xl shadow-sm border border-gray-200 p-8 sm:p-12 mb-8">
        <div className="max-w-3xl">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200 mb-4">
            <span className="w-2 h-2 rounded-full bg-blue-600 animate-pulse"></span>
            Full-Stack Monolith Foundation Ready
          </div>
          <h1 className="text-3xl sm:text-4xl font-extrabold text-[#0B1849] tracking-tight mb-4">
            AutoCare Enterprise Management System
          </h1>
          <p className="text-base sm:text-lg text-[#4A4A4A] leading-relaxed mb-6">
            Enterprise full-stack architecture migration to Spring Boot 3, Java 21, React, and MySQL.
            Phase 1 establishes a robust, secure, and production-tested foundation designed for scalable auto center operations.
          </p>

          {/* Connection Status Box */}
          <div className="p-4 sm:p-6 rounded-lg bg-[#F6F7F9] border border-gray-200 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div>
              <div className="text-xs font-semibold uppercase tracking-wider text-gray-500 mb-1">
                API Backend Health Link
              </div>
              <div className="text-sm font-medium text-gray-900 flex items-center gap-2">
                {loading && (
                  <span className="flex items-center gap-2 text-blue-600">
                    <RefreshCw className="w-4 h-4 animate-spin" /> Verifying connectivity...
                  </span>
                )}
                {error && (
                  <span className="text-red-600 font-medium">
                    Offline ({error})
                  </span>
                )}
                {data && (
                  <span className="text-emerald-700 font-semibold flex items-center gap-1.5">
                    <CheckCircle className="w-4 h-4 text-emerald-600" />
                    Operational &bull; {data.application} [{data.status}]
                  </span>
                )}
              </div>
            </div>

            <button
              onClick={refetch}
              disabled={loading}
              className="inline-flex items-center justify-center px-4 py-2 border border-gray-300 shadow-sm text-sm font-medium rounded-md text-gray-700 bg-white hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-blue-500 transition-colors disabled:opacity-50"
            >
              <RefreshCw className={`w-4 h-4 mr-2 ${loading ? 'animate-spin' : ''}`} />
              Re-check Status
            </button>
          </div>
        </div>
      </div>

      {/* Architecture Highlights Grid */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-8">
        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <div className="w-10 h-10 rounded-lg bg-blue-100 text-blue-700 flex items-center justify-center mb-4">
            <ShieldCheck className="w-6 h-6" />
          </div>
          <h3 className="text-lg font-bold text-[#0B1849] mb-2">Security-First Core</h3>
          <p className="text-sm text-[#4A4A4A] leading-relaxed">
            Configured with Spring Security 6 `SecurityFilterChain`, CSRF protection with SPA token handling,
            HttpOnly session cookies foundation, and JSON 401/403 responses.
          </p>
        </div>

        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <div className="w-10 h-10 rounded-lg bg-emerald-100 text-emerald-700 flex items-center justify-center mb-4">
            <Database className="w-6 h-6" />
          </div>
          <h3 className="text-lg font-bold text-[#0B1849] mb-2">Managed MySQL Persistence</h3>
          <p className="text-sm text-[#4A4A4A] leading-relaxed">
            Connected to isolated `autocare_dev` schema via HikariCP connection pooling, Spring Data JPA with `ddl-auto=validate`,
            and Flyway version-controlled migrations.
          </p>
        </div>

        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <div className="w-10 h-10 rounded-lg bg-indigo-100 text-indigo-700 flex items-center justify-center mb-4">
            <Layers className="w-6 h-6" />
          </div>
          <h3 className="text-lg font-bold text-[#0B1849] mb-2">Modular Monolithic Design</h3>
          <p className="text-sm text-[#4A4A4A] leading-relaxed">
            Feature-based package structure keeping controllers, services, repositories, and DTOs decoupled
            and ready for upcoming business modules.
          </p>
        </div>
      </div>

      {/* Upcoming Enterprise Phases Roadmap */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm p-6 sm:p-8">
        <h3 className="text-lg font-bold text-[#0B1849] mb-4">Enterprise Roadmap (Future Phases)</h3>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {[
            { phase: 'Phase 2', name: 'Authentication & Multi-Branch RBAC', desc: 'Secure session login, role guards, branch isolation' },
            { phase: 'Phase 3', name: 'Customer & Vehicle Registry', desc: 'Customer profiling, vehicle history, and service linkage' },
            { phase: 'Phase 4', name: 'Job Card Operations', desc: 'Work orders, mechanic assignment, status workflows' },
            { phase: 'Phase 5', name: 'Inventory & FIFO Stocking', desc: 'Parts catalog, batch tracking, GRN, FIFO costing' },
            { phase: 'Phase 6', name: 'Billing, Invoicing & Payments', desc: 'Tax calculation, split payments, receipts' },
            { phase: 'Phase 7', name: 'Payroll & Master Reporting', desc: 'Staff commissions, attendance, analytics dashboard' },
          ].map((item, idx) => (
            <div key={idx} className="p-4 rounded-lg border border-gray-100 bg-[#F6F7F9]">
              <div className="text-xs font-bold text-blue-600 mb-1">{item.phase}</div>
              <div className="text-sm font-semibold text-gray-900 mb-1">{item.name}</div>
              <p className="text-xs text-gray-500">{item.desc}</p>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
