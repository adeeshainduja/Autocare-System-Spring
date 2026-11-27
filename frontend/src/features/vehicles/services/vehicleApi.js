import apiClient from '../../../services/api';

export const vehicleApi = {
  /**
   * Fetches paginated vehicles with optional search and filters.
   */
  async listVehicles({
    search = '',
    customerId = '',
    vehicleTypeId = '',
    page = 0,
    size = 15,
    sort = 'id,desc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (customerId) params.append('customerId', customerId);
    if (vehicleTypeId) params.append('vehicleTypeId', vehicleTypeId);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/vehicles?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches a single vehicle by ID.
   */
  async getVehicleById(id) {
    const response = await apiClient.get(`/vehicles/${id}`);
    return response.data?.data;
  },

  /**
   * Searches for a vehicle by registration number (normalized server-side).
   */
  async searchByNumber(number) {
    const params = new URLSearchParams({ number: number.trim() });
    const response = await apiClient.get(`/vehicles/search?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Registers a new vehicle under an existing customer.
   */
  async createVehicle(payload) {
    const response = await apiClient.post('/vehicles', payload);
    return response.data;
  },

  /**
   * Updates permitted vehicle information (excludes customer reassignment).
   */
  async updateVehicle(id, payload) {
    const response = await apiClient.put(`/vehicles/${id}`, payload);
    return response.data;
  },

  /**
   * Transfers ownership of a vehicle to a target company customer (Admin only).
   */
  async transferOwnership(id, payload) {
    const response = await apiClient.post(`/vehicles/${id}/transfer`, payload);
    return response.data;
  },

  /**
   * Fetches paginated immutable ownership transfer history for a vehicle (Admin only).
   */
  async getOwnershipHistory(id, { page = 0, size = 10 } = {}) {
    const params = new URLSearchParams({ page, size });
    const response = await apiClient.get(`/vehicles/${id}/ownership-history?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches vehicle types from master data.
   */
  async getVehicleTypes(activeOnly = true) {
    const response = await apiClient.get(`/master-data/vehicle-types?activeOnly=${activeOnly}`);
    return response.data?.data || [];
  },
};
