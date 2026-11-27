package com.autocare.company.mapper;

import com.autocare.company.dto.CompanyDto;
import com.autocare.company.dto.CreditAccountDto;
import com.autocare.company.entity.CustomerCreditAccount;
import com.autocare.company.entity.PaymentTerms;
import com.autocare.customer.entity.Customer;
import org.springframework.stereotype.Component;

/**
 * Maps between Company Customer / CustomerCreditAccount entities and API DTOs.
 */
@Component
public class CompanyMapper {

    public CreditAccountDto toCreditAccountDto(CustomerCreditAccount account) {
        if (account == null) {
            return null;
        }
        int days = account.getPaymentTermsDays() != null ? account.getPaymentTermsDays() : 30;
        return new CreditAccountDto(
                account.getId(),
                account.getCustomer() != null ? account.getCustomer().getId() : null,
                account.getCreditLimit(),
                days,
                PaymentTerms.fromDays(days),
                PaymentTerms.formatLabel(days),
                account.getOpeningBalance(),
                account.getStatus(),
                account.getNotes(),
                account.getCreatedBy() != null ? account.getCreatedBy().getId() : null,
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }

    public CompanyDto toCompanyDto(
            Customer customer,
            long vehicleCount,
            CustomerCreditAccount creditAccount
    ) {
        if (customer == null) {
            return null;
        }
        return new CompanyDto(
                customer.getId(),
                customer.getCompanyName(),
                customer.getRegistrationNumber(),
                customer.getTaxNumber(),
                customer.getCustomerName(),
                customer.getPhone(),
                customer.getEmail(),
                customer.getAddress(),
                customer.getNotes(),
                customer.getStatus(),
                vehicleCount,
                toCreditAccountDto(creditAccount),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }
}
