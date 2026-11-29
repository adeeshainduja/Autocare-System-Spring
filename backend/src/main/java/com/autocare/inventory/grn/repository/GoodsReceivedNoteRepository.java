package com.autocare.inventory.grn.repository;

import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

public interface GoodsReceivedNoteRepository extends JpaRepository<GoodsReceivedNote, Long> {

    boolean existsByGrnNumber(String grnNumber);

    @Query("""
            SELECT MAX(g.grnNumber)
            FROM GoodsReceivedNote g
            WHERE g.grnNumber LIKE CONCAT(:prefix, '%')
            """)
    Optional<String> findMaxGrnNumberByPrefix(@Param("prefix") String prefix);

    @Query("""
            SELECT DISTINCT g FROM GoodsReceivedNote g
            JOIN FETCH g.branch b
            JOIN FETCH g.supplier s
            LEFT JOIN FETCH g.createdBy cb
            LEFT JOIN FETCH g.postedBy pb
            LEFT JOIN FETCH g.items i
            LEFT JOIN FETCH i.product p
            LEFT JOIN FETCH p.uom u
            WHERE g.id = :id
            """)
    Optional<GoodsReceivedNote> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT DISTINCT g FROM GoodsReceivedNote g
            JOIN FETCH g.branch b
            JOIN FETCH g.supplier s
            LEFT JOIN FETCH g.createdBy cb
            LEFT JOIN FETCH g.postedBy pb
            LEFT JOIN FETCH g.items i
            LEFT JOIN FETCH i.product p
            LEFT JOIN FETCH p.uom u
            WHERE g.id = :id
            """)
    Optional<GoodsReceivedNote> findByIdWithDetailsForUpdate(@Param("id") Long id);

    @Query(
            value = """
                    SELECT g FROM GoodsReceivedNote g
                    JOIN FETCH g.branch b
                    JOIN FETCH g.supplier s
                    LEFT JOIN FETCH g.createdBy cb
                    WHERE g.branch.id = :branchId
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(g.grnNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(g.supplierInvoiceNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(s.name) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:supplierId IS NULL OR g.supplier.id = :supplierId)
                      AND (:status IS NULL OR :status = '' OR LOWER(g.status) = LOWER(:status))
                      AND (:dateFrom IS NULL OR g.receivedDate >= :dateFrom)
                      AND (:dateTo IS NULL OR g.receivedDate <= :dateTo)
                    """,
            countQuery = """
                    SELECT COUNT(g) FROM GoodsReceivedNote g
                    JOIN g.supplier s
                    WHERE g.branch.id = :branchId
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(g.grnNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(g.supplierInvoiceNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(s.name) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:supplierId IS NULL OR g.supplier.id = :supplierId)
                      AND (:status IS NULL OR :status = '' OR LOWER(g.status) = LOWER(:status))
                      AND (:dateFrom IS NULL OR g.receivedDate >= :dateFrom)
                      AND (:dateTo IS NULL OR g.receivedDate <= :dateTo)
                    """
    )
    Page<GoodsReceivedNote> findFilteredByBranch(
            @Param("branchId") Long branchId,
            @Param("search") String search,
            @Param("supplierId") Long supplierId,
            @Param("status") String status,
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo,
            Pageable pageable
    );

    long countByBranchId(Long branchId);

    long countByBranchIdAndStatusIgnoreCase(Long branchId, String status);

    @Query("SELECT COALESCE(SUM(g.totalAmount), 0) FROM GoodsReceivedNote g WHERE g.branch.id = :branchId AND LOWER(g.status) = LOWER(:status)")
    BigDecimal sumTotalAmountByBranchIdAndStatus(@Param("branchId") Long branchId, @Param("status") String status);
}
