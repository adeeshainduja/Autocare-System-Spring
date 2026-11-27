package com.autocare.customer.entity;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
public class StringToCustomerTypeConverter implements Converter<String, CustomerType> {

    @Override
    public CustomerType convert(String source) {
        return CustomerType.fromString(source);
    }
}
