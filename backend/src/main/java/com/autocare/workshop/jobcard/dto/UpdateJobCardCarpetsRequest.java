package com.autocare.workshop.jobcard.dto;

import jakarta.validation.Valid;

import java.util.List;

public record UpdateJobCardCarpetsRequest(
        Long expectedVersion,
        List<@Valid CarpetItemRequest> carpets
) {
}
