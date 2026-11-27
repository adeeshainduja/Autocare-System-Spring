package com.autocare.masterdata.vehicletype.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeDto;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only lookup endpoint for Vehicle Types used during Vehicle Registration.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/master-data/vehicle-types")
public class VehicleTypeLookupController {

    private final VehicleTypeRepository vehicleTypeRepository;

    public VehicleTypeLookupController(VehicleTypeRepository vehicleTypeRepository) {
        this.vehicleTypeRepository = vehicleTypeRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<VehicleTypeDto>>> listVehicleTypes(
            @RequestParam(required = false, defaultValue = "true") boolean activeOnly
    ) {
        List<VehicleTypeDto> types = (activeOnly
                ? vehicleTypeRepository.findByStatusOrderByNameAsc(VehicleTypeStatus.ACTIVE)
                : vehicleTypeRepository.findAllByOrderByNameAsc())
                .stream()
                .map(VehicleTypeDto::fromEntity)
                .toList();

        return ResponseEntity.ok(ApiResponse.success(types));
    }
}
