import apiClient from '../../../../services/api';

export const supplierPaymentApi = {
  async listPayments({
    search = '',
    supplierId = '',
    status = '',
    paymentMethod = '',
    dateFrom = '',
    dateTo = '',
    page = 0,
    size = 10,
    sort = 'paymentDate,desc',
  } = {}) {
    const params = new URLSearchParams();
    if (search && search.trim()) params.append('search', search.trim());
    if (supplierId) params.append('supplierId', supplierId);
    if (status) params.append('status', status);
    if (paymentMethod) params.append('paymentMethod', paymentMethod);
    if (dateFrom) params.append('dateFrom', dateFrom);
    if (dateTo) params.append('dateTo', dateTo);
    params.append('page', page);
    params.append('size', size);
    if (sort) params.append('sort', sort);

    const response = await apiClient.get(`/inventory/supplier-payments?${params.toString()}`);
    return response.data?.data;
  },

  async getPaymentById(id) {
    const response = await apiClient.get(`/inventory/supplier-payments/${id}`);
    return response.data?.data;
  },

  async listPaymentsForGrn(grnId) {
    const response = await apiClient.get(`/inventory/grns/${grnId}/payments`);
    return response.data?.data || [];
  },

  async recordPayment(grnId, payload) {
    const response = await apiClient.post(`/inventory/grns/${grnId}/payments`, payload);
    return response.data;
  },

  async reversePayment(paymentId, reversalReason, expectedVersion = null) {
    const response = await apiClient.post(`/inventory/supplier-payments/${paymentId}/reverse`, {
      reversalReason,
      expectedVersion,
    });
    return response.data;
  },

  async getSupplierPayableSummary(supplierId) {
    const response = await apiClient.get(`/inventory/suppliers/${supplierId}/payable-summary`);
    return response.data?.data;
  },
};
