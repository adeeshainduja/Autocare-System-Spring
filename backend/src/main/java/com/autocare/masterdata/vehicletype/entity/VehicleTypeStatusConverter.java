package com.autocare.masterdata.vehicletype.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class VehicleTypeStatusConverter implements AttributeConverter<VehicleTypeStatus, String> {

    @Override
    public String convertToDatabaseColumn(VehicleTypeStatus attribute) {
        return attribute != null ? attribute.getValue() : null;
    }

    @Override
    public VehicleTypeStatus convertToEntityAttribute(String dbData) {
        return dbData != null ? VehicleTypeStatus.fromString(dbData) : null;
    }
}
