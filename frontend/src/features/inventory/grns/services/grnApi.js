import apiClient from '../../../../services/api';

export const grnApi = {
  async listGrns({
    search = '',
    supplierId = '',
    status = '',
    dateFrom = '',
    dateTo = '',
    page = 0,
    size = 10,
    sort = 'receivedDate,desc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (supplierId) params.append('supplierId', supplierId);
    if (status) params.append('status', status);
    if (dateFrom) params.append('dateFrom', dateFrom);
    if (dateTo) params.append('dateTo', dateTo);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/inventory/grns?${params.toString()}`);
    return response.data?.data;
  },

  async getGrnById(id) {
    const response = await apiClient.get(`/inventory/grns/${id}`);
    return response.data?.data;
  },

  async createDraftGrn(payload) {
    const response = await apiClient.post('/inventory/grns', payload);
    return response.data;
  },

  async uploadAttachment(id, file) {
    const formData = new FormData();
    formData.append('file', file);
    const response = await apiClient.post(`/inventory/grns/${id}/attachment`, formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return response.data;
  },

  async fetchAttachmentBlob(id) {
    const response = await apiClient.get(`/inventory/grns/${id}/attachment`, {
      responseType: 'blob',
    });
    return {
      blob: response.data,
      contentType: response.headers['content-type'] || 'application/octet-stream',
      contentDisposition: response.headers['content-disposition'] || '',
    };
  },

  async confirmGrn(id) {
    const response = await apiClient.patch(`/inventory/grns/${id}/confirm`);
    return response.data;
  },

  async getStockAvailability(productId) {
    const response = await apiClient.get(`/inventory/stock/availability?productId=${productId}`);
    return response.data?.data;
  },

  async listStockBatches({ productId = '', status = '', page = 0, size = 10 } = {}) {
    const params = new URLSearchParams();
    if (productId) params.append('productId', productId);
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);
    const response = await apiClient.get(`/inventory/stock/batches?${params.toString()}`);
    return response.data?.data;
  },

  async deleteDraftGrn(id) {
    const response = await apiClient.delete(`/inventory/grns/${id}`);
    return response.data;
  },
};
