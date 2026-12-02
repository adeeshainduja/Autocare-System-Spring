import apiClient from '../../../../services/api';

export const jobCardApi = {
  async listJobCards({
    search = '',
    status = '',
    dateFilter = '',
    page = 0,
    size = 15,
    sort = 'id,desc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (status) params.append('status', status);
    if (dateFilter) params.append('dateFilter', dateFilter);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/workshop/job-cards?${params.toString()}`);
    return response.data?.data;
  },

  async getJobCardById(id) {
    const response = await apiClient.get(`/workshop/job-cards/${id}`);
    return response.data?.data;
  },

  async listBranchTechnicians() {
    const response = await apiClient.get('/workshop/job-cards/technicians');
    return response.data?.data || [];
  },

  async getVehicleTypeCarpets(vehicleTypeId) {
    const response = await apiClient.get(`/master-data/vehicle-types/${vehicleTypeId}/carpet-categories`);
    return response.data?.data;
  },

  async createJobCard(payload) {
    const response = await apiClient.post('/workshop/job-cards', payload);
    return response.data;
  },

  async updateJobCard(id, payload) {
    const response = await apiClient.put(`/workshop/job-cards/${id}`, payload);
    return response.data;
  },

  async updateCarpets(id, payload) {
    const response = await apiClient.put(`/workshop/job-cards/${id}/carpets`, payload);
    return response.data;
  },

  async updateStatus(id, action, expectedVersion = null) {
    const response = await apiClient.patch(`/workshop/job-cards/${id}/status`, {
      action,
      expectedVersion,
    });
    return response.data;
  },

  async cancelJobCard(id, cancellationReason, expectedVersion = null) {
    const response = await apiClient.post(`/workshop/job-cards/${id}/cancel`, {
      cancellationReason,
      expectedVersion,
    });
    return response.data;
  },

  async getServicePrice(jobCardId, serviceId) {
    const response = await apiClient.get(`/workshop/job-cards/${jobCardId}/services/${serviceId}/price`);
    return response.data?.data;
  },

  async addServiceLine(jobCardId, payload) {
    const response = await apiClient.post(`/workshop/job-cards/${jobCardId}/services`, payload);
    return response.data;
  },

  async updateServiceLine(jobCardId, itemId, payload) {
    const response = await apiClient.put(`/workshop/job-cards/${jobCardId}/services/${itemId}`, payload);
    return response.data;
  },

  async removeServiceLine(jobCardId, itemId, expectedVersion = null) {
    const query = expectedVersion !== null && expectedVersion !== undefined ? `?expectedVersion=${expectedVersion}` : '';
    const response = await apiClient.delete(`/workshop/job-cards/${jobCardId}/services/${itemId}${query}`);
    return response.data;
  },
};
