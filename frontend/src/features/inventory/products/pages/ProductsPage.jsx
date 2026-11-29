import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../../../../context/AuthContext';
import { productApi } from '../services/productApi';
import ProductFormModal from '../components/ProductFormModal';
import ConfirmActionDialog from '../../../masterData/services/components/ConfirmActionDialog';
import {
  AlertCircle,
  CheckCircle,
  Edit3,
  Package,
  Plus,
  Power,
  RefreshCw,
  Search,
  Shield,
  Trash2,
} from 'lucide-react';

export default function ProductsPage() {
  const { isAdmin } = useAuth();

  const [products, setProducts] = useState([]);
  const [uoms, setUoms] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [pageInfo, setPageInfo] = useState({ number: 0, totalPages: 0, totalElements: 0 });
  const [search, setSearch] = useState('');
  const [supplierFilter, setSupplierFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [modalMode, setModalMode] = useState('create');
  const [selectedProduct, setSelectedProduct] = useState(null);

  const [statusTarget, setStatusTarget] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [actionLoading, setActionLoading] = useState(false);

  const showTempSuccess = (msg) => {
    setSuccessMsg(msg);
    setTimeout(() => setSuccessMsg(''), 4000);
  };

  useEffect(() => {
    Promise.all([productApi.listUoms(true), productApi.lookupSuppliers(true)])
      .then(([uomList, supList]) => {
        setUoms(Array.isArray(uomList) ? uomList : []);
        setSuppliers(Array.isArray(supList) ? supList : []);
      })
      .catch(() => {
        setUoms([]);
        setSuppliers([]);
      });
  }, []);

  const loadProducts = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await productApi.listProducts({
        search,
        supplierId: supplierFilter,
        status: statusFilter,
        page,
        size: 10,
      });
      setProducts(Array.isArray(data?.content) ? data.content : []);
      setPageInfo({
        number: data?.page?.number ?? data?.number ?? 0,
        totalPages: data?.page?.totalPages ?? data?.totalPages ?? 0,
        totalElements: data?.page?.totalElements ?? data?.totalElements ?? 0,
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load products.');
    } finally {
      setLoading(false);
    }
  }, [search, supplierFilter, statusFilter, page]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  const handleCreate = async (payload, selectedFile) => {
    const res = await productApi.createProduct(payload);
    const created = res?.data;
    if (selectedFile && created?.id) {
      try {
        await productApi.uploadProductImage(created.id, selectedFile);
      } catch (uploadErr) {
        setModalMode('edit');
        setSelectedProduct(created);
        await loadProducts();
        const errMsg = uploadErr.response?.data?.message || 'Image upload failed.';
        throw {
          response: {
            data: {
              message: `Product '${created.name}' was created, but image upload failed: ${errMsg} You can retry uploading the image now.`,
            },
          },
        };
      }
    }
    setModalOpen(false);
    showTempSuccess(res?.message || 'Product created successfully.');
    await loadProducts();
  };

  const handleUpdate = async (payload, selectedFile) => {
    const res = await productApi.updateProduct(selectedProduct.id, payload);
    const updated = res?.data || selectedProduct;
    if (selectedFile) {
      try {
        await productApi.uploadProductImage(selectedProduct.id, selectedFile);
      } catch (uploadErr) {
        setSelectedProduct(updated);
        await loadProducts();
        const errMsg = uploadErr.response?.data?.message || 'Image upload failed.';
        throw {
          response: {
            data: {
              message: `Product details were saved, but image upload failed: ${errMsg} You can retry uploading the image.`,
            },
          },
        };
      }
    }
    setModalOpen(false);
    setSelectedProduct(null);
    showTempSuccess(res?.message || 'Product updated successfully.');
    await loadProducts();
  };

  const handleConfirmStatus = async () => {
    if (!statusTarget) return;
    setActionLoading(true);
    setError('');
    try {
      const res = await productApi.updateProductStatus(
        statusTarget.id,
        !statusTarget.isActive,
        statusTarget.version
      );
      setStatusTarget(null);
      showTempSuccess(res?.message || 'Product status updated.');
      await loadProducts();
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update product status.');
      setStatusTarget(null);
    } finally {
      setActionLoading(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setActionLoading(true);
    setError('');
    try {
      const res = await productApi.deleteProduct(deleteTarget.id);
      setDeleteTarget(null);
      showTempSuccess(res?.message || 'Product deleted successfully.');
      await loadProducts();
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to delete product.');
      setDeleteTarget(null);
    } finally {
      setActionLoading(false);
    }
  };

  return (
    <div className="flex-1 max-w-6xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Package className="w-6 h-6 text-[#2563EB]" />
            <h1 className="text-2xl font-bold text-[#0B1849]">Products</h1>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-100 text-blue-800">
              {pageInfo.totalElements} Total
            </span>
          </div>
          <p className="text-xs text-gray-500 mt-1">
            Global product catalog with units of measurement, SKU uniqueness, and preferred suppliers.
          </p>
        </div>

        {isAdmin ? (
          <button
            type="button"
            onClick={() => {
              setModalMode('create');
              setSelectedProduct(null);
              setModalOpen(true);
            }}
            className="inline-flex items-center gap-1.5 px-4 py-2 bg-[#0B1849] hover:bg-[#15286e] text-white text-xs font-semibold rounded-lg self-start sm:self-auto"
          >
            <Plus className="w-4 h-4" />
            Add Product
          </button>
        ) : (
          <div className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 text-xs font-medium">
            <Shield className="w-3.5 h-3.5" />
            View-Only Mode
          </div>
        )}
      </div>

      {successMsg && (
        <div
          role="status"
          className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-800 flex items-center gap-2"
        >
          <CheckCircle className="w-4 h-4 text-emerald-600 flex-shrink-0" />
          <span>{successMsg}</span>
        </div>
      )}

      {error && (
        <div
          role="alert"
          className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800 flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm p-4 flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            aria-label="Search products"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search by product name, SKU, or description..."
            className="w-full pl-9 pr-3 py-2 text-xs border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
          />
        </div>

        <select
          aria-label="Filter by supplier"
          value={supplierFilter}
          onChange={(e) => {
            setSupplierFilter(e.target.value);
            setPage(0);
          }}
          className="px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
        >
          <option value="">All Suppliers</option>
          {suppliers.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
            </option>
          ))}
        </select>

        <select
          aria-label="Filter by status"
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
          className="px-3 py-2 text-xs border border-gray-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-[#2563EB]"
        >
          <option value="">All Statuses</option>
          <option value="active">Active</option>
          <option value="inactive">Inactive</option>
        </select>
      </div>

      <div className="bg-white rounded-2xl border border-gray-200 shadow-sm overflow-hidden">
        {loading ? (
          <div className="flex items-center justify-center py-14">
            <RefreshCw className="w-6 h-6 animate-spin text-[#2563EB]" />
          </div>
        ) : products.length === 0 ? (
          <div className="py-12 text-center text-xs text-gray-500">
            No products match the current filter criteria.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-xs">
              <thead className="bg-[#F6F7F9]">
                <tr>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Product
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    SKU
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    UOM
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Preferred Supplier
                  </th>
                  <th className="px-4 py-3 text-right font-bold text-gray-600 uppercase tracking-wider">
                    Selling Price
                  </th>
                  <th className="px-4 py-3 text-left font-bold text-gray-600 uppercase tracking-wider">
                    Status
                  </th>
                  {isAdmin && (
                    <th className="px-4 py-3 text-right font-bold text-gray-600 uppercase tracking-wider">
                      Actions
                    </th>
                  )}
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {products.map((p) => (
                  <tr key={p.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-semibold text-[#0B1849]">
                      <div className="flex items-center gap-3">
                        {p.hasImage && p.imageUrl ? (
                          <img
                            src={p.imageUrl}
                            alt={p.name}
                            onError={(e) => {
                              e.currentTarget.style.display = 'none';
                            }}
                            className="w-9 h-9 rounded-lg object-cover border border-gray-200 flex-shrink-0"
                          />
                        ) : (
                          <div className="w-9 h-9 rounded-lg bg-slate-100 border border-gray-200 flex items-center justify-center flex-shrink-0">
                            <Package className="w-4 h-4 text-gray-400" />
                          </div>
                        )}
                        <span>{p.name}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3 font-mono text-gray-600">{p.sku || '—'}</td>
                    <td className="px-4 py-3 text-gray-700">
                      {p.uomName} {p.uomCode ? `(${p.uomCode})` : ''}
                    </td>
                    <td className="px-4 py-3 text-gray-700">{p.preferredSupplierName || '—'}</td>
                    <td className="px-4 py-3 text-right font-mono font-semibold text-gray-900">
                      {Number(p.sellingPrice ?? 0).toFixed(2)}
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`px-2 py-0.5 rounded-full text-[11px] font-semibold ${
                          p.isActive
                            ? 'bg-emerald-50 text-emerald-700'
                            : 'bg-rose-50 text-rose-700'
                        }`}
                      >
                        {p.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    {isAdmin && (
                      <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => {
                            setModalMode('edit');
                            setSelectedProduct(p);
                            setModalOpen(true);
                          }}
                          className="inline-flex items-center gap-1 px-2.5 py-1 border border-gray-300 rounded-md text-gray-700 hover:bg-gray-100 font-medium"
                        >
                          <Edit3 className="w-3 h-3" />
                          Edit
                        </button>
                        <button
                          type="button"
                          onClick={() => setStatusTarget(p)}
                          className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-md font-medium ${
                            p.isActive
                              ? 'border border-amber-300 text-amber-800 hover:bg-amber-50'
                              : 'border border-emerald-300 text-emerald-800 hover:bg-emerald-50'
                          }`}
                        >
                          <Power className="w-3 h-3" />
                          {p.isActive ? 'Deactivate' : 'Activate'}
                        </button>
                        <button
                          type="button"
                          onClick={() => setDeleteTarget(p)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 border border-rose-300 rounded-md text-rose-700 hover:bg-rose-50 font-medium"
                        >
                          <Trash2 className="w-3 h-3" />
                          Delete
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {pageInfo.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-gray-200 flex items-center justify-between text-xs">
            <span className="text-gray-500">
              Page {pageInfo.number + 1} of {pageInfo.totalPages}
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={pageInfo.number <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="px-3 py-1 border border-gray-300 rounded-md text-gray-700 disabled:opacity-50"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={pageInfo.number + 1 >= pageInfo.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="px-3 py-1 border border-gray-300 rounded-md text-gray-700 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      <ProductFormModal
        isOpen={modalOpen}
        mode={modalMode}
        initialData={selectedProduct}
        uoms={uoms}
        suppliers={suppliers}
        onSubmit={modalMode === 'edit' ? handleUpdate : handleCreate}
        onClose={() => {
          setModalOpen(false);
          setSelectedProduct(null);
        }}
      />

      <ConfirmActionDialog
        isOpen={Boolean(statusTarget)}
        title={statusTarget?.isActive ? 'Deactivate Product' : 'Activate Product'}
        message={
          statusTarget?.isActive
            ? `Deactivating "${statusTarget?.name}" excludes it from new purchases while preserving historical stock records.`
            : `Activating "${statusTarget?.name}" makes it available for new GRNs and sales.`
        }
        confirmLabel={statusTarget?.isActive ? 'Deactivate' : 'Activate'}
        variant={statusTarget?.isActive ? 'warning' : 'success'}
        loading={actionLoading}
        onConfirm={handleConfirmStatus}
        onCancel={() => setStatusTarget(null)}
      />

      <ConfirmActionDialog
        isOpen={Boolean(deleteTarget)}
        title="Delete Product"
        message={`Are you sure you want to delete "${deleteTarget?.name}"? Products with stock batches or purchase history cannot be deleted.`}
        confirmLabel="Delete"
        variant="danger"
        loading={actionLoading}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}
