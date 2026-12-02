import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import BranchSelector from '../../features/branches/components/BranchSelector';
import ApiStatusBadge from '../common/ApiStatusBadge';
import { Wrench, Users, LayoutDashboard, LogOut, Shield, UserCheck, Car, Building2, Truck, Package, ClipboardList, CreditCard, BarChart3 } from 'lucide-react';

export default function Navbar({ healthState }) {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <header className="bg-[#0B1849] text-white shadow-md sticky top-0 z-50">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16">
          {/* Logo & Navigation */}
          <div className="flex items-center space-x-6">
            <Link to={isAuthenticated ? '/dashboard' : '/'} className="flex items-center space-x-3">
              <div className="p-2 bg-[#2563EB] rounded-lg shadow-inner">
                <Wrench className="w-5 h-5 text-white" />
              </div>
              <div>
                <span className="text-lg font-bold tracking-tight text-white">AutoCare</span>
                <span className="ml-2 text-[11px] font-semibold px-2 py-0.5 rounded bg-blue-900 text-blue-200">
                  Enterprise Core
                </span>
              </div>
            </Link>

            {isAuthenticated && (
              <nav className="hidden md:flex items-center space-x-2">
                <Link
                  to="/dashboard"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <LayoutDashboard className="w-4 h-4 text-blue-400" />
                  Dashboard
                </Link>

                <Link
                  to="/master-data/services"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <Wrench className="w-4 h-4 text-blue-400" />
                  Services
                </Link>

                <Link
                  to="/master-data/vehicle-types"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <Car className="w-4 h-4 text-blue-400" />
                  Vehicle Types
                </Link>

                <Link
                  to="/customers"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <UserCheck className="w-4 h-4 text-blue-400" />
                  Customers
                </Link>

                <Link
                  to="/vehicles"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <Car className="w-4 h-4 text-blue-400" />
                  Vehicles
                </Link>

                <Link
                  to="/companies"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <Building2 className="w-4 h-4 text-blue-400" />
                  Companies
                </Link>

                <Link
                  to="/inventory/suppliers"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <Truck className="w-4 h-4 text-blue-400" />
                  Suppliers
                </Link>

                <Link
                  to="/inventory/products"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <Package className="w-4 h-4 text-blue-400" />
                  Products
                </Link>

                <Link
                  to="/inventory/grns"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <ClipboardList className="w-4 h-4 text-blue-400" />
                  GRNs
                </Link>

                <Link
                  to="/inventory/supplier-payments"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <CreditCard className="w-4 h-4 text-blue-400" />
                  Payments
                </Link>

                <Link
                  to="/inventory/stock-report"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <BarChart3 className="w-4 h-4 text-blue-400" />
                  Stock Report
                </Link>

                <Link
                  to="/workshop/job-cards"
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                >
                  <Wrench className="w-4 h-4 text-blue-400" />
                  Job Cards
                </Link>

                {isAdmin && (
                  <Link
                    to="/admin/users"
                    className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-gray-200 hover:text-white hover:bg-white/10 transition-colors"
                  >
                    <Users className="w-4 h-4 text-blue-400" />
                    Staff Accounts
                  </Link>
                )}
              </nav>
            )}
          </div>

          {/* Right Header Controls */}
          <div className="flex items-center space-x-4">
            {isAuthenticated ? (
              <>
                {/* Branch Switcher */}
                <BranchSelector />

                {/* User Profile Pill */}
                <div className="flex items-center gap-2 pl-2 border-l border-white/20">
                  <div className="text-right hidden sm:block">
                    <div className="text-xs font-semibold text-white leading-tight">{user.name}</div>
                    <div className="text-[10px] text-blue-200 font-mono capitalize">{user.role}</div>
                  </div>
                  <div className="w-8 h-8 rounded-full bg-blue-600 flex items-center justify-center text-xs font-bold text-white shadow-sm border border-white/20 uppercase">
                    {user.name?.charAt(0) || 'U'}
                  </div>
                </div>

                {/* Logout Button */}
                <button
                  onClick={handleLogout}
                  title="Sign Out"
                  className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-red-200 hover:text-white hover:bg-red-500/20 rounded-lg border border-red-400/30 transition-colors"
                >
                  <LogOut className="w-3.5 h-3.5" />
                  <span className="hidden sm:inline">Sign Out</span>
                </button>
              </>
            ) : (
              <>
                <ApiStatusBadge
                  data={healthState?.data}
                  loading={healthState?.loading}
                  error={healthState?.error}
                  onRetry={healthState?.refetch}
                />
                <Link
                  to="/login"
                  className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-semibold bg-[#2563EB] hover:bg-blue-600 text-white transition-colors shadow-sm"
                >
                  <Shield className="w-3.5 h-3.5" />
                  Sign In
                </Link>
              </>
            )}
          </div>
        </div>
      </div>
    </header>
  );
}
