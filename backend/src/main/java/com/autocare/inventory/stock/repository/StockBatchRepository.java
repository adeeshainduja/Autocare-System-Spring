package com.autocare.inventory.stock.repository;

import com.autocare.inventory.stock.entity.StockBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface StockBatchRepository extends JpaRepository<StockBatch, Long> {

    boolean existsByBatchNumber(String batchNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM StockBatch b WHERE b.id = :id")
    Optional<StockBatch> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT b FROM StockBatch b
            WHERE b.branch.id = :branchId
              AND b.product.id = :productId
              AND b.status = 'active'
              AND b.remainingQuantity > 0
            ORDER BY b.purchaseDate ASC, b.id ASC
            """)
    List<StockBatch> findEligibleFifoBatchesForUpdate(
            @Param("branchId") Long branchId,
            @Param("productId") Long productId
    );

    @Query("""
            SELECT COALESCE(SUM(b.remainingQuantity), 0)
            FROM StockBatch b
            WHERE b.branch.id = :branchId
              AND b.product.id = :productId
              AND b.status = 'active'
              AND b.remainingQuantity > 0
            """)
    BigDecimal sumAvailableQuantityByBranchAndProduct(
            @Param("branchId") Long branchId,
            @Param("productId") Long productId
    );

    @Query("""
            SELECT b FROM StockBatch b
            JOIN FETCH b.branch br
            JOIN FETCH b.product p
            JOIN FETCH p.uom u
            JOIN FETCH b.supplier s
            JOIN FETCH b.grn g
            WHERE b.branch.id = :branchId
              AND b.product.id = :productId
            ORDER BY b.purchaseDate DESC, b.id DESC
            """)
    List<StockBatch> findByBranchIdAndProductIdWithDetails(
            @Param("branchId") Long branchId,
            @Param("productId") Long productId
    );

    @Query("""
            SELECT b FROM StockBatch b
            JOIN FETCH b.branch br
            JOIN FETCH b.product p
            JOIN FETCH p.uom u
            JOIN FETCH b.supplier s
            JOIN FETCH b.grn g
            WHERE b.grn.id = :grnId
            ORDER BY b.id ASC
            """)
    List<StockBatch> findByGrnIdWithDetails(@Param("grnId") Long grnId);

    @Query(
            value = """
                    SELECT b FROM StockBatch b
                    JOIN FETCH b.branch br
                    JOIN FETCH b.product p
                    JOIN FETCH p.uom u
                    JOIN FETCH b.supplier s
                    JOIN FETCH b.grn g
                    WHERE b.branch.id = :branchId
                      AND (:productId IS NULL OR b.product.id = :productId)
                      AND (:status IS NULL OR :status = '' OR LOWER(b.status) = LOWER(:status))
                    """,
            countQuery = """
                    SELECT COUNT(b) FROM StockBatch b
                    WHERE b.branch.id = :branchId
                      AND (:productId IS NULL OR b.product.id = :productId)
                      AND (:status IS NULL OR :status = '' OR LOWER(b.status) = LOWER(:status))
                    """
    )
    Page<StockBatch> findByBranchFiltered(
            @Param("branchId") Long branchId,
            @Param("productId") Long productId,
            @Param("status") String status,
            Pageable pageable
    );
}
