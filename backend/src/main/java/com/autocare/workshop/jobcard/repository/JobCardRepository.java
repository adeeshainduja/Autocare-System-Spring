package com.autocare.workshop.jobcard.repository;

import com.autocare.workshop.jobcard.entity.JobCard;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface JobCardRepository extends JpaRepository<JobCard, Long> {

    boolean existsByJobNumber(String jobNumber);

    @Query("""
            SELECT MAX(j.jobNumber)
            FROM JobCard j
            WHERE j.jobNumber LIKE CONCAT(:prefix, '%')
            """)
    Optional<String> findMaxJobNumberByPrefix(@Param("prefix") String prefix);

    @Query("""
            SELECT DISTINCT j FROM JobCard j
            JOIN FETCH j.branch b
            JOIN FETCH j.customer c
            JOIN FETCH j.vehicle v
            JOIN FETCH j.vehicleType vt
            LEFT JOIN FETCH j.assignedTo at
            LEFT JOIN FETCH j.createdBy cb
            LEFT JOIN FETCH j.completedBy compb
            LEFT JOIN FETCH j.cancelledBy cancb
            LEFT JOIN FETCH j.carpets cp
            LEFT JOIN FETCH cp.carpetCategory cc
            WHERE j.id = :id
            """)
    Optional<JobCard> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT DISTINCT j FROM JobCard j
            JOIN FETCH j.branch b
            JOIN FETCH j.customer c
            JOIN FETCH j.vehicle v
            JOIN FETCH j.vehicleType vt
            LEFT JOIN FETCH j.assignedTo at
            LEFT JOIN FETCH j.carpets cp
            LEFT JOIN FETCH cp.carpetCategory cc
            WHERE j.id = :id
            """)
    Optional<JobCard> findByIdWithDetailsForUpdate(@Param("id") Long id);

    @Query(
            value = """
                    SELECT j FROM JobCard j
                    JOIN FETCH j.branch b
                    JOIN FETCH j.customer c
                    JOIN FETCH j.vehicle v
                    JOIN FETCH j.vehicleType vt
                    LEFT JOIN FETCH j.assignedTo at
                    WHERE j.branch.id = :branchId
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(j.jobNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(v.vehicleNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(v.vehicleNumberNormalized) LIKE LOWER(CONCAT('%', :normalizedSearch, '%'))
                           OR LOWER(c.customerName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(c.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:status IS NULL OR :status = '' OR LOWER(j.status) = LOWER(:status))
                      AND (:dateFrom IS NULL OR j.jobDate >= :dateFrom)
                      AND (:dateBefore IS NULL OR j.jobDate < :dateBefore)
                    """,
            countQuery = """
                    SELECT COUNT(j) FROM JobCard j
                    JOIN j.customer c
                    JOIN j.vehicle v
                    WHERE j.branch.id = :branchId
                      AND (:search IS NULL OR :search = ''
                           OR LOWER(j.jobNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(v.vehicleNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(v.vehicleNumberNormalized) LIKE LOWER(CONCAT('%', :normalizedSearch, '%'))
                           OR LOWER(c.customerName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(c.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:status IS NULL OR :status = '' OR LOWER(j.status) = LOWER(:status))
                      AND (:dateFrom IS NULL OR j.jobDate >= :dateFrom)
                      AND (:dateBefore IS NULL OR j.jobDate < :dateBefore)
                    """
    )
    Page<JobCard> findFilteredByBranch(
            @Param("branchId") Long branchId,
            @Param("search") String search,
            @Param("normalizedSearch") String normalizedSearch,
            @Param("status") String status,
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateBefore") LocalDate dateBefore,
            Pageable pageable
    );

    long countByBranchId(Long branchId);

    long countByBranchIdAndJobDate(Long branchId, LocalDate jobDate);

    long countByBranchIdAndStatusIgnoreCase(Long branchId, String status);

    long countByBranchIdAndStatusIgnoreCaseAndJobDateBefore(Long branchId, String status, LocalDate dateBefore);
}
