package com.autocare.masterdata.carpetcategory.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.masterdata.carpetcategory.dto.CarpetCategoryDto;
import com.autocare.masterdata.carpetcategory.dto.CreateCarpetCategoryRequest;
import com.autocare.masterdata.carpetcategory.dto.UpdateCarpetCategoryStatusRequest;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;
import com.autocare.masterdata.carpetcategory.service.CarpetCategoryService;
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

@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/master-data/carpet-categories")
public class CarpetCategoryController {

    private final CarpetCategoryService carpetCategoryService;

    public CarpetCategoryController(CarpetCategoryService carpetCategoryService) {
        this.carpetCategoryService = carpetCategoryService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CarpetCategoryDto>>> listCarpetCategories(
            @RequestParam(required = false, defaultValue = "true") boolean activeOnly
    ) {
        return ResponseEntity.ok(ApiResponse.success(carpetCategoryService.listCarpetCategories(activeOnly)));
    }

    @GetMapping("/manage")
    public ResponseEntity<ApiResponse<Page<CarpetCategoryDto>>> listCarpetCategoriesPaged(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CarpetCategoryStatus status,
            @PageableDefault(size = 15, sort = "name", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                carpetCategoryService.listCarpetCategoriesPaged(search, status, pageable)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CarpetCategoryDto>> getCarpetCategoryById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(carpetCategoryService.getCarpetCategoryById(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CarpetCategoryDto>> createCarpetCategory(
            @Valid @RequestBody CreateCarpetCategoryRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CarpetCategoryDto created = carpetCategoryService.createCarpetCategory(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("Carpet category '%s' is ready.", created.name()),
                        created
                ));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CarpetCategoryDto>> updateCarpetCategoryStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCarpetCategoryStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CarpetCategoryDto updated = carpetCategoryService.updateCarpetCategoryStatus(
                id, request.status(), currentUser, httpRequest
        );
        return ResponseEntity.ok(ApiResponse.success("Carpet category status updated.", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteCarpetCategory(@PathVariable Long id) {
        carpetCategoryService.deleteCarpetCategory(id);
        return ResponseEntity.noContent().build();
    }
}
