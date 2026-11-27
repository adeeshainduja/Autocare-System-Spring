import apiClient from '../../../services/api';

export const customerApi = {
  /**
   * Fetches paginated customers with search, type, and status filters.
   */
  async listCustomers({
    search = '',
    customerType = '',
    status = '',
    page = 0,
    size = 15,
    sort = 'id,desc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (customerType) params.append('customerType', customerType);
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/customers?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches single customer profile by ID.
   */
  async getCustomerById(id) {
    const response = await apiClient.get(`/customers/${id}`);
    return response.data?.data;
  },

  /**
   * Fetches vehicles linked to a customer (integration point for Section 4.2).
   */
  async getCustomerVehicles(id) {
    const response = await apiClient.get(`/customers/${id}/vehicles`);
    return response.data?.data || [];
  },

  /**
   * Registers a new individual or company customer.
   */
  async createCustomer(payload) {
    const response = await apiClient.post('/customers', payload);
    return response.data;
  },

  /**
   * Updates permitted customer profile fields.
   */
  async updateCustomer(id, payload) {
    const response = await apiClient.put(`/customers/${id}`, payload);
    return response.data;
  },

  /**
   * Updates customer active/inactive status (Admin only).
   */
  async updateCustomerStatus(id, status) {
    const response = await apiClient.patch(`/customers/${id}/status`, { status });
    return response.data;
  },
};
