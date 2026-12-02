package com.autocare.inventory.grn.service;

import com.autocare.common.exception.ApiException;
import com.autocare.inventory.grn.entity.GrnSequence;
import com.autocare.inventory.grn.repository.GoodsReceivedNoteRepository;
import com.autocare.inventory.grn.repository.GrnSequenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Concurrency-safe monthly GRN number generator (GRN-YYYYMM-XXXX).
 * Uses atomic row-level pessimistic locking on grn_sequences plus a collision-check loop.
 */
@Service
public class GrnNumberService {

    private static final DateTimeFormatter SERIES_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    private final GrnSequenceRepository grnSequenceRepository;
    private final GoodsReceivedNoteRepository grnRepository;

    public GrnNumberService(
            GrnSequenceRepository grnSequenceRepository,
            GoodsReceivedNoteRepository grnRepository
    ) {
        this.grnSequenceRepository = grnSequenceRepository;
        this.grnRepository = grnRepository;
    }

    @Transactional
    public String generateNextGrnNumber(LocalDate receivedDate) {
        LocalDate effectiveDate = receivedDate != null ? receivedDate : LocalDate.now();
        String series = effectiveDate.format(SERIES_FORMAT);
        String prefix = "GRN-" + series + "-";
        String lockName = "grn_sequence_lock_" + series;

        boolean hasNamedLock = false;
        try {
            Integer lockStatus = grnSequenceRepository.acquireNamedLock(lockName);
            if (lockStatus == null || lockStatus != 1) {
                throw new ApiException(
                        "Unable to acquire GRN numbering lock. Please try again.",
                        HttpStatus.SERVICE_UNAVAILABLE
                );
            }
            hasNamedLock = true;

            int maxExisting = detectMaxExistingSequence(prefix);
            grnSequenceRepository.insertIgnoreSeries(series, maxExisting);

            GrnSequence seq = grnSequenceRepository.findBySeriesForUpdate(series)
                    .orElseThrow(() -> new IllegalStateException("Failed to lock GRN sequence for series " + series));

            int nextNumber = Math.max(seq.getCurrentNumber(), maxExisting) + 1;
            String candidate = formatGrnNumber(prefix, nextNumber);
            while (grnRepository.existsByGrnNumber(candidate)) {
                nextNumber++;
                candidate = formatGrnNumber(prefix, nextNumber);
            }

            seq.setCurrentNumber(nextNumber);
            grnSequenceRepository.saveAndFlush(seq);
            return candidate;
        } finally {
            if (hasNamedLock) {
                try {
                    grnSequenceRepository.releaseNamedLock(lockName);
                } catch (Exception ignored) {
                    // Best-effort named lock release
                }
            }
        }
    }

    private int detectMaxExistingSequence(String prefix) {
        return grnRepository.findMaxGrnNumberByPrefix(prefix)
                .map(maxGrn -> {
                    if (maxGrn.length() <= prefix.length()) {
                        return 0;
                    }
                    try {
                        return Integer.parseInt(maxGrn.substring(prefix.length()));
                    } catch (NumberFormatException ex) {
                        return 0;
                    }
                })
                .orElse(0);
    }

    private static String formatGrnNumber(String prefix, int number) {
        return String.format("%s%04d", prefix, number);
    }
}
