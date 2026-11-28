package com.autocare.inventory.stock.repository;

import com.autocare.inventory.stock.entity.StockMovement;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM StockMovement m WHERE m.id = :id")
    Optional<StockMovement> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COALESCE(SUM(m.quantity), 0)
            FROM StockMovement m
            WHERE m.reversedMovement.id = :issueMovementId
            """)
    BigDecimal sumReversedQuantityForIssueMovement(@Param("issueMovementId") Long issueMovementId);

    long countByReferenceTypeAndReferenceIdAndMovementType(String referenceType, Long referenceId, String movementType);

    @Query(
            value = """
                    SELECT m FROM StockMovement m
                    JOIN FETCH m.branch br
                    JOIN FETCH m.product p
                    JOIN FETCH p.uom u
                    LEFT JOIN FETCH m.stockBatch b
                    LEFT JOIN FETCH m.createdBy cb
                    WHERE m.branch.id = :branchId
                      AND (:productId IS NULL OR m.product.id = :productId)
                      AND (:movementType IS NULL OR :movementType = '' OR LOWER(m.movementType) = LOWER(:movementType))
                    """,
            countQuery = """
                    SELECT COUNT(m) FROM StockMovement m
                    WHERE m.branch.id = :branchId
                      AND (:productId IS NULL OR m.product.id = :productId)
                      AND (:movementType IS NULL OR :movementType = '' OR LOWER(m.movementType) = LOWER(:movementType))
                    """
    )
    Page<StockMovement> findByBranchFiltered(
            @Param("branchId") Long branchId,
            @Param("productId") Long productId,
            @Param("movementType") String movementType,
            Pageable pageable
    );
}
