package com.autocare.masterdata.service.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * JPA converter storing ServiceStatus as lowercase strings ('active', 'inactive').
 */
@Converter(autoApply = true)
public class ServiceStatusConverter implements AttributeConverter<ServiceStatus, String> {

    @Override
    public String convertToDatabaseColumn(ServiceStatus attribute) {
        return attribute != null ? attribute.getValue() : null;
    }

    @Override
    public ServiceStatus convertToEntityAttribute(String dbData) {
        return dbData != null ? ServiceStatus.fromString(dbData) : null;
    }
}
