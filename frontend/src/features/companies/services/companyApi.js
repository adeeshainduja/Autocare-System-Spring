import apiClient from '../../../services/api';

export const companyApi = {
  /**
   * Fetches paginated company customers with search and status filters.
   */
  async listCompanies({
    search = '',
    status = '',
    page = 0,
    size = 15,
    sort = 'companyName,asc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/companies?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches single company profile and its credit account summary.
   */
  async getCompanyById(id) {
    const response = await apiClient.get(`/companies/${id}`);
    return response.data?.data;
  },

  /**
   * Registers a new company customer and initializes its credit account atomically.
   */
  async createCompany(payload) {
    const response = await apiClient.post('/companies', payload);
    return response.data;
  },

  /**
   * Updates general company profile fields (credit limit excluded).
   */
  async updateCompany(id, payload) {
    const response = await apiClient.put(`/companies/${id}`, payload);
    return response.data;
  },

  /**
   * Initializes a default credit account for an existing company (Admin only).
   */
  async initializeCreditAccount(companyId) {
    const response = await apiClient.post(`/companies/${companyId}/credit-account`);
    return response.data;
  },

  /**
   * Updates credit limit, payment terms, and credit status (Admin only).
   */
  async updateCreditAccount(companyId, payload) {
    const response = await apiClient.patch(`/companies/${companyId}/credit-account`, payload);
    return response.data;
  },

  /**
   * Fetches paginated fleet vehicles belonging to a specific company.
   */
  async listCompanyVehicles(
    companyId,
    { search = '', vehicleTypeId = '', page = 0, size = 15, sort = 'vehicleNumber,asc' } = {}
  ) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (vehicleTypeId) params.append('vehicleTypeId', vehicleTypeId);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/companies/${companyId}/vehicles?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Registers a new vehicle under the given company.
   */
  async registerCompanyVehicle(companyId, payload) {
    const response = await apiClient.post(`/companies/${companyId}/vehicles`, payload);
    return response.data;
  },
};
