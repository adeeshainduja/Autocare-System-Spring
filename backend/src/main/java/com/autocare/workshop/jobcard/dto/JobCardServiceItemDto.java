package com.autocare.workshop.jobcard.dto;

import com.autocare.workshop.jobcard.entity.JobCardServiceItem;

import java.math.BigDecimal;
import java.time.Instant;

public record JobCardServiceItemDto(
        Long id,
        Long serviceId,
        String serviceCode,
        String serviceName,
        BigDecimal unitPrice,
        BigDecimal quantity,
        BigDecimal lineTotal,
        boolean priceCustom,
        boolean pricePending,
        String technicianName,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
    public static JobCardServiceItemDto fromEntity(JobCardServiceItem item) {
        return new JobCardServiceItemDto(
                item.getId(),
                item.getService() != null ? item.getService().getId() : null,
                item.getServiceCode(),
                item.getServiceName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal(),
                item.isPriceCustom(),
                item.isPricePending(),
                item.getTechnicianName(),
                item.getNotes(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
