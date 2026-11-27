import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import {
  ShieldCheck,
  Building2,
  Users,
  AlertTriangle,
  Briefcase,
  CheckCircle,
  Clock,
  DollarSign,
  FileText,
  UserCheck,
  Sparkles,
  ArrowRight
} from 'lucide-react';

export default function Dashboard() {
  const { user, activeBranch, isAdmin } = useAuth();

  const hasNoBranch = !activeBranch && !isAdmin;

  return (
    <div className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
      {/* Missing Branch Warning for Staff */}
      {hasNoBranch && (
        <div className="mb-6 p-4 rounded-xl bg-amber-50 border border-amber-200 flex items-start gap-3">
          <AlertTriangle className="w-5 h-5 text-amber-600 flex-shrink-0 mt-0.5" />
          <div>
            <h4 className="text-sm font-bold text-amber-800">No Branch Assigned</h4>
            <p className="text-xs text-amber-700 mt-0.5">
              Your staff account does not currently have an assigned workshop branch. Operational modules are restricted until an administrator assigns your account to an active branch.
            </p>
          </div>
        </div>
      )}

      {/* User Welcome Banner */}
      <div className="bg-white rounded-2xl shadow-sm border border-gray-200 p-6 sm:p-8 mb-8">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <div className="flex items-center gap-2 mb-2">
              <span className="text-xs font-semibold px-2.5 py-0.5 rounded-full bg-blue-100 text-blue-800 uppercase tracking-wide">
                Role: {user?.role}
              </span>
              <span className="text-xs font-semibold px-2.5 py-0.5 rounded-full bg-emerald-100 text-emerald-800 flex items-center gap-1">
                <CheckCircle className="w-3 h-3" /> Account Active
              </span>
            </div>
            <h1 className="text-2xl sm:text-3xl font-extrabold text-[#0B1849] tracking-tight">
              Welcome back, {user?.name}!
            </h1>
            <p className="text-sm text-gray-500 mt-1">
              Signed in as <span className="font-mono text-gray-700">{user?.email}</span>
            </p>
          </div>

          {/* Active Branch Overview Card */}
          <div className="p-4 rounded-xl bg-[#F6F7F9] border border-gray-200 sm:min-w-[280px]">
            <div className="flex items-center justify-between text-xs font-semibold text-gray-500 mb-1">
              <span className="flex items-center gap-1.5">
                <Building2 className="w-4 h-4 text-[#2563EB]" />
                Active Branch Context
              </span>
              {activeBranch?.isMainBranch && (
                <span className="text-[10px] bg-blue-600 text-white px-1.5 py-0.2 rounded font-medium">
                  Main
                </span>
              )}
            </div>
            <div className="text-base font-bold text-[#0B1849]">
              {activeBranch?.branchName || 'No Branch Selected'}
            </div>
            <div className="text-xs text-gray-500 font-mono mt-0.5">
              Code: {activeBranch?.branchCode || 'N/A'}
            </div>
            {activeBranch?.address && (
              <div className="text-xs text-gray-400 mt-1 truncate">
                {activeBranch.address}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Workshop Metrics Overview (Zero States matching Laravel reference) */}
      <div className="grid grid-cols-2 lg:grid-cols-5 gap-4 mb-8">
        {[
          { label: "Today's Jobs", count: 0, icon: Briefcase, color: "text-blue-600 bg-blue-50" },
          { label: "Pending Jobs", count: 0, icon: Clock, color: "text-amber-600 bg-amber-50" },
          { label: "Completed Jobs", count: 0, icon: CheckCircle, color: "text-emerald-600 bg-emerald-50" },
          { label: "Today's Sales", count: "Rs 0.00", icon: DollarSign, color: "text-indigo-600 bg-indigo-50" },
          { label: "Pending Payments", count: "Rs 0.00", icon: FileText, color: "text-rose-600 bg-rose-50" },
        ].map((metric, idx) => (
          <div key={idx} className="bg-white p-5 rounded-xl border border-gray-200 shadow-sm">
            <div className={`w-8 h-8 rounded-lg flex items-center justify-center mb-3 ${metric.color}`}>
              <metric.icon className="w-4 h-4" />
            </div>
            <div className="text-xl font-bold text-[#0B1849]">{metric.count}</div>
            <div className="text-xs text-gray-500 font-medium mt-0.5">{metric.label}</div>
          </div>
        ))}
      </div>

      {/* Master Data & Operations Shortcuts */}
      <div className="bg-white rounded-2xl shadow-sm border border-gray-200 p-6 mb-8">
        <h3 className="text-sm font-bold uppercase tracking-wider text-gray-500 mb-4">
          Master Data & Workshop Shortcuts
        </h3>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
          <Link
            to="/master-data/services"
            className="p-4 rounded-xl border border-blue-200 bg-blue-50/50 hover:bg-blue-50 text-center transition-colors group"
          >
            <div className="text-sm font-bold text-[#0B1849] group-hover:text-[#2563EB]">
              Service Catalog
            </div>
            <span className="inline-block mt-1 text-[10px] font-bold px-2 py-0.5 rounded bg-emerald-100 text-emerald-700">
              Active (Phase 3.1)
            </span>
          </Link>
          <Link
            to="/customers"
            className="p-4 rounded-xl border border-blue-200 bg-blue-50/50 hover:bg-blue-50 text-center transition-colors group"
          >
            <div className="text-sm font-bold text-[#0B1849] group-hover:text-[#2563EB]">
              Customers
            </div>
            <span className="inline-block mt-1 text-[10px] font-bold px-2 py-0.5 rounded bg-emerald-100 text-emerald-700">
              Active (Phase 4.1)
            </span>
          </Link>
          <Link
            to="/vehicles"
            className="p-4 rounded-xl border border-blue-200 bg-blue-50/50 hover:bg-blue-50 text-center transition-colors group"
          >
            <div className="text-sm font-bold text-[#0B1849] group-hover:text-[#2563EB]">
              Vehicles
            </div>
            <span className="inline-block mt-1 text-[10px] font-bold px-2 py-0.5 rounded bg-emerald-100 text-emerald-700">
              Active (Phase 4.2)
            </span>
          </Link>
          <Link
            to="/companies"
            className="p-4 rounded-xl border border-blue-200 bg-blue-50/50 hover:bg-blue-50 text-center transition-colors group"
          >
            <div className="text-sm font-bold text-[#0B1849] group-hover:text-[#2563EB]">
              Companies
            </div>
            <span className="inline-block mt-1 text-[10px] font-bold px-2 py-0.5 rounded bg-emerald-100 text-emerald-700">
              Active (Phase 4.4.1)
            </span>
          </Link>
          {[].map((action, idx) => (
            <div
              key={idx}
              className="p-4 rounded-xl border border-dashed border-gray-200 bg-[#F6F7F9] text-center"
            >
              <div className="text-sm font-semibold text-gray-800">{action.name}</div>
              <span className="inline-block mt-1 text-[10px] font-bold px-2 py-0.5 rounded bg-blue-50 text-blue-600">
                {action.phase}
              </span>
            </div>
          ))}
        </div>
      </div>

      {/* Admin Action Callout */}
      {isAdmin && (
        <div className="bg-gradient-to-r from-[#0B1849] to-blue-900 rounded-2xl p-6 text-white shadow-md flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <div className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-500/30 text-blue-200 mb-2">
              <ShieldCheck className="w-3.5 h-3.5" /> Administrator Console
            </div>
            <h3 className="text-lg font-bold">Manage Workshop Staff Accounts</h3>
            <p className="text-xs text-blue-200 mt-1 max-w-xl">
              Create technician profiles, assign workshop branches, manage active states, and monitor login audit trails.
            </p>
          </div>
          <Link
            to="/admin/users"
            className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-white text-[#0B1849] hover:bg-blue-50 text-xs font-bold transition-colors shadow-sm self-start sm:self-auto"
          >
            <Users className="w-4 h-4 text-[#2563EB]" />
            Staff Accounts
            <ArrowRight className="w-3.5 h-3.5" />
          </Link>
        </div>
      )}
    </div>
  );
}
