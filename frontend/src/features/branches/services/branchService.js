import apiClient from '../../../services/api';

export const branchService = {
  /**
   * Fetches accessible active branches for the authenticated user
   */
  async getAccessibleBranches() {
    const response = await apiClient.get('/branches/accessible');
    return response.data?.data || [];
  },

  /**
   * Fetches the currently active branch in session
   */
  async getActiveBranch() {
    const response = await apiClient.get('/branches/active');
    return response.data?.data;
  },

  /**
   * Switches active branch in session
   */
  async switchBranch(branchId) {
    const response = await apiClient.post('/branches/switch', { branchId });
    return response.data?.data;
  },
};
