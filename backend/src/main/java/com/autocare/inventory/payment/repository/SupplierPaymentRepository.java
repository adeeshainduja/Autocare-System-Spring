package com.autocare.inventory.payment.repository;

import com.autocare.inventory.payment.entity.SupplierPayment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SupplierPaymentRepository extends JpaRepository<SupplierPayment, Long> {

    boolean existsByPaymentNumber(String paymentNumber);

    @Query("""
            SELECT MAX(p.paymentNumber)
            FROM SupplierPayment p
            WHERE p.paymentNumber LIKE CONCAT(:prefix, '%')
            """)
    Optional<String> findMaxPaymentNumberByPrefix(@Param("prefix") String prefix);

    @Query("SELECT p.grn.id FROM SupplierPayment p WHERE p.id = :id")
    Optional<Long> findGrnIdByPaymentId(@Param("id") Long id);

    @Query("""
            SELECT p.grn.id, COALESCE(SUM(p.amount), 0)
            FROM SupplierPayment p
            WHERE p.grn.id IN :grnIds
              AND LOWER(p.status) = 'completed'
            GROUP BY p.grn.id
            """)
    List<Object[]> sumCompletedAmountsByGrnIds(@Param("grnIds") List<Long> grnIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM SupplierPayment p
            JOIN FETCH p.branch b
            JOIN FETCH p.supplier s
            JOIN FETCH p.grn g
            LEFT JOIN FETCH p.createdBy cb
            LEFT JOIN FETCH p.reversedBy rb
            WHERE p.id = :id
            """)
    Optional<SupplierPayment> findByIdWithDetailsForUpdate(@Param("id") Long id);

    @Query("""
            SELECT p FROM SupplierPayment p
            JOIN FETCH p.branch b
            JOIN FETCH p.supplier s
            JOIN FETCH p.grn g
            LEFT JOIN FETCH p.createdBy cb
            LEFT JOIN FETCH p.reversedBy rb
            WHERE p.id = :id
            """)
    Optional<SupplierPayment> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT p FROM SupplierPayment p
            JOIN FETCH p.branch b
            JOIN FETCH p.supplier s
            JOIN FETCH p.grn g
            LEFT JOIN FETCH p.createdBy cb
            LEFT JOIN FETCH p.reversedBy rb
            WHERE p.grn.id = :grnId
            ORDER BY p.paymentDate DESC, p.id DESC
            """)
    List<SupplierPayment> findByGrnIdWithDetails(@Param("grnId") Long grnId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM SupplierPayment p
            WHERE p.grn.id = :grnId
              AND LOWER(p.status) = 'completed'
            """)
    List<SupplierPayment> findCompletedByGrnIdForUpdate(@Param("grnId") Long grnId);

    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM SupplierPayment p
            WHERE p.grn.id = :grnId
              AND LOWER(p.status) = 'completed'
            """)
    BigDecimal sumCompletedAmountByGrnId(@Param("grnId") Long grnId);

    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM SupplierPayment p
            WHERE p.branch.id = :branchId
              AND p.supplier.id = :supplierId
              AND LOWER(p.status) = 'completed'
            """)
    BigDecimal sumCompletedAmountByBranchAndSupplier(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId
    );

    @Query("""
            SELECT COALESCE(SUM(g.totalAmount), 0)
            FROM GoodsReceivedNote g
            WHERE g.branch.id = :branchId
              AND g.supplier.id = :supplierId
              AND LOWER(g.status) = 'confirmed'
            """)
    BigDecimal sumConfirmedGrnAmountByBranchAndSupplier(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId
    );

    @Query("""
            SELECT COUNT(g)
            FROM GoodsReceivedNote g
            WHERE g.branch.id = :branchId
              AND g.supplier.id = :supplierId
              AND LOWER(g.status) = 'confirmed'
            """)
    long countConfirmedGrnsByBranchAndSupplier(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId
    );

    @Query("""
            SELECT p FROM SupplierPayment p
            JOIN FETCH p.branch b
            JOIN FETCH p.supplier s
            JOIN FETCH p.grn g
            LEFT JOIN FETCH p.createdBy cb
            LEFT JOIN FETCH p.reversedBy rb
            WHERE p.branch.id = :branchId
              AND p.supplier.id = :supplierId
            ORDER BY p.paymentDate DESC, p.id DESC
            """)
    List<SupplierPayment> findTopByBranchAndSupplier(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT p FROM SupplierPayment p
                    JOIN FETCH p.branch b
                    JOIN FETCH p.supplier s
                    JOIN FETCH p.grn g
                    LEFT JOIN FETCH p.createdBy cb
                    LEFT JOIN FETCH p.reversedBy rb
                    WHERE p.branch.id = :branchId
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(p.paymentNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(g.grnNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(s.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(p.referenceNumber, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:supplierId IS NULL OR p.supplier.id = :supplierId)
                      AND (:status IS NULL OR :status = '' OR LOWER(p.status) = LOWER(:status))
                      AND (:paymentMethod IS NULL OR :paymentMethod = '' OR LOWER(p.paymentMethod) = LOWER(:paymentMethod))
                      AND (:dateFrom IS NULL OR p.paymentDate >= :dateFrom)
                      AND (:dateTo IS NULL OR p.paymentDate <= :dateTo)
                    """,
            countQuery = """
                    SELECT COUNT(p) FROM SupplierPayment p
                    JOIN p.supplier s
                    JOIN p.grn g
                    WHERE p.branch.id = :branchId
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(p.paymentNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(g.grnNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(s.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(p.referenceNumber, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:supplierId IS NULL OR p.supplier.id = :supplierId)
                      AND (:status IS NULL OR :status = '' OR LOWER(p.status) = LOWER(:status))
                      AND (:paymentMethod IS NULL OR :paymentMethod = '' OR LOWER(p.paymentMethod) = LOWER(:paymentMethod))
                      AND (:dateFrom IS NULL OR p.paymentDate >= :dateFrom)
                      AND (:dateTo IS NULL OR p.paymentDate <= :dateTo)
                    """
    )
    Page<SupplierPayment> findFilteredByBranch(
            @Param("branchId") Long branchId,
            @Param("search") String search,
            @Param("supplierId") Long supplierId,
            @Param("status") String status,
            @Param("paymentMethod") String paymentMethod,
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo,
            Pageable pageable
    );

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM SupplierPayment p WHERE p.branch.id = :branchId AND LOWER(p.status) = 'completed'")
    BigDecimal sumCompletedAmountByBranchId(@Param("branchId") Long branchId);

    long countByBranchIdAndStatusIgnoreCase(Long branchId, String status);
}
