package com.autocare.masterdata.service.repository;

import com.autocare.masterdata.service.entity.WorkshopService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface ServiceRepository extends JpaRepository<WorkshopService, Long>, JpaSpecificationExecutor<WorkshopService> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    Optional<WorkshopService> findByCodeIgnoreCase(String code);
}
