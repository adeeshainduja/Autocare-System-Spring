package com.autocare.workshop.jobcard.repository;

import com.autocare.workshop.jobcard.entity.JobCardSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface JobCardSequenceRepository extends JpaRepository<JobCardSequence, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM JobCardSequence s WHERE s.series = :series")
    Optional<JobCardSequence> findBySeriesForUpdate(@Param("series") String series);

    @Modifying
    @Query(
            value = "INSERT IGNORE INTO job_card_sequences (series, current_number) VALUES (:series, :initialNumber)",
            nativeQuery = true
    )
    void insertIgnoreSeries(@Param("series") String series, @Param("initialNumber") int initialNumber);

    @Query(value = "SELECT GET_LOCK(:lockName, 10)", nativeQuery = true)
    Integer acquireNamedLock(@Param("lockName") String lockName);

    @Query(value = "SELECT RELEASE_LOCK(:lockName)", nativeQuery = true)
    Integer releaseNamedLock(@Param("lockName") String lockName);
}
