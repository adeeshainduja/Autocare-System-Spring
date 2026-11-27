package com.autocare.customer.repository;

import com.autocare.customer.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {

    Optional<Customer> findFirstByPhone(String phone);

    Optional<Customer> findFirstByPhoneAndIdNot(String phone, Long id);

    @Query("""
            SELECT c FROM Customer c
            WHERE c.customerType = com.autocare.customer.entity.CustomerType.COMPANY
              AND (LOWER(c.companyName) = LOWER(:companyName)
                   OR (:regNumber IS NOT NULL AND LOWER(c.registrationNumber) = LOWER(:regNumber)))
            """)
    Optional<Customer> findFirstDuplicateCompany(
            @Param("companyName") String companyName,
            @Param("regNumber") String regNumber
    );

    @Query("""
            SELECT c FROM Customer c
            WHERE c.customerType = com.autocare.customer.entity.CustomerType.COMPANY
              AND c.id <> :excludeId
              AND (LOWER(c.companyName) = LOWER(:companyName)
                   OR (:regNumber IS NOT NULL AND LOWER(c.registrationNumber) = LOWER(:regNumber)))
            """)
    Optional<Customer> findFirstDuplicateCompanyExcludingId(
            @Param("companyName") String companyName,
            @Param("regNumber") String regNumber,
            @Param("excludeId") Long excludeId
    );
}
