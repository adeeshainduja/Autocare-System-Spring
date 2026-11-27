import apiClient from '../../../services/api';

export const authService = {
  /**
   * Initializes or fetches CSRF token from backend
   */
  async getCsrfToken() {
    const response = await apiClient.get('/auth/csrf');
    return response.data;
  },

  /**
   * Performs login request
   */
  async login(email, password) {
    // Ensure CSRF cookie is populated before submitting login
    try {
      await this.getCsrfToken();
    } catch (e) {
      // Ignore if CSRF init fails on first attempt
    }

    const response = await apiClient.post('/auth/login', {
      email: email.trim(),
      password,
    });
    return response.data?.data;
  },

  /**
   * Performs logout request
   */
  async logout() {
    const response = await apiClient.post('/auth/logout');
    return response.data;
  },

  /**
   * Fetches currently authenticated user and active branch
   */
  async getCurrentUser() {
    const response = await apiClient.get('/auth/me');
    return response.data?.data;
  },
};
