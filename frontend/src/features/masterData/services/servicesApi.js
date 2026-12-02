import apiClient from '../../../services/api';

export const servicesApi = {
  /**
   * Fetches paginated workshop services with optional search and status filters.
   */
  async listServices({ search = '', status = '', page = 0, size = 10, sort = 'name,asc' } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/master-data/services?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches a single service by ID.
   */
  async getServiceById(id) {
    const response = await apiClient.get(`/master-data/services/${id}`);
    return response.data?.data;
  },

  /**
   * Fetches the next suggested service code (Admin only).
   */
  async getSuggestedCode() {
    const response = await apiClient.get('/master-data/services/suggested-code');
    return response.data?.data?.suggestedCode || '';
  },

  /**
   * Creates a new service entry (Admin only).
   */
  async createService(payload) {
    const response = await apiClient.post('/master-data/services', payload);
    return response.data;
  },

  /**
   * Updates an existing service entry (Admin only).
   */
  async updateService(id, payload) {
    const response = await apiClient.put(`/master-data/services/${id}`, payload);
    return response.data;
  },

  /**
   * Toggles or explicitly updates a service's active/inactive status (Admin only).
   */
  async toggleServiceStatus(id, status = null) {
    const config = status ? { status } : undefined;
    const response = await apiClient.patch(`/master-data/services/${id}/status`, config);
    return response.data;
  },

  /**
   * Requests deletion of a service (Admin only; blocked by server retention policy).
   */
  async deleteService(id) {
    const response = await apiClient.delete(`/master-data/services/${id}`);
    return response.data;
  },

  /**
   * Fetches vehicle-type-specific selling prices (and Admin-only costs) for a service.
   */
  async getServiceVehiclePrices(id) {
    const response = await apiClient.get(`/master-data/services/${id}/vehicle-prices`);
    return response.data?.data || [];
  },

  /**
   * Updates vehicle-type-specific prices and costs for a service (Admin only).
   */
  async updateServiceVehiclePrices(id, prices) {
    const response = await apiClient.put(`/master-data/services/${id}/vehicle-prices`, { prices });
    return response.data;
  },
};
