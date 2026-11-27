import apiClient from '../../../services/api';

export const userService = {
  /**
   * Fetches paginated users with optional search and filters
   */
  async listUsers({ search = '', role = '', status = '', page = 0, size = 10 } = {}) {
    const params = new URLSearchParams();
    if (search) params.append('search', search);
    if (role) params.append('role', role);
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);

    const response = await apiClient.get(`/admin/users?${params.toString()}`);
    return response.data?.data;
  },

  /**
   * Fetches user by ID
   */
  async getUserById(id) {
    const response = await apiClient.get(`/admin/users/${id}`);
    return response.data?.data;
  },

  /**
   * Creates a new staff or admin account
   */
  async createUser(userData) {
    const response = await apiClient.post('/admin/users', userData);
    return response.data?.data;
  },

  /**
   * Updates an existing user account
   */
  async updateUser(id, userData) {
    const response = await apiClient.put(`/admin/users/${id}`, userData);
    return response.data?.data;
  },

  /**
   * Toggles active/inactive status for a user
   */
  async toggleStatus(id) {
    const response = await apiClient.patch(`/admin/users/${id}/toggle-status`);
    return response.data?.data;
  },
};
