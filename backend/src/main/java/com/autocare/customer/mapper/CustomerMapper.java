package com.autocare.customer.mapper;

import com.autocare.customer.dto.CreateCustomerRequest;
import com.autocare.customer.dto.CustomerDto;
import com.autocare.customer.dto.UpdateCustomerRequest;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import org.springframework.stereotype.Component;

/**
 * Maps between Customer JPA entities and API DTOs.
 */
@Component
public class CustomerMapper {

    public CustomerDto toDto(Customer entity, long vehicleCount) {
        if (entity == null) {
            return null;
        }
        return new CustomerDto(
                entity.getId(),
                entity.getCustomerName(),
                entity.getPhone(),
                entity.getEmail(),
                entity.getCustomerType(),
                entity.getCompanyName(),
                entity.getRegistrationNumber(),
                entity.getTaxNumber(),
                entity.getAddress(),
                entity.getNotes(),
                entity.isSmsConsent(),
                entity.getStatus(),
                vehicleCount,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public Customer toEntity(CreateCustomerRequest request) {
        CustomerType type = request.customerType() != null ? request.customerType() : CustomerType.INDIVIDUAL;
        Customer customer = new Customer();
        customer.setCustomerName(request.customerName().trim());
        customer.setPhone(request.phone().trim());
        customer.setEmail(normalizeOptionalText(request.email()));
        customer.setCustomerType(type);
        customer.setCompanyName(type == CustomerType.COMPANY ? normalizeOptionalText(request.companyName()) : null);
        customer.setRegistrationNumber(type == CustomerType.COMPANY ? normalizeOptionalText(request.registrationNumber()) : null);
        customer.setTaxNumber(type == CustomerType.COMPANY ? normalizeOptionalText(request.taxNumber()) : null);
        customer.setAddress(normalizeOptionalText(request.address()));
        customer.setNotes(normalizeOptionalText(request.notes()));
        customer.setSmsConsent(request.smsConsent() != null ? request.smsConsent() : true);
        customer.setStatus(request.status() != null ? request.status() : CustomerStatus.ACTIVE);
        return customer;
    }

    public void updateEntity(Customer customer, UpdateCustomerRequest request) {
        CustomerType type = request.customerType() != null ? request.customerType() : customer.getCustomerType();
        customer.setCustomerName(request.customerName().trim());
        customer.setPhone(request.phone().trim());
        customer.setEmail(normalizeOptionalText(request.email()));
        customer.setCustomerType(type);
        customer.setCompanyName(type == CustomerType.COMPANY ? normalizeOptionalText(request.companyName()) : null);
        customer.setRegistrationNumber(type == CustomerType.COMPANY ? normalizeOptionalText(request.registrationNumber()) : null);
        customer.setTaxNumber(type == CustomerType.COMPANY ? normalizeOptionalText(request.taxNumber()) : null);
        customer.setAddress(normalizeOptionalText(request.address()));
        customer.setNotes(normalizeOptionalText(request.notes()));
        if (request.smsConsent() != null) {
            customer.setSmsConsent(request.smsConsent());
        }
    }

    private String normalizeOptionalText(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
