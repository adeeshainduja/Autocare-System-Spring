package com.autocare.workshop.jobcard.service;

import com.autocare.common.exception.ApiException;
import com.autocare.workshop.jobcard.entity.JobCardSequence;
import com.autocare.workshop.jobcard.repository.JobCardRepository;
import com.autocare.workshop.jobcard.repository.JobCardSequenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Concurrency-safe monthly Job Card number generator (JOB-YYYYMM-XXXX).
 * Uses MySQL advisory named lock + INSERT IGNORE + pessimistic row lock.
 */
@Service
public class JobNumberService {

    private static final DateTimeFormatter SERIES_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    private final JobCardSequenceRepository sequenceRepository;
    private final JobCardRepository jobCardRepository;

    public JobNumberService(
            JobCardSequenceRepository sequenceRepository,
            JobCardRepository jobCardRepository
    ) {
        this.sequenceRepository = sequenceRepository;
        this.jobCardRepository = jobCardRepository;
    }

    @Transactional
    public String generateNextJobNumber(LocalDate jobDate) {
        LocalDate effectiveDate = jobDate != null ? jobDate : LocalDate.now();
        String series = effectiveDate.format(SERIES_FORMAT);
        String prefix = "JOB-" + series + "-";
        String lockName = "job_card_sequence_lock_" + series;

        boolean hasNamedLock = false;
        try {
            Integer lockStatus = sequenceRepository.acquireNamedLock(lockName);
            if (lockStatus == null || lockStatus != 1) {
                throw new ApiException(
                        "Unable to acquire Job Card numbering lock. Please try again.",
                        HttpStatus.SERVICE_UNAVAILABLE
                );
            }
            hasNamedLock = true;

            int maxExisting = detectMaxExistingSequence(prefix);
            sequenceRepository.insertIgnoreSeries(series, maxExisting);

            JobCardSequence seq = sequenceRepository.findBySeriesForUpdate(series)
                    .orElseThrow(() -> new IllegalStateException("Failed to lock job card sequence for series " + series));

            int nextNumber = Math.max(seq.getCurrentNumber(), maxExisting) + 1;
            String candidate = formatJobNumber(prefix, nextNumber);
            while (jobCardRepository.existsByJobNumber(candidate)) {
                nextNumber++;
                candidate = formatJobNumber(prefix, nextNumber);
            }

            seq.setCurrentNumber(nextNumber);
            sequenceRepository.saveAndFlush(seq);
            return candidate;
        } finally {
            if (hasNamedLock) {
                try {
                    sequenceRepository.releaseNamedLock(lockName);
                } catch (Exception ignored) {
                    // Best-effort release
                }
            }
        }
    }

    private int detectMaxExistingSequence(String prefix) {
        return jobCardRepository.findMaxJobNumberByPrefix(prefix)
                .map(maxJob -> {
                    if (maxJob.length() <= prefix.length()) {
                        return 0;
                    }
                    try {
                        return Integer.parseInt(maxJob.substring(prefix.length()));
                    } catch (NumberFormatException ex) {
                        return 0;
                    }
                })
                .orElse(0);
    }

    private static String formatJobNumber(String prefix, int number) {
        return String.format("%s%04d", prefix, number);
    }
}
