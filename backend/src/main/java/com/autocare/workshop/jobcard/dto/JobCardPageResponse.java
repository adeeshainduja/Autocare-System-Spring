package com.autocare.workshop.jobcard.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record JobCardPageResponse(
        List<JobCardDto> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        long allCount,
        long todayCount,
        long pendingCount,
        long inProgressCount,
        long completedCount,
        long previousPendingCount
) {
    public static JobCardPageResponse of(
            Page<JobCardDto> page,
            long allCount,
            long todayCount,
            long pendingCount,
            long inProgressCount,
            long completedCount,
            long previousPendingCount
    ) {
        return new JobCardPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                allCount,
                todayCount,
                pendingCount,
                inProgressCount,
                completedCount,
                previousPendingCount
        );
    }
}
