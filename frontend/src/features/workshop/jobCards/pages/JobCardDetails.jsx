import React, { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Play,
  CheckCircle2,
  Truck,
  XCircle,
  Printer,
  Save,
  Info,
  AlertCircle,
} from 'lucide-react';
import { useAuth } from '../../../../context/AuthContext';
import { jobCardApi } from '../services/jobCardApi';
import CancelJobCardModal from '../components/CancelJobCardModal';
import JobCardPrintView from '../components/JobCardPrintView';
import JobCardServicesSection from '../components/JobCardServicesSection';

export default function JobCardDetails() {
  const { id } = useParams();
  const location = useLocation();
  const { isAdmin } = useAuth();

  const [jobCard, setJobCard] = useState(null);
  const [technicians, setTechnicians] = useState([]);
  const [carpetCategories, setCarpetCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [flashSuccess, setFlashSuccess] = useState(location.state?.flashSuccess || '');

  // Editable details
  const [assignedToUserId, setAssignedToUserId] = useState('');
  const [currentMileage, setCurrentMileage] = useState('0');
  const [nextServiceMileage, setNextServiceMileage] = useState('');
  const [customerNotes, setCustomerNotes] = useState('');
  const [serviceNotes, setServiceNotes] = useState('');
  const [carpetQuantities, setCarpetQuantities] = useState({});

  const [isSavingDetails, setIsSavingDetails] = useState(false);
  const [isSavingCarpets, setIsSavingCarpets] = useState(false);
  const [isTransitioning, setIsTransitioning] = useState(false);
  const [showCancelModal, setShowCancelModal] = useState(false);
  const [showPrint, setShowPrint] = useState(false);

  const syncFormState = (jc) => {
    setAssignedToUserId(jc.assignedToId ? String(jc.assignedToId) : '');
    setCurrentMileage(String(jc.currentMileage ?? 0));
    setNextServiceMileage(jc.nextServiceMileage ? String(jc.nextServiceMileage) : '');
    setCustomerNotes(jc.customerNotes || '');
    setServiceNotes(jc.serviceNotes || '');
    const qtyMap = {};
    (jc.carpets || []).forEach((c) => {
      if (c.carpetCategoryId) qtyMap[c.carpetCategoryId] = c.quantity;
    });
    setCarpetQuantities(qtyMap);
  };

  const loadJobCard = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [jc, techs] = await Promise.all([
        jobCardApi.getJobCardById(id),
        jobCardApi.listBranchTechnicians().catch(() => []),
      ]);
      setJobCard(jc);
      setTechnicians(techs || []);
      syncFormState(jc);

      if (jc.carpetsEnabled && jc.vehicleTypeId) {
        const vtCarpets = await jobCardApi.getVehicleTypeCarpets(jc.vehicleTypeId).catch(() => null);
        setCarpetCategories(vtCarpets?.carpetCategories || []);
      } else {
        setCarpetCategories([]);
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load Job Card details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadJobCard();
  }, [loadJobCard]);

  const handleStatusAction = async (action) => {
    if (isTransitioning || !jobCard) return;
    setIsTransitioning(true);
    setError('');
    try {
      const res = await jobCardApi.updateStatus(jobCard.id, action, jobCard.version);
      setJobCard(res.data);
      syncFormState(res.data);
      setFlashSuccess(res.message);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update job card status.');
    } finally {
      setIsTransitioning(false);
    }
  };

  const handleSaveDetails = async (e) => {
    e.preventDefault();
    if (isSavingDetails || !jobCard) return;
    setIsSavingDetails(true);
    setError('');
    try {
      const res = await jobCardApi.updateJobCard(jobCard.id, {
        expectedVersion: jobCard.version,
        assignedToUserId: assignedToUserId ? Number(assignedToUserId) : null,
        currentMileage: Number(currentMileage),
        nextServiceMileage: nextServiceMileage === '' ? null : Number(nextServiceMileage),
        driverName: jobCard.driverName,
        driverMobile: jobCard.driverMobile,
        customerNotes: customerNotes.trim() || null,
        serviceNotes: serviceNotes.trim() || null,
      });
      setJobCard(res.data);
      syncFormState(res.data);
      setFlashSuccess(res.message || 'Job Card details saved.');
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update job card.');
    } finally {
      setIsSavingDetails(false);
    }
  };

  const handleSaveCarpets = async () => {
    if (isSavingCarpets || !jobCard) return;
    setIsSavingCarpets(true);
    setError('');
    try {
      const carpetsPayload = Object.entries(carpetQuantities)
        .filter(([, qty]) => Number(qty) > 0)
        .map(([catId, qty]) => ({
          carpetCategoryId: Number(catId),
          quantity: Number(qty),
        }));
      const res = await jobCardApi.updateCarpets(jobCard.id, {
        expectedVersion: jobCard.version,
        carpets: carpetsPayload,
      });
      setJobCard(res.data);
      syncFormState(res.data);
      setFlashSuccess(res.message || 'Carpet snapshots updated.');
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update carpet snapshots.');
    } finally {
      setIsSavingCarpets(false);
    }
  };

  if (loading) {
    return <div className="max-w-6xl mx-auto px-4 py-12 text-center text-gray-500">Loading Job Card...</div>;
  }

  if (error && !jobCard) {
    return (
      <div className="max-w-4xl mx-auto px-4 py-10 space-y-4">
        <Link to="/workshop/job-cards" className="inline-flex items-center gap-1.5 text-sm font-semibold text-blue-600">
          <ArrowLeft className="w-4 h-4" /> Back to Job Cards
        </Link>
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm">{error}</div>
      </div>
    );
  }

  if (!jobCard) return null;

  const isLockedForEdits = jobCard.status === 'cancelled';
  const isFinishedOrCancelled = ['completed', 'delivered', 'cancelled'].includes(jobCard.status);

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <Link
            to="/workshop/job-cards"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-600 hover:underline mb-2"
          >
            <ArrowLeft className="w-4 h-4" />
            Back to Job Cards
          </Link>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold text-gray-900">{jobCard.jobNumber}</h1>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold uppercase bg-blue-100 text-blue-800">
              {jobCard.status?.replace('_', ' ')}
            </span>
          </div>
          <p className="text-sm text-gray-600 mt-1">
            Branch: <span className="font-semibold text-gray-900">{jobCard.branchName}</span> ({jobCard.branchCode}) &bull;{' '}
            {jobCard.vehicleNumber} ({jobCard.vehicleTypeName}) &bull; Owner: {jobCard.customerName}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setShowPrint(true)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white border border-gray-300 text-gray-700 hover:bg-gray-50"
          >
            <Printer className="w-4 h-4" />
            Print View
          </button>

          {jobCard.status === 'pending' && (
            <button
              type="button"
              disabled={isTransitioning}
              onClick={() => handleStatusAction('start_work')}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 disabled:opacity-50"
            >
              <Play className="w-4 h-4" />
              Start Work
            </button>
          )}

          {(jobCard.status === 'pending' || jobCard.status === 'in_progress') && (
            <button
              type="button"
              disabled={isTransitioning}
              onClick={() => handleStatusAction('complete_job')}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-emerald-600 text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <CheckCircle2 className="w-4 h-4" />
              Complete Job
            </button>
          )}

          {jobCard.status === 'completed' && (
            <button
              type="button"
              disabled={isTransitioning}
              onClick={() => handleStatusAction('mark_delivered')}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-purple-600 text-white hover:bg-purple-700 disabled:opacity-50"
            >
              <Truck className="w-4 h-4" />
              Mark Delivered
            </button>
          )}

          {isAdmin && jobCard.status !== 'cancelled' && jobCard.status !== 'delivered' && (
            <button
              type="button"
              onClick={() => setShowCancelModal(true)}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-rose-50 border border-rose-200 text-rose-700 hover:bg-rose-100"
            >
              <XCircle className="w-4 h-4" />
              Cancel Job
            </button>
          )}
        </div>
      </div>

      {flashSuccess && (
        <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{flashSuccess}</span>
        </div>
      )}

      {error && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {jobCard.status === 'cancelled' && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm">
          <strong>Cancelled:</strong> {jobCard.cancellationReason} ({jobCard.cancelledByName || 'Admin'})
        </div>
      )}

      <div className="p-4 rounded-xl bg-blue-50 border border-blue-200 text-blue-800 text-xs flex items-start gap-2.5">
        <Info className="w-4 h-4 shrink-0 mt-0.5" />
        <span>
          <strong>Phase 6.2 Active:</strong> Workshop Service/Labor lines are live below. Spare Parts / FIFO stock
          deduction (Phase 6.3) and Customer Billing / Invoices (Phase 7) will attach in upcoming phases.
        </span>
      </div>

      {/* Intake / Technician / Mileage Form */}
      <form onSubmit={handleSaveDetails} className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-gray-900">Intake, Mileage &amp; Assignment</h2>
          {!isLockedForEdits && (
            <button
              type="submit"
              disabled={isSavingDetails}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 disabled:opacity-50"
            >
              <Save className="w-3.5 h-3.5" />
              {isSavingDetails ? 'Saving...' : 'Save Changes'}
            </button>
          )}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Assigned Technician</label>
            <select
              value={assignedToUserId}
              disabled={isLockedForEdits}
              onChange={(e) => setAssignedToUserId(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            >
              <option value="">Unassigned</option>
              {technicians.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name} ({t.role})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Current Mileage (km)</label>
            <input
              type="number"
              min="0"
              disabled={isLockedForEdits}
              value={currentMileage}
              onChange={(e) => setCurrentMileage(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Next Service Mileage (km)</label>
            <input
              type="number"
              min="0"
              disabled={isLockedForEdits}
              value={nextServiceMileage}
              onChange={(e) => setNextServiceMileage(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Customer Notes</label>
            <textarea
              rows={2}
              disabled={isLockedForEdits}
              value={customerNotes}
              onChange={(e) => setCustomerNotes(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            />
          </div>
          <div className="md:col-span-2">
            <label className="block text-xs font-semibold text-gray-700 mb-1">Service Notes</label>
            <textarea
              rows={2}
              disabled={isLockedForEdits}
              value={serviceNotes}
              onChange={(e) => setServiceNotes(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            />
          </div>
        </div>
      </form>

      {/* Carpet Snapshots */}
      {jobCard.carpetsEnabled && (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-base font-semibold text-gray-900">Carpet Intake Snapshots</h2>
              <p className="text-xs text-gray-500">
                Historical carpet counts recorded for this visit.
              </p>
            </div>
            {!isFinishedOrCancelled && (
              <button
                type="button"
                disabled={isSavingCarpets}
                onClick={handleSaveCarpets}
                className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-semibold bg-gray-100 text-gray-800 hover:bg-gray-200"
              >
                <Save className="w-3.5 h-3.5" />
                {isSavingCarpets ? 'Updating...' : 'Update Carpets'}
              </button>
            )}
          </div>

          {!isFinishedOrCancelled && carpetCategories.length > 0 ? (
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              {carpetCategories.map((cat) => (
                <div key={cat.id} className="border border-gray-200 rounded-xl p-3 flex items-center justify-between">
                  <span className="text-sm font-medium text-gray-800">{cat.name}</span>
                  <input
                    type="number"
                    min="0"
                    value={carpetQuantities[cat.id] ?? 0}
                    onChange={(e) =>
                      setCarpetQuantities((prev) => ({
                        ...prev,
                        [cat.id]: Math.max(0, Number(e.target.value || 0)),
                      }))
                    }
                    className="w-20 px-2 py-1 text-sm text-right border border-gray-300 rounded-lg"
                  />
                </div>
              ))}
            </div>
          ) : jobCard.carpets && jobCard.carpets.length > 0 ? (
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              {jobCard.carpets.map((c) => (
                <div key={c.id} className="bg-gray-50 rounded-xl px-4 py-3 flex justify-between text-sm">
                  <span className="font-medium text-gray-800">{c.categoryName}</span>
                  <span className="font-bold text-gray-900">x{c.quantity}</span>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-xs text-gray-500">No carpets recorded for this job card.</p>
          )}
        </div>
      )}

      <JobCardServicesSection
        jobCard={jobCard}
        isAdmin={isAdmin}
        technicians={technicians}
        onUpdated={(res) => {
          setError('');
          setJobCard(res.data);
          syncFormState(res.data);
          setFlashSuccess(res.message);
        }}
        onError={(msg) => setError(msg)}
      />

      <CancelJobCardModal
        isOpen={showCancelModal}
        jobCard={jobCard}
        onClose={() => setShowCancelModal(false)}
        onSuccess={(res) => {
          setShowCancelModal(false);
          setJobCard(res.data);
          syncFormState(res.data);
          setFlashSuccess(res.message);
        }}
      />

      {showPrint && <JobCardPrintView jobCard={jobCard} onClose={() => setShowPrint(false)} />}
    </div>
  );
}
