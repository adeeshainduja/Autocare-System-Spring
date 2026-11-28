package com.autocare.masterdata.carpetcategory.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class CarpetCategoryStatusConverter implements AttributeConverter<CarpetCategoryStatus, String> {

    @Override
    public String convertToDatabaseColumn(CarpetCategoryStatus attribute) {
        return attribute != null ? attribute.getValue() : CarpetCategoryStatus.ACTIVE.getValue();
    }

    @Override
    public CarpetCategoryStatus convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return CarpetCategoryStatus.ACTIVE;
        }
        return CarpetCategoryStatus.fromString(dbData);
    }
}
