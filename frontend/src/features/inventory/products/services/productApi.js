import apiClient from '../../../../services/api';

export const productApi = {
  async listProducts({
    search = '',
    supplierId = '',
    status = '',
    page = 0,
    size = 10,
    sort = 'name,asc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (supplierId) params.append('supplierId', supplierId);
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/inventory/products?${params.toString()}`);
    return response.data?.data;
  },

  async getProductById(id) {
    const response = await apiClient.get(`/inventory/products/${id}`);
    return response.data?.data;
  },

  async createProduct(payload) {
    const response = await apiClient.post('/inventory/products', payload);
    return response.data;
  },

  async updateProduct(id, payload) {
    const response = await apiClient.put(`/inventory/products/${id}`, payload);
    return response.data;
  },

  async updateProductStatus(id, isActive, expectedVersion) {
    const response = await apiClient.patch(`/inventory/products/${id}/status`, {
      isActive,
      expectedVersion,
    });
    return response.data;
  },

  async deleteProduct(id) {
    const response = await apiClient.delete(`/inventory/products/${id}`);
    return response.data;
  },

  async uploadProductImage(id, file) {
    const formData = new FormData();
    formData.append('image', file);
    const response = await apiClient.post(`/inventory/products/${id}/image`, formData);
    return response.data;
  },

  async listUoms(activeOnly = true) {
    const response = await apiClient.get(`/inventory/uoms?activeOnly=${activeOnly}`);
    return response.data?.data || [];
  },

  async lookupSuppliers(activeOnly = true) {
    const response = await apiClient.get(`/inventory/suppliers/lookup?activeOnly=${activeOnly}`);
    return response.data?.data || [];
  },
};
