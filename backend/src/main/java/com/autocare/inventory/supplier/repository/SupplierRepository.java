package com.autocare.inventory.supplier.repository;

import com.autocare.inventory.supplier.entity.Supplier;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface SupplierRepository extends JpaRepository<Supplier, Long>, JpaSpecificationExecutor<Supplier> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<Supplier> findByActiveTrueOrderByNameAsc(Pageable pageable);

    List<Supplier> findAllByOrderByNameAsc(Pageable pageable);
}
