package com.autocare.masterdata.service.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.masterdata.service.dto.CreateServiceRequest;
import com.autocare.masterdata.service.dto.ServiceDto;
import com.autocare.masterdata.service.dto.ServiceVehiclePriceItemDto;
import com.autocare.masterdata.service.dto.UpdateServiceRequest;
import com.autocare.masterdata.service.dto.UpdateServiceStatusRequest;
import com.autocare.masterdata.service.dto.UpdateServiceVehiclePricesRequest;
import com.autocare.masterdata.service.entity.ServiceStatus;
import com.autocare.masterdata.service.service.ServiceCatalogService;
import com.autocare.masterdata.service.service.ServiceVehiclePriceService;
import com.autocare.security.authentication.CustomUserDetails;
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
import java.util.Map;

/**
 * REST Controller for Workshop Service Master Data.
 * Read endpoints are accessible to all authenticated active users (Staff & Admin).
 * Write endpoints are restricted exclusively to Administrators.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/master-data/services")
public class ServiceController {

    private final ServiceCatalogService serviceCatalogService;
    private final ServiceVehiclePriceService serviceVehiclePriceService;

    public ServiceController(
            ServiceCatalogService serviceCatalogService,
            ServiceVehiclePriceService serviceVehiclePriceService
    ) {
        this.serviceCatalogService = serviceCatalogService;
        this.serviceVehiclePriceService = serviceVehiclePriceService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ServiceDto>>> listServices(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ServiceStatus status,
            @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        Page<ServiceDto> services = serviceCatalogService.listServices(search, status, pageable);
        return ResponseEntity.ok(ApiResponse.success(services));
    }

    @GetMapping("/suggested-code")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, String>>> getSuggestedCode() {
        String suggestedCode = serviceCatalogService.suggestNextCode();
        return ResponseEntity.ok(ApiResponse.success(Map.of("suggestedCode", suggestedCode)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ServiceDto>> getServiceById(@PathVariable Long id) {
        ServiceDto service = serviceCatalogService.getServiceById(id);
        return ResponseEntity.ok(ApiResponse.success(service));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ServiceDto>> createService(
            @Valid @RequestBody CreateServiceRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        ServiceDto created = serviceCatalogService.createService(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Service added successfully.", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ServiceDto>> updateService(
            @PathVariable Long id,
            @Valid @RequestBody UpdateServiceRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        ServiceDto updated = serviceCatalogService.updateService(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Service updated successfully.", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ServiceDto>> updateServiceStatus(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid UpdateServiceStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        ServiceDto updated = serviceCatalogService.updateServiceStatus(id, request, currentUser, httpRequest);
        String msg = updated.status() == ServiceStatus.ACTIVE
                ? String.format("Service '%s' has been activated.", updated.name())
                : String.format("Service '%s' has been deactivated.", updated.name());
        return ResponseEntity.ok(ApiResponse.success(msg, updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteService(@PathVariable Long id) {
        serviceCatalogService.deleteService(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/vehicle-prices")
    public ResponseEntity<ApiResponse<List<ServiceVehiclePriceItemDto>>> getVehiclePrices(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                serviceVehiclePriceService.getVehiclePrices(id, currentUser)
        ));
    }

    @PutMapping("/{id}/vehicle-prices")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<ServiceVehiclePriceItemDto>>> updateVehiclePrices(
            @PathVariable Long id,
            @Valid @RequestBody UpdateServiceVehiclePricesRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        List<ServiceVehiclePriceItemDto> updated = serviceVehiclePriceService.updateVehiclePrices(
                id, request, currentUser, httpRequest
        );
        return ResponseEntity.ok(ApiResponse.success("Service prices and costs updated successfully.", updated));
    }
}
