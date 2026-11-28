package com.autocare.masterdata.vehicletype.entity;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Allows case-insensitive query parameter binding for VehicleTypeStatus (e.g., ?status=active).
 */
@Component
public class StringToVehicleTypeStatusConverter implements Converter<String, VehicleTypeStatus> {

    @Override
    public VehicleTypeStatus convert(String source) {
        if (source == null || source.isBlank()) {
            return null;
        }
        return VehicleTypeStatus.fromString(source.trim());
    }
}
