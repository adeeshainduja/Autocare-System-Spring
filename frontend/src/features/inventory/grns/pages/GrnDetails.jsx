import React, { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  FileText,
  Printer,
  Trash2,
  Upload,
  Info,
  AlertCircle,
  CheckCircle2,
  CreditCard,
  RotateCcw,
} from 'lucide-react';
import { useAuth } from '../../../../context/AuthContext';
import ConfirmActionDialog from '../../../masterData/services/components/ConfirmActionDialog';
import GrnPrintView from '../components/GrnPrintView';
import RecordPaymentModal from '../../payments/components/RecordPaymentModal';
import ReversePaymentModal from '../../payments/components/ReversePaymentModal';
import PaymentReceiptModal from '../../payments/components/PaymentReceiptModal';
import { grnApi } from '../services/grnApi';

export default function GrnDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { isAdmin } = useAuth();

  const [grn, setGrn] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [flashSuccess, setFlashSuccess] = useState(location.state?.flashSuccess || '');
  const [flashWarning, setFlashWarning] = useState(location.state?.flashWarning || '');
  const [showPrint, setShowPrint] = useState(false);
  const [showConfirmDialog, setShowConfirmDialog] = useState(false);
  const [isConfirming, setIsConfirming] = useState(false);
  const [showDeleteDialog, setShowDeleteDialog] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);
  const [isUploading, setIsUploading] = useState(false);
  const [showPaymentModal, setShowPaymentModal] = useState(false);
  const [selectedReversePayment, setSelectedReversePayment] = useState(null);
  const [selectedReceiptPayment, setSelectedReceiptPayment] = useState(null);

  const loadGrn = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await grnApi.getGrnById(id);
      setGrn(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load GRN details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadGrn();
  }, [loadGrn]);

  const handleUploadAttachment = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setIsUploading(true);
    setError('');
    setFlashWarning('');
    try {
      const res = await grnApi.uploadAttachment(id, file);
      setGrn(res?.data);
      setFlashSuccess(res?.message || 'Invoice attachment uploaded successfully.');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to upload invoice attachment.');
    } finally {
      setIsUploading(false);
      e.target.value = '';
    }
  };

  const handleOpenAttachment = async () => {
    try {
      const { blob, contentType } = await grnApi.fetchAttachmentBlob(id);
      const url = URL.createObjectURL(blob);
      if (contentType.includes('pdf')) {
        const link = document.createElement('a');
        link.href = url;
        link.download = `${grn.grnNumber.toLowerCase()}-invoice.pdf`;
        document.body.appendChild(link);
        link.click();
        link.remove();
      } else {
        window.open(url, '_blank', 'noopener,noreferrer');
      }
      setTimeout(() => URL.revokeObjectURL(url), 10000);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to download invoice attachment.');
    }
  };

  const handleConfirmGrn = async () => {
    if (isConfirming) return;
    setIsConfirming(true);
    setError('');
    setFlashWarning('');
    try {
      const res = await grnApi.confirmGrn(id);
      if (res?.data) {
        setGrn(res.data);
      } else {
        await loadGrn();
      }
      setFlashSuccess(res?.message || 'GRN confirmed and stock batches created successfully.');
      setShowConfirmDialog(false);
    } catch (err) {
      setError(
        err.response?.data?.message ||
          'Unable to confirm GRN. Please check your connection or permissions and try again.'
      );
      setShowConfirmDialog(false);
    } finally {
      setIsConfirming(false);
    }
  };

  const handleDeleteDraft = async () => {
    setIsDeleting(true);
    setError('');
    try {
      await grnApi.deleteDraftGrn(id);
      navigate('/inventory/grns', { replace: true });
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to delete draft GRN.');
      setShowDeleteDialog(false);
    } finally {
      setIsDeleting(false);
    }
  };

  if (loading) {
    return (
      <div className="max-w-6xl mx-auto px-4 py-12 text-center text-gray-500">
        Loading GRN details...
      </div>
    );
  }

  if (error && !grn) {
    return (
      <div className="max-w-4xl mx-auto px-4 py-10 space-y-4">
        <Link to="/inventory/grns" className="inline-flex items-center gap-1.5 text-sm font-semibold text-blue-600">
          <ArrowLeft className="w-4 h-4" /> Back to GRN List
        </Link>
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm">{error}</div>
      </div>
    );
  }

  if (!grn) return null;

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <Link
            to="/inventory/grns"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-600 hover:text-blue-800 mb-2"
          >
            <ArrowLeft className="w-4 h-4" />
            Back to GRN List
          </Link>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold text-gray-900">{grn.grnNumber}</h1>
            <span
              className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold uppercase ${
                grn.status === 'confirmed'
                  ? 'bg-emerald-100 text-emerald-800'
                  : 'bg-amber-100 text-amber-800'
              }`}
            >
              {grn.status}
            </span>
          </div>
          <p className="text-sm text-gray-600 mt-1">
            Branch: <span className="font-semibold text-gray-900">{grn.branchName}</span> ({grn.branchCode})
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

          {isAdmin && grn.status === 'confirmed' && Number(grn.outstandingAmount || 0) > 0 && (
            <button
              type="button"
              onClick={() => setShowPaymentModal(true)}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 shadow-sm"
            >
              <CreditCard className="w-4 h-4" />
              Record Payment
            </button>
          )}

          {isAdmin && grn.status === 'draft' && (
            <>
              <button
                type="button"
                disabled={isConfirming}
                onClick={() => setShowConfirmDialog(true)}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-emerald-600 text-white hover:bg-emerald-700 disabled:opacity-50 shadow-sm"
              >
                <CheckCircle2 className="w-4 h-4" />
                {isConfirming ? 'Confirming...' : 'Confirm GRN'}
              </button>
              <button
                type="button"
                onClick={() => setShowDeleteDialog(true)}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-red-50 border border-red-200 text-red-700 hover:bg-red-100"
              >
                <Trash2 className="w-4 h-4" />
                Discard Draft
              </button>
            </>
          )}
        </div>
      </div>

      {flashSuccess && (
        <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{flashSuccess}</span>
        </div>
      )}

      {flashWarning && (
        <div className="p-4 rounded-xl bg-amber-50 border border-amber-200 text-amber-800 text-sm flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{flashWarning}</span>
        </div>
      )}

      {error && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {grn.status === 'draft' && (
        <div className="p-4 rounded-xl bg-blue-50 border border-blue-200 text-blue-800 text-sm flex items-start gap-2.5">
          <Info className="w-5 h-5 shrink-0 mt-0.5" />
          <div>
            <strong>Draft Purchasing Document:</strong> This GRN has not been posted to stock yet. An administrator
            can confirm this GRN to atomically create branch-scoped Stock Batches and receipt movements.
          </div>
        </div>
      )}

      {grn.status === 'confirmed' && (
        <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-900 text-sm flex items-start gap-2.5">
          <CheckCircle2 className="w-5 h-5 shrink-0 mt-0.5 text-emerald-700" />
          <div>
            <strong>Confirmed &amp; Posted to Stock:</strong> Confirmed by{' '}
            <span className="font-semibold">{grn.postedByName || 'Administrator'}</span>
            {grn.postedAt ? ` on ${new Date(grn.postedAt).toLocaleString()}` : ''}. This document is immutable.
          </div>
        </div>
      )}

      {/* Header Summary */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-6 grid grid-cols-1 md:grid-cols-4 gap-5 text-sm">
        <div>
          <div className="text-xs font-semibold text-gray-500 uppercase">Supplier</div>
          <div className="font-semibold text-gray-900 mt-1">{grn.supplierName}</div>
        </div>
        <div>
          <div className="text-xs font-semibold text-gray-500 uppercase">Supplier Invoice #</div>
          <div className="font-semibold text-gray-900 mt-1">{grn.supplierInvoiceNumber || '—'}</div>
        </div>
        <div>
          <div className="text-xs font-semibold text-gray-500 uppercase">Received Date</div>
          <div className="font-semibold text-gray-900 mt-1">{grn.receivedDate}</div>
        </div>
        <div>
          <div className="text-xs font-semibold text-gray-500 uppercase">Created By</div>
          <div className="font-semibold text-gray-900 mt-1">{grn.createdByName || 'System'}</div>
        </div>
        {grn.notes && (
          <div className="md:col-span-4 pt-3 border-t border-gray-100">
            <div className="text-xs font-semibold text-gray-500 uppercase">Notes</div>
            <p className="text-gray-700 mt-1">{grn.notes}</p>
          </div>
        )}
      </div>

      {/* Attachment Card */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-5 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div className="flex items-center gap-3">
          <FileText className="w-5 h-5 text-blue-600" />
          <div>
            <div className="text-sm font-semibold text-gray-900">Supplier Invoice Attachment</div>
            <div className="text-xs text-gray-500">
              {grn.hasAttachment ? 'Verified attachment stored on server.' : 'No invoice attachment uploaded yet (PDF, JPG, PNG up to 4 MB).'}
            </div>
          </div>
        </div>
        <div className="flex items-center gap-2">
          {grn.hasAttachment && (
            <button
              type="button"
              onClick={handleOpenAttachment}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-semibold bg-blue-50 text-blue-700 hover:bg-blue-100"
            >
              <FileText className="w-4 h-4" />
              View / Download
            </button>
          )}
          {grn.status === 'draft' && (
            <label className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-semibold bg-gray-100 text-gray-800 hover:bg-gray-200 cursor-pointer">
              <Upload className="w-4 h-4" />
              {isUploading ? 'Uploading...' : grn.hasAttachment ? 'Replace Attachment' : 'Upload Attachment'}
              <input
                type="file"
                accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                onChange={handleUploadAttachment}
                disabled={isUploading}
                className="hidden"
              />
            </label>
          )}
        </div>
      </div>

      {/* Line Items Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
          <h2 className="text-base font-semibold text-gray-900">Line Items ({grn.items?.length || 0})</h2>
          <div className="text-sm font-bold text-gray-900">
            Total: LKR {Number(grn.totalAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
        </div>
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
              <tr>
                <th className="px-4 py-3 text-left">Product</th>
                <th className="px-4 py-3 text-center">UOM</th>
                <th className="px-4 py-3 text-right">Purchased Qty</th>
                <th className="px-4 py-3 text-right">Free Qty</th>
                <th className="px-4 py-3 text-right">Unit Cost (LKR)</th>
                <th className="px-4 py-3 text-right">Selling Snapshot</th>
                <th className="px-4 py-3 text-right">Line Total (LKR)</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {(grn.items || []).map((item) => (
                <tr key={item.id}>
                  <td className="px-4 py-3 font-medium text-gray-900">
                    {item.productName}
                    {item.productSku && (
                      <span className="ml-2 text-xs text-gray-500 font-normal">({item.productSku})</span>
                    )}
                  </td>
                  <td className="px-4 py-3 text-center">
                    <span className="px-2 py-0.5 rounded text-xs bg-gray-100 text-gray-700 font-medium">
                      {item.uomCode || item.uomName}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right">{Number(item.purchaseQuantity).toLocaleString('en-US')}</td>
                  <td className="px-4 py-3 text-right text-gray-600">
                    {Number(item.freeQuantity || 0).toLocaleString('en-US')}
                  </td>
                  <td className="px-4 py-3 text-right">
                    {Number(item.purchaseUnitPrice).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                  </td>
                  <td className="px-4 py-3 text-right text-gray-600">
                    {item.sellingPriceSnapshot !== null && item.sellingPriceSnapshot !== undefined
                      ? Number(item.sellingPriceSnapshot).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
                      : '—'}
                  </td>
                  <td className="px-4 py-3 text-right font-semibold text-gray-900">
                    {Number(item.lineTotal).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {grn.status === 'confirmed' && grn.batches && grn.batches.length > 0 && (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
          <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
            <h2 className="text-base font-semibold text-gray-900">Posted Stock Batches ({grn.batches.length})</h2>
            <span className="text-xs text-gray-500">Branch-scoped FIFO inventory lots</span>
          </div>
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
                <tr>
                  <th className="px-4 py-3 text-left">Batch #</th>
                  <th className="px-4 py-3 text-left">Product</th>
                  <th className="px-4 py-3 text-right">Received Qty</th>
                  <th className="px-4 py-3 text-right">Free Qty</th>
                  <th className="px-4 py-3 text-right">Remaining Qty</th>
                  {isAdmin && <th className="px-4 py-3 text-right">Unit Cost (LKR)</th>}
                  <th className="px-4 py-3 text-center">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {grn.batches.map((batch) => (
                  <tr key={batch.id}>
                    <td className="px-4 py-3 font-semibold text-gray-900">{batch.batchNumber}</td>
                    <td className="px-4 py-3 text-gray-800">{batch.productName}</td>
                    <td className="px-4 py-3 text-right">{Number(batch.receivedQuantity).toLocaleString('en-US')}</td>
                    <td className="px-4 py-3 text-right text-gray-600">{Number(batch.freeQuantity || 0).toLocaleString('en-US')}</td>
                    <td className="px-4 py-3 text-right font-semibold">{Number(batch.remainingQuantity).toLocaleString('en-US')}</td>
                    {isAdmin && (
                      <td className="px-4 py-3 text-right">
                        {batch.inventoryUnitCost !== null && batch.inventoryUnitCost !== undefined
                          ? Number(batch.inventoryUnitCost).toLocaleString('en-US', { minimumFractionDigits: 4, maximumFractionDigits: 4 })
                          : '—'}
                      </td>
                    )}
                    <td className="px-4 py-3 text-center">
                      <span
                        className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-semibold uppercase ${
                          batch.status === 'active'
                            ? 'bg-emerald-100 text-emerald-800'
                            : 'bg-gray-200 text-gray-700'
                        }`}
                      >
                        {batch.status}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {grn.status === 'confirmed' && (
        <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
          <div className="px-6 py-4 border-b border-gray-200 flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-semibold text-gray-900">Accounts Payable &amp; Payments</h2>
              <p className="text-xs text-gray-500">
                Status:{' '}
                <span className="font-semibold text-gray-900">{grn.paymentStatus || 'Unpaid'}</span>
              </p>
            </div>
            <div className="flex flex-wrap gap-6 text-sm">
              <div>
                <span className="text-xs text-gray-500 block">GRN Total</span>
                <span className="font-bold text-gray-900">
                  LKR {Number(grn.totalAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                </span>
              </div>
              <div>
                <span className="text-xs text-gray-500 block">Paid</span>
                <span className="font-bold text-emerald-700">
                  LKR {Number(grn.paidAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                </span>
              </div>
              <div>
                <span className="text-xs text-gray-500 block">Outstanding</span>
                <span className="font-bold text-rose-700">
                  LKR {Number(grn.outstandingAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                </span>
              </div>
            </div>
          </div>

          {grn.payments && grn.payments.length > 0 ? (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
                  <tr>
                    <th className="px-4 py-3 text-left">Payment #</th>
                    <th className="px-4 py-3 text-left">Date</th>
                    <th className="px-4 py-3 text-left">Method</th>
                    <th className="px-4 py-3 text-left">Reference #</th>
                    <th className="px-4 py-3 text-right">Amount (LKR)</th>
                    <th className="px-4 py-3 text-center">Status</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {grn.payments.map((p) => (
                    <tr key={p.id}>
                      <td className="px-4 py-3 font-semibold text-gray-900">{p.paymentNumber}</td>
                      <td className="px-4 py-3 text-gray-700">{p.paymentDate}</td>
                      <td className="px-4 py-3 text-xs uppercase text-gray-700">{p.paymentMethod?.replace('_', ' ')}</td>
                      <td className="px-4 py-3 text-gray-600">{p.referenceNumber || '—'}</td>
                      <td className="px-4 py-3 text-right font-semibold text-gray-900">
                        {Number(p.amount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                      </td>
                      <td className="px-4 py-3 text-center">
                        <span
                          className={`inline-flex px-2 py-0.5 rounded-full text-xs font-semibold uppercase ${
                            p.status === 'reversed'
                              ? 'bg-rose-100 text-rose-800'
                              : 'bg-emerald-100 text-emerald-800'
                          }`}
                        >
                          {p.status}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right space-x-2">
                        <button
                          type="button"
                          onClick={() => setSelectedReceiptPayment(p)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-blue-50 text-blue-700 hover:bg-blue-100"
                        >
                          <FileText className="w-3.5 h-3.5" />
                          Receipt
                        </button>
                        {isAdmin && p.status === 'completed' && (
                          <button
                            type="button"
                            onClick={() => setSelectedReversePayment(p)}
                            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-rose-50 text-rose-700 hover:bg-rose-100"
                          >
                            <RotateCcw className="w-3.5 h-3.5" />
                            Reverse
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="px-6 py-4 text-xs text-gray-500">
              No supplier payments recorded against this GRN yet.
            </div>
          )}
        </div>
      )}

      {showPrint && <GrnPrintView grn={grn} onClose={() => setShowPrint(false)} />}

      <RecordPaymentModal
        isOpen={showPaymentModal}
        grn={grn}
        onClose={() => setShowPaymentModal(false)}
        onSuccess={async (res) => {
          setShowPaymentModal(false);
          setFlashSuccess(res?.message || 'Payment recorded successfully.');
          await loadGrn();
        }}
      />

      <ReversePaymentModal
        isOpen={Boolean(selectedReversePayment)}
        payment={selectedReversePayment}
        onClose={() => setSelectedReversePayment(null)}
        onSuccess={async (res) => {
          setSelectedReversePayment(null);
          setFlashSuccess(res?.message || 'Payment reversed successfully.');
          await loadGrn();
        }}
      />

      <PaymentReceiptModal
        payment={selectedReceiptPayment}
        onClose={() => setSelectedReceiptPayment(null)}
      />

      <ConfirmActionDialog
        isOpen={showConfirmDialog}
        title={`Confirm GRN #${grn.grnNumber}?`}
        message="Confirming this GRN will permanently post its quantities to inventory and create stock batches."
        confirmLabel="Confirm & Post Stock"
        variant="warning"
        loading={isConfirming}
        onCancel={() => !isConfirming && setShowConfirmDialog(false)}
        onConfirm={handleConfirmGrn}
      />

      <ConfirmActionDialog
        isOpen={showDeleteDialog}
        title="Discard Draft GRN?"
        message={`Are you sure you want to permanently discard draft GRN #${grn.grnNumber}? This action cannot be undone.`}
        confirmLabel="Discard Draft"
        variant="danger"
        loading={isDeleting}
        onCancel={() => setShowDeleteDialog(false)}
        onConfirm={handleDeleteDraft}
      />
    </div>
  );
}
