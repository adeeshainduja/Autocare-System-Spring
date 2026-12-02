import apiClient from '../../../../services/api';

export const stockReportApi = {
  async getStockReport({
    search = '',
    supplierId = '',
    lowStockOnly = false,
    page = 0,
    size = 10,
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (supplierId) params.append('supplierId', supplierId);
    if (lowStockOnly) params.append('lowStockOnly', 'true');
    params.append('page', page);
    params.append('size', size);

    const response = await apiClient.get(`/inventory/stock-report?${params.toString()}`);
    return response.data?.data;
  },

  async getProductBatches(productId) {
    const response = await apiClient.get(`/inventory/stock-report/${productId}/batches`);
    return response.data?.data || [];
  },

  async getProductPriceHistory(productId) {
    const response = await apiClient.get(`/inventory/stock-report/${productId}/price-history`);
    return response.data?.data;
  },

  async exportStockReportCsv({ search = '', supplierId = '', lowStockOnly = false } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (supplierId) params.append('supplierId', supplierId);
    if (lowStockOnly) params.append('lowStockOnly', 'true');

    const response = await apiClient.get(`/inventory/stock-report/export?${params.toString()}`, {
      responseType: 'blob',
    });
    return response.data;
  },
};
