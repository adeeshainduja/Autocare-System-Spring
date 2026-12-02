package com.autocare.inventory.payment.dto;

import java.math.BigDecimal;
import java.util.List;

public record SupplierPayableSummaryDto(
        Long supplierId,
        String supplierName,
        Long branchId,
        String branchCode,
        String branchName,
        BigDecimal confirmedGrnsTotal,
        BigDecimal totalPaid,
        BigDecimal outstandingBalance,
        long confirmedGrnCount,
        List<SupplierPaymentDto> recentPayments
) {
}
