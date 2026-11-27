package com.autocare.customer.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class CustomerTypeConverter implements AttributeConverter<CustomerType, String> {

    @Override
    public String convertToDatabaseColumn(CustomerType attribute) {
        return attribute != null ? attribute.getValue() : null;
    }

    @Override
    public CustomerType convertToEntityAttribute(String dbData) {
        return dbData != null ? CustomerType.fromString(dbData) : null;
    }
}
