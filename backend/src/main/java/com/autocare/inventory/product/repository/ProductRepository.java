package com.autocare.inventory.product.repository;

import com.autocare.inventory.product.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    @Query("""
            SELECT p FROM Product p
            JOIN FETCH p.uom
            LEFT JOIN FETCH p.preferredSupplier
            WHERE p.id = :id
            """)
    Optional<Product> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM Product p
            JOIN FETCH p.uom
            LEFT JOIN FETCH p.preferredSupplier
            WHERE p.id = :id
            """)
    Optional<Product> findByIdWithDetailsForUpdate(@Param("id") Long id);
}
