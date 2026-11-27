package com.autocare.company.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class CreditAccountStatusConverter implements AttributeConverter<CreditAccountStatus, String> {

    @Override
    public String convertToDatabaseColumn(CreditAccountStatus attribute) {
        return attribute != null ? attribute.getValue() : null;
    }

    @Override
    public CreditAccountStatus convertToEntityAttribute(String dbData) {
        return dbData != null ? CreditAccountStatus.fromString(dbData) : null;
    }
}
