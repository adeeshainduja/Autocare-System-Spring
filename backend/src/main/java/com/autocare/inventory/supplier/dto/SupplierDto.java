package com.autocare.inventory.supplier.dto;

import com.autocare.inventory.supplier.entity.Supplier;

import java.time.Instant;

public record SupplierDto(
        Long id,
        String name,
        String registrationNumber,
        String address,
        String mobile,
        String fax,
        String officePhone,
        boolean isActive,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
    public static SupplierDto fromEntity(Supplier entity) {
        if (entity == null) {
            return null;
        }
        return new SupplierDto(
                entity.getId(),
                entity.getName(),
                entity.getRegistrationNumber(),
                entity.getAddress(),
                entity.getMobile(),
                entity.getFax(),
                entity.getOfficePhone(),
                entity.isActive(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
