package com.autocare.customer.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class CustomerStatusConverter implements AttributeConverter<CustomerStatus, String> {

    @Override
    public String convertToDatabaseColumn(CustomerStatus attribute) {
        return attribute != null ? attribute.getValue() : null;
    }

    @Override
    public CustomerStatus convertToEntityAttribute(String dbData) {
        return dbData != null ? CustomerStatus.fromString(dbData) : null;
    }
}
