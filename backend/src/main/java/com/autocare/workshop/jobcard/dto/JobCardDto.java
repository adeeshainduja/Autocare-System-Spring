package com.autocare.workshop.jobcard.dto;

import com.autocare.workshop.jobcard.entity.JobCard;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record JobCardDto(
        Long id,
        String jobNumber,
        Long branchId,
        String branchCode,
        String branchName,
        LocalDate jobDate,
        Long customerId,
        String customerName,
        String customerType,
        String customerPhone,
        Long vehicleId,
        String vehicleNumber,
        String vehicleBrand,
        String vehicleModel,
        Long vehicleTypeId,
        String vehicleTypeName,
        boolean carpetsEnabled,
        Integer currentMileage,
        Integer nextServiceMileage,
        String status,
        Long assignedToId,
        String assignedToName,
        String driverName,
        String driverMobile,
        BigDecimal serviceTotal,
        BigDecimal productTotal,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal grandTotal,
        String customerNotes,
        String serviceNotes,
        String cancellationReason,
        Long cancelledById,
        String cancelledByName,
        Instant cancelledAt,
        Instant startedAt,
        Instant completedAt,
        Instant deliveredAt,
        Long createdById,
        String createdByName,
        Long completedById,
        String completedByName,
        Long version,
        Instant createdAt,
        Instant updatedAt,
        List<JobCardCarpetDto> carpets,
        List<JobCardServiceItemDto> services
) {
    public static JobCardDto fromSummaryEntity(JobCard j) {
        return fromEntity(j, false);
    }

    public static JobCardDto fromDetailEntity(JobCard j) {
        return fromEntity(j, true);
    }

    private static JobCardDto fromEntity(JobCard j, boolean includeDetails) {
        List<JobCardCarpetDto> carpetDtos = includeDetails && j.getCarpets() != null
                ? j.getCarpets().stream().map(JobCardCarpetDto::fromEntity).toList()
                : List.of();
        List<JobCardServiceItemDto> serviceDtos = includeDetails && j.getServices() != null
                ? j.getServices().stream().map(JobCardServiceItemDto::fromEntity).toList()
                : List.of();

        return new JobCardDto(
                j.getId(),
                j.getJobNumber(),
                j.getBranch() != null ? j.getBranch().getId() : null,
                j.getBranch() != null ? j.getBranch().getBranchCode() : null,
                j.getBranch() != null ? j.getBranch().getBranchName() : null,
                j.getJobDate(),
                j.getCustomer() != null ? j.getCustomer().getId() : null,
                j.getCustomer() != null ? j.getCustomer().getCustomerName() : null,
                j.getCustomer() != null && j.getCustomer().getCustomerType() != null
                        ? j.getCustomer().getCustomerType().name().toLowerCase()
                        : null,
                j.getCustomer() != null ? j.getCustomer().getPhone() : null,
                j.getVehicle() != null ? j.getVehicle().getId() : null,
                j.getVehicle() != null ? j.getVehicle().getVehicleNumber() : null,
                j.getVehicle() != null ? j.getVehicle().getBrand() : null,
                j.getVehicle() != null ? j.getVehicle().getModel() : null,
                j.getVehicleType() != null ? j.getVehicleType().getId() : null,
                j.getVehicleType() != null ? j.getVehicleType().getName() : null,
                j.getVehicleType() != null && j.getVehicleType().isEnableCarpets(),
                j.getCurrentMileage(),
                j.getNextServiceMileage(),
                j.getStatus(),
                j.getAssignedTo() != null ? j.getAssignedTo().getId() : null,
                j.getAssignedTo() != null ? j.getAssignedTo().getName() : null,
                j.getDriverName(),
                j.getDriverMobile(),
                j.getServiceTotal(),
                j.getProductTotal(),
                j.getDiscountAmount(),
                j.getTaxAmount(),
                j.getGrandTotal(),
                j.getCustomerNotes(),
                j.getServiceNotes(),
                j.getCancellationReason(),
                j.getCancelledBy() != null ? j.getCancelledBy().getId() : null,
                j.getCancelledBy() != null ? j.getCancelledBy().getName() : null,
                j.getCancelledAt(),
                j.getStartedAt(),
                j.getCompletedAt(),
                j.getDeliveredAt(),
                j.getCreatedBy() != null ? j.getCreatedBy().getId() : null,
                j.getCreatedBy() != null ? j.getCreatedBy().getName() : null,
                j.getCompletedBy() != null ? j.getCompletedBy().getId() : null,
                j.getCompletedBy() != null ? j.getCompletedBy().getName() : null,
                j.getVersion(),
                j.getCreatedAt(),
                j.getUpdatedAt(),
                carpetDtos,
                serviceDtos
        );
    }
}
