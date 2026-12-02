import React, { useCallback, useEffect, useState } from 'react';
import { BarChart3, Search, Download, AlertTriangle, Layers, History, Filter } from 'lucide-react';
import { useAuth } from '../../../../context/AuthContext';
import { stockReportApi } from '../services/stockReportApi';
import { supplierApi } from '../../suppliers/services/supplierApi';
import ProductBatchesModal from '../components/ProductBatchesModal';
import PriceHistoryModal from '../components/PriceHistoryModal';

export default function StockReportPage() {
  const { isAdmin } = useAuth();

  const [report, setReport] = useState(null);
  const [suppliers, setSuppliers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [exporting, setExporting] = useState(false);

  const [search, setSearch] = useState('');
  const [supplierId, setSupplierId] = useState('');
  const [lowStockOnly, setLowStockOnly] = useState(false);
  const [page, setPage] = useState(0);

  const [selectedBatchesProduct, setSelectedBatchesProduct] = useState(null);
  const [selectedPriceProduct, setSelectedPriceProduct] = useState(null);

  useEffect(() => {
    let active = true;
    supplierApi
      .listSuppliers({ page: 0, size: 100, sort: 'name,asc' })
      .then((res) => {
        if (active) setSuppliers(res?.content || []);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const loadReport = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await stockReportApi.getStockReport({
        search,
        supplierId,
        lowStockOnly,
        page,
        size: 10,
      });
      setReport(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load branch stock report.');
    } finally {
      setLoading(false);
    }
  }, [search, supplierId, lowStockOnly, page]);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  const handleExportCsv = async () => {
    setExporting(true);
    setError('');
    try {
      const blob = await stockReportApi.exportStockReportCsv({ search, supplierId, lowStockOnly });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `stock-report-${report?.branchCode || 'branch'}.csv`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 5000);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to export CSV report.');
    } finally {
      setExporting(false);
    }
  };

  const handleReset = () => {
    setSearch('');
    setSupplierId('');
    setLowStockOnly(false);
    setPage(0);
  };

  const items = report?.content || [];

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2.5">
            <BarChart3 className="w-7 h-7 text-blue-600" />
            Branch Stock Report &amp; Valuation
          </h1>
          <p className="text-sm text-gray-600 mt-1">
            {report?.branchName
              ? `Live database-aggregated stock for ${report.branchName} (${report.branchCode}).`
              : 'Branch-scoped inventory availability, low-stock alerts, and FIFO batch valuation.'}
          </p>
        </div>

        {isAdmin && (
          <button
            type="button"
            disabled={exporting}
            onClick={handleExportCsv}
            className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl text-sm font-semibold bg-emerald-600 text-white hover:bg-emerald-700 disabled:opacity-50 shadow-sm"
          >
            <Download className="w-4 h-4" />
            {exporting ? 'Exporting...' : 'Export CSV'}
          </button>
        )}
      </div>

      {/* Summary Cards */}
      <div className={`grid grid-cols-1 sm:grid-cols-2 ${isAdmin ? 'lg:grid-cols-4' : 'lg:grid-cols-3'} gap-4`}>
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Catalog Products</div>
          <div className="text-2xl font-bold text-gray-900 mt-1">{report?.totalProducts ?? 0}</div>
        </div>
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase flex items-center gap-1.5">
            <AlertTriangle className="w-3.5 h-3.5 text-amber-500" />
            Low-Stock Alerts
          </div>
          <div className="text-2xl font-bold text-amber-600 mt-1">{report?.lowStockCount ?? 0}</div>
        </div>
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
          <div className="text-xs font-semibold text-gray-500 uppercase">Out of Stock</div>
          <div className="text-2xl font-bold text-rose-600 mt-1">{report?.outOfStockCount ?? 0}</div>
        </div>
        {isAdmin && (
          <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-sm">
            <div className="text-xs font-semibold text-gray-500 uppercase">Branch FIFO Valuation</div>
            <div className="text-2xl font-bold text-emerald-700 mt-1">
              LKR{' '}
              {Number(report?.totalInventoryValue ?? 0).toLocaleString('en-US', {
                minimumFractionDigits: 2,
                maximumFractionDigits: 2,
              })}
            </div>
          </div>
        )}
      </div>

      {/* Filters */}
      <div className="bg-white rounded-2xl border border-gray-200 p-4 shadow-sm">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
          <div>
            <label className="block text-xs font-semibold text-gray-600 mb-1">Search</label>
            <div className="relative">
              <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5" />
              <input
                type="text"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder="Product, SKU, supplier..."
                className="w-full pl-9 pr-3 py-2 text-sm border border-gray-300 rounded-lg"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-600 mb-1">Preferred Supplier</label>
            <select
              value={supplierId}
              onChange={(e) => {
                setSupplierId(e.target.value);
                setPage(0);
              }}
              className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg"
            >
              <option value="">All Suppliers</option>
              {suppliers.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-center h-10">
            <label className="inline-flex items-center gap-2 text-sm font-medium text-gray-700 cursor-pointer">
              <input
                type="checkbox"
                checked={lowStockOnly}
                onChange={(e) => {
                  setLowStockOnly(e.target.checked);
                  setPage(0);
                }}
                className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
              />
              Low-Stock Alerts Only
            </label>
          </div>

          <div className="flex justify-end">
            <button
              type="button"
              onClick={handleReset}
              className="inline-flex items-center gap-1.5 px-3 py-2 text-xs font-semibold text-gray-600 bg-gray-100 hover:bg-gray-200 rounded-lg"
            >
              <Filter className="w-4 h-4" />
              Reset
            </button>
          </div>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-sm text-red-700">{error}</div>
      )}

      {/* Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50 text-xs font-semibold text-gray-600 uppercase">
              <tr>
                <th className="px-4 py-3 text-left">SKU</th>
                <th className="px-4 py-3 text-left">Product</th>
                <th className="px-4 py-3 text-center">UOM</th>
                <th className="px-4 py-3 text-left">Supplier</th>
                <th className="px-4 py-3 text-right">Available</th>
                <th className="px-4 py-3 text-right">Min Alert</th>
                <th className="px-4 py-3 text-right">Selling Price</th>
                {isAdmin && <th className="px-4 py-3 text-right">FIFO Value (LKR)</th>}
                <th className="px-4 py-3 text-center">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {loading ? (
                <tr>
                  <td colSpan={isAdmin ? 10 : 9} className="px-4 py-8 text-center text-gray-500">
                    Loading branch stock report...
                  </td>
                </tr>
              ) : items.length === 0 ? (
                <tr>
                  <td colSpan={isAdmin ? 10 : 9} className="px-4 py-8 text-center text-gray-500">
                    No matching products found.
                  </td>
                </tr>
              ) : (
                items.map((item) => (
                  <tr key={item.productId} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-mono text-xs text-gray-600">{item.sku || '—'}</td>
                    <td className="px-4 py-3 font-medium text-gray-900">{item.productName}</td>
                    <td className="px-4 py-3 text-center">
                      <span className="px-2 py-0.5 rounded text-xs bg-gray-100 text-gray-700 font-medium">
                        {item.uomCode || item.uomName}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-gray-700">{item.preferredSupplierName || '—'}</td>
                    <td className="px-4 py-3 text-right font-semibold text-gray-900">
                      {Number(item.availableStock || 0).toLocaleString('en-US')}
                    </td>
                    <td className="px-4 py-3 text-right text-gray-600">
                      {Number(item.minStock || 0).toLocaleString('en-US')}
                    </td>
                    <td className="px-4 py-3 text-right text-gray-700">
                      {Number(item.sellingPrice || 0).toLocaleString('en-US', {
                        minimumFractionDigits: 2,
                        maximumFractionDigits: 2,
                      })}
                    </td>
                    {isAdmin && (
                      <td className="px-4 py-3 text-right font-semibold text-gray-900">
                        {item.inventoryValue !== null && item.inventoryValue !== undefined
                          ? Number(item.inventoryValue).toLocaleString('en-US', {
                              minimumFractionDigits: 2,
                              maximumFractionDigits: 2,
                            })
                          : '—'}
                      </td>
                    )}
                    <td className="px-4 py-3 text-center">
                      <span
                        className={`inline-flex px-2 py-0.5 rounded-full text-xs font-semibold ${
                          item.stockStatus === 'Low Stock'
                            ? 'bg-amber-100 text-amber-800'
                            : item.stockStatus === 'In Stock'
                              ? 'bg-emerald-100 text-emerald-800'
                              : 'bg-rose-100 text-rose-800'
                        }`}
                      >
                        {item.stockStatus}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right space-x-1.5 whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => setSelectedBatchesProduct(item)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-blue-50 text-blue-700 hover:bg-blue-100"
                      >
                        <Layers className="w-3.5 h-3.5" />
                        Batches
                      </button>
                      {isAdmin && (
                        <button
                          type="button"
                          onClick={() => setSelectedPriceProduct(item)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-semibold bg-gray-100 text-gray-800 hover:bg-gray-200"
                        >
                          <History className="w-3.5 h-3.5" />
                          Price History
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {report && report.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-gray-200 flex items-center justify-between text-xs text-gray-600">
            <span>
              Page {report.number + 1} of {report.totalPages} ({report.totalElements} products)
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={report.number <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="px-3 py-1 rounded border border-gray-300 disabled:opacity-40"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={report.number + 1 >= report.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="px-3 py-1 rounded border border-gray-300 disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      <ProductBatchesModal
        product={selectedBatchesProduct}
        isAdmin={isAdmin}
        onClose={() => setSelectedBatchesProduct(null)}
      />

      {isAdmin && (
        <PriceHistoryModal
          product={selectedPriceProduct}
          onClose={() => setSelectedPriceProduct(null)}
        />
      )}
    </div>
  );
}
