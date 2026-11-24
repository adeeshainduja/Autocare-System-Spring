import axios from 'axios';

/**
 * Enterprise Axios client configured for secure Spring Boot communication.
 * - withCredentials: true ensures session cookies are transmitted.
 * - xsrfCookieName & xsrfHeaderName handle CSRF token handshakes automatically.
 */
const apiClient = axios.create({
  baseURL: '/api/v1',
  withCredentials: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
  headers: {
    'Accept': 'application/json',
    'Content-Type': 'application/json',
    'X-Requested-With': 'XMLHttpRequest',
  },
  timeout: 10000,
});

/**
 * Health check service API.
 * Calls public endpoint GET /api/v1/health
 */
export const healthService = {
  async getHealth() {
    const response = await apiClient.get('/health');
    return response.data;
  },
};

export default apiClient;
