package com.autocare.masterdata.service.entity;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Spring MVC query/path parameter converter allowing both 'active'/'inactive' and 'ACTIVE'/'INACTIVE'.
 */
@Component
public class StringToServiceStatusConverter implements Converter<String, ServiceStatus> {

    @Override
    public ServiceStatus convert(String source) {
        return ServiceStatus.fromString(source);
    }
}
