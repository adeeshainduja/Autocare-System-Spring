import React from 'react';
import { BrowserRouter as Router, Routes, Route } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { useHealthCheck } from './hooks/useHealthCheck';
import Navbar from './components/layout/Navbar';
import Footer from './components/layout/Footer';
import LandingPage from './pages/LandingPage';
import Dashboard from './pages/Dashboard';
import Unauthorized from './pages/Unauthorized';
import NotFound from './pages/NotFound';
import Login from './features/auth/pages/Login';
import UserManagement from './features/users/pages/UserManagement';
import ServicesPage from './features/masterData/services/pages/ServicesPage';
import VehicleTypesPage from './features/masterData/vehicleTypes/pages/VehicleTypesPage';
import CustomerList from './features/customers/pages/CustomerList';
import CustomerCreate from './features/customers/pages/CustomerCreate';
import CustomerDetails from './features/customers/pages/CustomerDetails';
import VehicleList from './features/vehicles/pages/VehicleList';
import VehicleCreate from './features/vehicles/pages/VehicleCreate';
import VehicleDetails from './features/vehicles/pages/VehicleDetails';
import CompanyList from './features/companies/pages/CompanyList';
import CompanyCreate from './features/companies/pages/CompanyCreate';
import CompanyDetails from './features/companies/pages/CompanyDetails';
import SupplierList from './features/inventory/suppliers/pages/SupplierList';
import SupplierCreate from './features/inventory/suppliers/pages/SupplierCreate';
import SupplierDetails from './features/inventory/suppliers/pages/SupplierDetails';
import ProductsPage from './features/inventory/products/pages/ProductsPage';
import GrnList from './features/inventory/grns/pages/GrnList';
import GrnCreate from './features/inventory/grns/pages/GrnCreate';
import GrnDetails from './features/inventory/grns/pages/GrnDetails';
import SupplierPaymentsPage from './features/inventory/payments/pages/SupplierPaymentsPage';
import StockReportPage from './features/inventory/reports/pages/StockReportPage';
import JobCardList from './features/workshop/jobCards/pages/JobCardList';
import JobCardCreate from './features/workshop/jobCards/pages/JobCardCreate';
import JobCardDetails from './features/workshop/jobCards/pages/JobCardDetails';
import ProtectedRoute from './routes/ProtectedRoute';

function AppContent() {
  const healthState = useHealthCheck();

  return (
    <div className="min-h-screen flex flex-col bg-[#F6F7F9]">
      <Navbar healthState={healthState} />
      <main className="flex-1 flex flex-col">
        <Routes>
          {/* Public Routes */}
          <Route path="/" element={<LandingPage healthState={healthState} />} />
          <Route path="/login" element={<Login />} />
          <Route path="/unauthorized" element={<Unauthorized />} />

          {/* Protected Routes (Authenticated) */}
          <Route
            path="/dashboard"
            element={
              <ProtectedRoute>
                <Dashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/master-data/services"
            element={
              <ProtectedRoute>
                <ServicesPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/master-data/vehicle-types"
            element={
              <ProtectedRoute>
                <VehicleTypesPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customers"
            element={
              <ProtectedRoute>
                <CustomerList />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customers/new"
            element={
              <ProtectedRoute>
                <CustomerCreate />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customers/:id"
            element={
              <ProtectedRoute>
                <CustomerDetails />
              </ProtectedRoute>
            }
          />
          <Route
            path="/vehicles"
            element={
              <ProtectedRoute>
                <VehicleList />
              </ProtectedRoute>
            }
          />
          <Route
            path="/vehicles/new"
            element={
              <ProtectedRoute>
                <VehicleCreate />
              </ProtectedRoute>
            }
          />
          <Route
            path="/vehicles/:id"
            element={
              <ProtectedRoute>
                <VehicleDetails />
              </ProtectedRoute>
            }
          />
          <Route
            path="/companies"
            element={
              <ProtectedRoute>
                <CompanyList />
              </ProtectedRoute>
            }
          />
          <Route
            path="/companies/new"
            element={
              <ProtectedRoute>
                <CompanyCreate />
              </ProtectedRoute>
            }
          />
          <Route
            path="/companies/:id"
            element={
              <ProtectedRoute>
                <CompanyDetails />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/suppliers"
            element={
              <ProtectedRoute>
                <SupplierList />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/suppliers/new"
            element={
              <ProtectedRoute allowedRoles={['admin']}>
                <SupplierCreate />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/suppliers/:id"
            element={
              <ProtectedRoute>
                <SupplierDetails />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/products"
            element={
              <ProtectedRoute>
                <ProductsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/grns"
            element={
              <ProtectedRoute>
                <GrnList />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/grns/new"
            element={
              <ProtectedRoute>
                <GrnCreate />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/grns/:id"
            element={
              <ProtectedRoute>
                <GrnDetails />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/supplier-payments"
            element={
              <ProtectedRoute>
                <SupplierPaymentsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/inventory/stock-report"
            element={
              <ProtectedRoute>
                <StockReportPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/workshop/job-cards"
            element={
              <ProtectedRoute>
                <JobCardList />
              </ProtectedRoute>
            }
          />
          <Route
            path="/workshop/job-cards/new"
            element={
              <ProtectedRoute>
                <JobCardCreate />
              </ProtectedRoute>
            }
          />
          <Route
            path="/workshop/job-cards/:id"
            element={
              <ProtectedRoute>
                <JobCardDetails />
              </ProtectedRoute>
            }
          />

          {/* Admin Protected Routes */}
          <Route
            path="/admin/users"
            element={
              <ProtectedRoute allowedRoles={['admin']}>
                <UserManagement />
              </ProtectedRoute>
            }
          />

          {/* Catch-all 404 */}
          <Route path="*" element={<NotFound />} />
        </Routes>
      </main>
      <Footer />
    </div>
  );
}

export default function App() {
  return (
    <Router>
      <AuthProvider>
        <AppContent />
      </AuthProvider>
    </Router>
  );
}
