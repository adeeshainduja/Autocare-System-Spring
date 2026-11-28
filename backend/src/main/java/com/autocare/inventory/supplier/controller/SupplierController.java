package com.autocare.inventory.supplier.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.inventory.supplier.dto.CreateSupplierRequest;
import com.autocare.inventory.supplier.dto.SupplierDto;
import com.autocare.inventory.supplier.dto.SupplierLookupDto;
import com.autocare.inventory.supplier.dto.UpdateSupplierRequest;
import com.autocare.inventory.supplier.dto.UpdateSupplierStatusRequest;
import com.autocare.inventory.supplier.service.SupplierService;
import com.autocare.security.authentication.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * REST Controller for Global Inventory Supplier Management (Phase 5.1).
 * Authenticated users may read; only Administrators may write, delete, or bulk-export.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/inventory/suppliers")
public class SupplierController {

    private static final DateTimeFormatter FILENAME_TS = DateTimeFormatter.ofPattern("yyyy_MM_dd_HHmmss");

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<SupplierDto>>> listSuppliers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.success(supplierService.listSuppliers(search, status, pageable)));
    }

    @GetMapping("/lookup")
    public ResponseEntity<ApiResponse<List<SupplierLookupDto>>> lookupSuppliers(
            @RequestParam(required = false, defaultValue = "true") boolean activeOnly
    ) {
        return ResponseEntity.ok(ApiResponse.success(supplierService.lookupSuppliers(activeOnly)));
    }

    @GetMapping("/export")
    @PreAuthorize("hasRole('ADMIN')")
    public void exportSuppliersCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            HttpServletResponse response
    ) throws IOException {
        String fileName = "suppliers_export_" + LocalDateTime.now().format(FILENAME_TS) + ".csv";
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");

        supplierService.exportSuppliersCsv(search, status, response.getOutputStream());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SupplierDto>> getSupplierById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(supplierService.getSupplierById(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SupplierDto>> createSupplier(
            @Valid @RequestBody CreateSupplierRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        SupplierDto created = supplierService.createSupplier(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Supplier created successfully.", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SupplierDto>> updateSupplier(
            @PathVariable Long id,
            @Valid @RequestBody UpdateSupplierRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        SupplierDto updated = supplierService.updateSupplier(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Supplier updated successfully.", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SupplierDto>> updateSupplierStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateSupplierStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        SupplierDto updated = supplierService.updateSupplierStatus(id, request, currentUser, httpRequest);
        String msg = String.format(
                "Supplier '%s' has been %s.",
                updated.name(),
                updated.isActive() ? "activated" : "deactivated"
        );
        return ResponseEntity.ok(ApiResponse.success(msg, updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteSupplier(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        supplierService.deleteSupplier(id, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Supplier deleted successfully.", null));
    }
}
