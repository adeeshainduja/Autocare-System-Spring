package com.autocare.inventory.payment.repository;

import com.autocare.inventory.payment.entity.SupplierPaymentSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SupplierPaymentSequenceRepository extends JpaRepository<SupplierPaymentSequence, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SupplierPaymentSequence s WHERE s.series = :series")
    Optional<SupplierPaymentSequence> findBySeriesForUpdate(@Param("series") String series);

    @Modifying
    @Query(
            value = "INSERT IGNORE INTO supplier_payment_sequences (series, current_number) VALUES (:series, :initialNumber)",
            nativeQuery = true
    )
    void insertIgnoreSeries(@Param("series") String series, @Param("initialNumber") int initialNumber);

    @Query(value = "SELECT GET_LOCK(:lockName, 10)", nativeQuery = true)
    Integer acquireNamedLock(@Param("lockName") String lockName);

    @Query(value = "SELECT RELEASE_LOCK(:lockName)", nativeQuery = true)
    Integer releaseNamedLock(@Param("lockName") String lockName);
}
