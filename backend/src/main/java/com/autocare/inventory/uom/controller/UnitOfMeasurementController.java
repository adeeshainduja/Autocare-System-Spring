package com.autocare.inventory.uom.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.inventory.uom.dto.UnitOfMeasurementDto;
import com.autocare.inventory.uom.repository.UnitOfMeasurementRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Authenticated lookup controller for Units of Measurement (Phase 5.2).
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/inventory/uoms")
public class UnitOfMeasurementController {

    private final UnitOfMeasurementRepository uomRepository;

    public UnitOfMeasurementController(UnitOfMeasurementRepository uomRepository) {
        this.uomRepository = uomRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<UnitOfMeasurementDto>>> listUoms(
            @RequestParam(required = false, defaultValue = "true") boolean activeOnly
    ) {
        List<UnitOfMeasurementDto> uoms = (activeOnly
                ? uomRepository.findByActiveTrueOrderByNameAsc()
                : uomRepository.findAllByOrderByNameAsc())
                .stream()
                .map(UnitOfMeasurementDto::fromEntity)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(uoms));
    }
}
