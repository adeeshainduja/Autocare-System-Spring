package com.autocare.inventory.payment.service;

import com.autocare.common.exception.ApiException;
import com.autocare.inventory.payment.entity.SupplierPaymentSequence;
import com.autocare.inventory.payment.repository.SupplierPaymentRepository;
import com.autocare.inventory.payment.repository.SupplierPaymentSequenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Concurrency-safe monthly supplier payment number generator (SPAY-YYYYMM-XXXX).
 * Uses MySQL advisory named lock + INSERT IGNORE + pessimistic row lock.
 */
@Service
public class SupplierPaymentNumberService {

    private static final DateTimeFormatter SERIES_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    private final SupplierPaymentSequenceRepository sequenceRepository;
    private final SupplierPaymentRepository paymentRepository;

    public SupplierPaymentNumberService(
            SupplierPaymentSequenceRepository sequenceRepository,
            SupplierPaymentRepository paymentRepository
    ) {
        this.sequenceRepository = sequenceRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public String generateNextPaymentNumber(LocalDate paymentDate) {
        LocalDate effectiveDate = paymentDate != null ? paymentDate : LocalDate.now();
        String series = effectiveDate.format(SERIES_FORMAT);
        String prefix = "SPAY-" + series + "-";
        String lockName = "spay_sequence_lock_" + series;

        boolean hasNamedLock = false;
        try {
            Integer lockStatus = sequenceRepository.acquireNamedLock(lockName);
            if (lockStatus == null || lockStatus != 1) {
                throw new ApiException(
                        "Unable to acquire supplier payment numbering lock. Please try again.",
                        HttpStatus.SERVICE_UNAVAILABLE
                );
            }
            hasNamedLock = true;

            int maxExisting = detectMaxExistingSequence(prefix);
            sequenceRepository.insertIgnoreSeries(series, maxExisting);

            SupplierPaymentSequence seq = sequenceRepository.findBySeriesForUpdate(series)
                    .orElseThrow(() -> new IllegalStateException("Failed to lock payment sequence for series " + series));

            int nextNumber = Math.max(seq.getCurrentNumber(), maxExisting) + 1;
            String candidate = formatNumber(prefix, nextNumber);
            while (paymentRepository.existsByPaymentNumber(candidate)) {
                nextNumber++;
                candidate = formatNumber(prefix, nextNumber);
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
        return paymentRepository.findMaxPaymentNumberByPrefix(prefix)
                .map(maxNum -> {
                    if (maxNum.length() <= prefix.length()) {
                        return 0;
                    }
                    try {
                        return Integer.parseInt(maxNum.substring(prefix.length()));
                    } catch (NumberFormatException ex) {
                        return 0;
                    }
                })
                .orElse(0);
    }

    private static String formatNumber(String prefix, int number) {
        return String.format("%s%04d", prefix, number);
    }
}
