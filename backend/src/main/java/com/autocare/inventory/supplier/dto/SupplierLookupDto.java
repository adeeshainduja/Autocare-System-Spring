package com.autocare.inventory.supplier.dto;

import com.autocare.inventory.supplier.entity.Supplier;

public record SupplierLookupDto(
        Long id,
        String name,
        String registrationNumber
) {
    public static SupplierLookupDto fromEntity(Supplier entity) {
        return new SupplierLookupDto(entity.getId(), entity.getName(), entity.getRegistrationNumber());
    }
}
