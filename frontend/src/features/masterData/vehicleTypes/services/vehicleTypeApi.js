import apiClient from '../../../../services/api';

export const vehicleTypeApi = {
  /**
   * Fetches paginated Vehicle Types for Master Data Administration.
   */
  async listVehicleTypesPaged({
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

    const response = await apiClient.get(`/master-data/vehicle-types/manage?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches a single Vehicle Type by ID.
   */
  async getVehicleTypeById(id) {
    const response = await apiClient.get(`/master-data/vehicle-types/${id}`);
    return response.data?.data;
  },

  /**
   * Creates a new Vehicle Type (Admin only).
   */
  async createVehicleType(payload) {
    const response = await apiClient.post('/master-data/vehicle-types', payload);
    return response.data;
  },

  /**
   * Updates an existing Vehicle Type (Admin only).
   */
  async updateVehicleType(id, payload) {
    const response = await apiClient.put(`/master-data/vehicle-types/${id}`, payload);
    return response.data;
  },

  /**
   * Activates or deactivates a Vehicle Type (Admin only).
   */
  async updateVehicleTypeStatus(id, status) {
    const response = await apiClient.patch(`/master-data/vehicle-types/${id}/status`, { status });
    return response.data;
  },

  /**
   * Uploads or replaces an optional Vehicle Type image (Admin only, multipart/form-data).
   */
  async uploadVehicleTypeImage(id, file) {
    const formData = new FormData();
    formData.append('image', file);
    const response = await apiClient.post(`/master-data/vehicle-types/${id}/image`, formData);
    return response.data;
  },

  /**
   * Returns the authenticated same-origin image URL for a Vehicle Type.
   */
  getVehicleTypeImageUrl(id, cacheBust = '') {
    return `/api/v1/master-data/vehicle-types/${id}/image${cacheBust ? `?v=${cacheBust}` : ''}`;
  },

  /**
   * Fetches shared Carpet Categories for selection dropdowns.
   */
  async listCarpetCategories(activeOnly = true) {
    const response = await apiClient.get(`/master-data/carpet-categories?activeOnly=${activeOnly}`);
    return response.data?.data || [];
  },

  /**
   * Creates a new shared Carpet Category (Admin only).
   */
  async createCarpetCategory(name) {
    const response = await apiClient.post('/master-data/carpet-categories', { name });
    return response.data;
  },

  /**
   * Fetches a Vehicle Type's current carpet settings and assigned categories (Admin only).
   */
  async getVehicleTypeCarpetSettings(id) {
    const response = await apiClient.get(`/master-data/vehicle-types/${id}/carpet-settings`);
    return response.data?.data;
  },

  /**
   * Updates a Vehicle Type's carpet tracking flag and category associations atomically (Admin only).
   */
  async updateVehicleTypeCarpetSettings(id, payload) {
    const response = await apiClient.put(`/master-data/vehicle-types/${id}/carpet-settings`, payload);
    return response.data;
  },
};
