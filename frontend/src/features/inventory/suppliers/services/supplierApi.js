import apiClient from '../../../../services/api';

export const supplierApi = {
  /**
   * Fetches paginated global suppliers with optional search and active/inactive filter.
   */
  async listSuppliers({
    search = '',
    status = '',
    page = 0,
    size = 10,
    sort = 'name,asc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/inventory/suppliers?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches a single supplier by ID.
   */
  async getSupplierById(id) {
    const response = await apiClient.get(`/inventory/suppliers/${id}`);
    return response.data?.data;
  },

  /**
   * Creates a new global supplier (Admin only).
   */
  async createSupplier(payload) {
    const response = await apiClient.post('/inventory/suppliers', payload);
    return response.data;
  },

  /**
   * Updates an existing supplier with optimistic locking expectedVersion (Admin only).
   */
  async updateSupplier(id, payload) {
    const response = await apiClient.put(`/inventory/suppliers/${id}`, payload);
    return response.data;
  },

  /**
   * Activates or deactivates a supplier with optimistic locking expectedVersion (Admin only).
   */
  async updateSupplierStatus(id, isActive, expectedVersion) {
    const response = await apiClient.patch(`/inventory/suppliers/${id}/status`, {
      isActive,
      expectedVersion,
    });
    return response.data;
  },

  /**
   * Deletes an eligible supplier without purchase/GRN history (Admin only).
   */
  async deleteSupplier(id) {
    const response = await apiClient.delete(`/inventory/suppliers/${id}`);
    return response.data;
  },

  /**
   * Returns the same-origin authenticated CSV export URL (Admin only).
   */
  getExportUrl({ search = '', status = '' } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (status) params.append('status', status);
    const qs = params.toString();
    return `/api/v1/inventory/suppliers/export${qs ? `?${qs}` : ''}`;
  },
};
