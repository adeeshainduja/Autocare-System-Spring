package com.autocare.masterdata.vehicletype.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.masterdata.vehicletype.dto.CreateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.UpdateVehicleTypeCarpetSettingsRequest;
import com.autocare.masterdata.vehicletype.dto.UpdateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.UpdateVehicleTypeStatusRequest;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeCarpetSettingsDto;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeDto;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.service.VehicleTypeImageService;
import com.autocare.masterdata.vehicletype.service.VehicleTypeService;
import com.autocare.security.authentication.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.concurrent.TimeUnit;

/**
 * REST Controller for Vehicle Type Administration (Section 3.2.1 & 3.2.2).
 * Preserves VehicleTypeLookupController's GET /api/v1/master-data/vehicle-types dropdown contract.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/master-data/vehicle-types")
public class VehicleTypeController {

    private final VehicleTypeService vehicleTypeService;
    private final VehicleTypeImageService vehicleTypeImageService;

    public VehicleTypeController(
            VehicleTypeService vehicleTypeService,
            VehicleTypeImageService vehicleTypeImageService
    ) {
        this.vehicleTypeService = vehicleTypeService;
        this.vehicleTypeImageService = vehicleTypeImageService;
    }

    @GetMapping("/manage")
    public ResponseEntity<ApiResponse<Page<VehicleTypeDto>>> listVehicleTypesPaged(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) VehicleTypeStatus status,
            @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        Page<VehicleTypeDto> page = vehicleTypeService.listVehicleTypesPaged(search, status, pageable);
        return ResponseEntity.ok(ApiResponse.success(page));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VehicleTypeDto>> getVehicleTypeById(@PathVariable Long id) {
        VehicleTypeDto dto = vehicleTypeService.getVehicleTypeById(id);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<VehicleTypeDto>> createVehicleType(
            @Valid @RequestBody CreateVehicleTypeRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleTypeDto created = vehicleTypeService.createVehicleType(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Vehicle type added successfully.", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<VehicleTypeDto>> updateVehicleType(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVehicleTypeRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleTypeDto updated = vehicleTypeService.updateVehicleType(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Vehicle type updated successfully.", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<VehicleTypeDto>> updateVehicleTypeStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVehicleTypeStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleTypeDto updated = vehicleTypeService.updateVehicleTypeStatus(
                id, request.status(), currentUser, httpRequest
        );
        String msg = updated.status() == VehicleTypeStatus.ACTIVE
                ? String.format("Vehicle type '%s' has been activated.", updated.name())
                : String.format("Vehicle type '%s' has been deactivated.", updated.name());
        return ResponseEntity.ok(ApiResponse.success(msg, updated));
    }

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<VehicleTypeDto>> uploadVehicleTypeImage(
            @PathVariable Long id,
            @RequestParam("image") MultipartFile image,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleTypeDto updated = vehicleTypeImageService.uploadImage(id, image, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Vehicle type image updated successfully.", updated));
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<Resource> getVehicleTypeImage(@PathVariable Long id) {
        VehicleTypeImageService.ImagePayload payload = vehicleTypeImageService.loadImage(id);
        return ResponseEntity.ok()
                .contentType(payload.mediaType())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePrivate())
                .body(payload.resource());
    }

    @GetMapping("/{id}/carpet-categories")
    public ResponseEntity<ApiResponse<VehicleTypeCarpetSettingsDto>> getCarpetCategoriesForJobCard(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.success(vehicleTypeService.getCarpetCategoriesForJobCard(id)));
    }

    @GetMapping("/{id}/carpet-settings")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<VehicleTypeCarpetSettingsDto>> getCarpetSettings(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.success(vehicleTypeService.getCarpetSettings(id)));
    }

    @PutMapping("/{id}/carpet-settings")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<VehicleTypeCarpetSettingsDto>> updateCarpetSettings(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVehicleTypeCarpetSettingsRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleTypeCarpetSettingsDto updated = vehicleTypeService.updateCarpetSettings(
                id, request, currentUser, httpRequest
        );
        return ResponseEntity.ok(ApiResponse.success("Carpet settings updated successfully.", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteVehicleType(@PathVariable Long id) {
        vehicleTypeService.deleteVehicleType(id);
        return ResponseEntity.noContent().build();
    }
}
