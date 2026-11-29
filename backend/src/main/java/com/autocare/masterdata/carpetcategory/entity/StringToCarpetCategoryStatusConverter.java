package com.autocare.masterdata.carpetcategory.entity;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
public class StringToCarpetCategoryStatusConverter implements Converter<String, CarpetCategoryStatus> {

    @Override
    public CarpetCategoryStatus convert(String source) {
        if (source == null || source.isBlank()) {
            return null;
        }
        return CarpetCategoryStatus.fromString(source.trim());
    }
}
