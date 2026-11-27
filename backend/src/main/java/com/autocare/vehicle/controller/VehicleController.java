package com.autocare.vehicle.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.vehicle.dto.CreateVehicleRequest;
import com.autocare.vehicle.dto.TransferVehicleOwnershipRequest;
import com.autocare.vehicle.dto.UpdateVehicleRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.dto.VehicleOwnershipHistoryDto;
import com.autocare.vehicle.dto.VehicleSearchResponse;
import com.autocare.vehicle.service.VehicleService;
import com.autocare.vehicle.service.VehicleTransferService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Vehicle Registration, Lookup, and Updates.
 * Protected by Phase 2 Spring Security (authenticated active users required).
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;
    private final VehicleTransferService vehicleTransferService;

    public VehicleController(VehicleService vehicleService, VehicleTransferService vehicleTransferService) {
        this.vehicleService = vehicleService;
        this.vehicleTransferService = vehicleTransferService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<VehicleDto>>> listVehicles(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long vehicleTypeId,
            @PageableDefault(size = 15, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<VehicleDto> vehicles = vehicleService.listVehicles(search, customerId, vehicleTypeId, pageable);
        return ResponseEntity.ok(ApiResponse.success(vehicles));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<VehicleSearchResponse>> searchByNumber(
            @RequestParam(required = false) String number
    ) {
        VehicleSearchResponse response = vehicleService.searchByNumber(number);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VehicleDto>> getVehicleById(@PathVariable Long id) {
        VehicleDto vehicle = vehicleService.getVehicleById(id);
        return ResponseEntity.ok(ApiResponse.success(vehicle));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<VehicleDto>> createVehicle(
            @Valid @RequestBody CreateVehicleRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleDto created = vehicleService.createVehicle(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("Vehicle '%s' registered successfully.", created.vehicleNumber()),
                        created
                ));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<VehicleDto>> updateVehicle(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVehicleRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleDto updated = vehicleService.updateVehicle(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Vehicle details updated successfully.", updated));
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<VehicleDto>> transferOwnership(
            @PathVariable Long id,
            @Valid @RequestBody TransferVehicleOwnershipRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleDto transferred = vehicleTransferService.transferOwnership(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Vehicle '%s' ownership transferred successfully.", transferred.vehicleNumber()),
                transferred
        ));
    }

    @GetMapping("/{id}/ownership-history")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<VehicleOwnershipHistoryDto>>> getOwnershipHistory(
            @PathVariable Long id,
            @PageableDefault(size = 10, sort = "transferredAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<VehicleOwnershipHistoryDto> history = vehicleTransferService.getOwnershipHistory(id, pageable);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
