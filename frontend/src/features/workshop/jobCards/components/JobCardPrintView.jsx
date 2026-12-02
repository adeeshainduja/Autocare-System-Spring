import React from 'react';
import { Printer, X } from 'lucide-react';

export default function JobCardPrintView({ jobCard, onClose }) {
  if (!jobCard) return null;

  return (
    <div className="fixed inset-0 z-50 bg-gray-900/60 flex items-center justify-center p-4 overflow-y-auto print:static print:bg-white print:p-0">
      <div className="bg-white rounded-2xl shadow-xl max-w-3xl w-full p-8 print:shadow-none print:rounded-none print:max-w-none">
        <div className="flex items-center justify-between border-b border-gray-200 pb-4 mb-6 print:hidden">
          <h2 className="text-base font-bold text-gray-900">Job Card Sheet — {jobCard.jobNumber}</h2>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => window.print()}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700"
            >
              <Printer className="w-4 h-4" />
              Print Job Card
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-1.5 rounded-lg text-gray-500 hover:bg-gray-100"
              aria-label="Close print preview"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        <div className="flex justify-between items-start mb-6">
          <div>
            <h1 className="text-2xl font-bold text-gray-900">WORKSHOP JOB CARD</h1>
            <p className="text-xs text-gray-600 mt-1">AutoCare Enterprise Workshop System</p>
            <p className="text-xs text-gray-600">
              Branch: <span className="font-semibold text-gray-900">{jobCard.branchName}</span> ({jobCard.branchCode})
            </p>
          </div>
          <div className="text-right text-sm">
            <div className="text-lg font-bold text-gray-900">{jobCard.jobNumber}</div>
            <div className="text-xs text-gray-600 mt-0.5">Date: {jobCard.jobDate}</div>
            <div className="text-xs text-gray-600 uppercase font-semibold">
              Status: {jobCard.status?.replace('_', ' ')}
            </div>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-4 bg-gray-50 rounded-xl p-4 mb-6 text-sm">
          <div>
            <div className="text-xs font-semibold text-gray-500 uppercase">Customer</div>
            <div className="font-semibold text-gray-900 mt-0.5">{jobCard.customerName}</div>
            <div className="text-xs text-gray-600">{jobCard.customerPhone || '—'}</div>
          </div>
          <div>
            <div className="text-xs font-semibold text-gray-500 uppercase">Vehicle</div>
            <div className="font-semibold text-gray-900 mt-0.5">
              {jobCard.vehicleNumber} ({jobCard.vehicleTypeName})
            </div>
            <div className="text-xs text-gray-600">
              Mileage: {Number(jobCard.currentMileage || 0).toLocaleString('en-US')} km
              {jobCard.nextServiceMileage
                ? ` • Next: ${Number(jobCard.nextServiceMileage).toLocaleString('en-US')} km`
                : ''}
            </div>
          </div>
          <div>
            <div className="text-xs font-semibold text-gray-500 uppercase">Assigned Technician</div>
            <div className="font-medium text-gray-900 mt-0.5">{jobCard.assignedToName || 'Unassigned'}</div>
          </div>
          <div>
            <div className="text-xs font-semibold text-gray-500 uppercase">Driver</div>
            <div className="font-medium text-gray-900 mt-0.5">
              {jobCard.driverName ? `${jobCard.driverName} (${jobCard.driverMobile || 'N/A'})` : 'Owner / Walk-in'}
            </div>
          </div>
        </div>

        {jobCard.carpets && jobCard.carpets.length > 0 && (
          <div className="mb-6">
            <h3 className="text-xs font-bold uppercase text-gray-700 mb-2">Carpet Intake Checklist</h3>
            <div className="grid grid-cols-3 gap-2 text-xs">
              {jobCard.carpets.map((c) => (
                <div key={c.id || c.carpetCategoryId} className="bg-gray-50 border border-gray-200 rounded-lg px-3 py-2 flex justify-between">
                  <span className="font-medium text-gray-800">{c.categoryName}</span>
                  <span className="font-bold text-gray-900">x{c.quantity}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {jobCard.services && jobCard.services.length > 0 && (
          <div className="mb-6">
            <h3 className="text-xs font-bold uppercase text-gray-700 mb-2">Services &amp; Labor</h3>
            <table className="w-full text-xs border border-gray-200 rounded-lg overflow-hidden">
              <thead className="bg-gray-50 text-gray-600 uppercase">
                <tr>
                  <th className="px-3 py-2 text-left">Service</th>
                  <th className="px-3 py-2 text-right">Unit Price</th>
                  <th className="px-3 py-2 text-center">Qty</th>
                  <th className="px-3 py-2 text-right">Total</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-200">
                {jobCard.services.map((s) => (
                  <tr key={s.id}>
                    <td className="px-3 py-2 font-medium text-gray-900">
                      {s.serviceName} {s.serviceCode ? `(${s.serviceCode})` : ''}
                    </td>
                    <td className="px-3 py-2 text-right">
                      {s.pricePending ? 'Pending' : `LKR ${Number(s.unitPrice || 0).toFixed(2)}`}
                    </td>
                    <td className="px-3 py-2 text-center">{s.quantity}</td>
                    <td className="px-3 py-2 text-right font-semibold">
                      LKR {Number(s.lineTotal || 0).toFixed(2)}
                    </td>
                  </tr>
                ))}
              </tbody>
              <tfoot className="bg-gray-50 font-bold">
                <tr>
                  <td colSpan={3} className="px-3 py-2 text-right">Service Total</td>
                  <td className="px-3 py-2 text-right">
                    LKR {Number(jobCard.serviceTotal || 0).toFixed(2)}
                  </td>
                </tr>
                <tr>
                  <td colSpan={3} className="px-3 py-2 text-right">Grand Total</td>
                  <td className="px-3 py-2 text-right">
                    LKR {Number(jobCard.grandTotal || 0).toFixed(2)}
                  </td>
                </tr>
              </tfoot>
            </table>
          </div>
        )}

        <div className="grid grid-cols-2 gap-4 text-xs border-t border-gray-200 pt-4">
          <div>
            <div className="font-semibold text-gray-700 mb-1">Customer Notes / Requests</div>
            <p className="text-gray-600 whitespace-pre-line">{jobCard.customerNotes || 'None'}</p>
          </div>
          <div>
            <div className="font-semibold text-gray-700 mb-1">Service / Technician Notes</div>
            <p className="text-gray-600 whitespace-pre-line">{jobCard.serviceNotes || 'None'}</p>
          </div>
        </div>
      </div>
    </div>
  );
}
