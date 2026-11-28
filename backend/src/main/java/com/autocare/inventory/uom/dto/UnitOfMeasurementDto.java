package com.autocare.inventory.uom.dto;

import com.autocare.inventory.uom.entity.UnitOfMeasurement;

public record UnitOfMeasurementDto(
        Long id,
        String name,
        String code,
        boolean isActive
) {
    public static UnitOfMeasurementDto fromEntity(UnitOfMeasurement entity) {
        if (entity == null) {
            return null;
        }
        return new UnitOfMeasurementDto(entity.getId(), entity.getName(), entity.getCode(), entity.isActive());
    }
}
