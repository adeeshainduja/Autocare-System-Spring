package com.autocare.company.repository;

import com.autocare.company.entity.CustomerCreditAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerCreditAccountRepository extends JpaRepository<CustomerCreditAccount, Long> {

    Optional<CustomerCreditAccount> findByCustomerId(Long customerId);

    boolean existsByCustomerId(Long customerId);

    List<CustomerCreditAccount> findByCustomerIdIn(List<Long> customerIds);
}
