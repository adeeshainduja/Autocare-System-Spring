package com.autocare.company.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.company.dto.CompanyDto;
import com.autocare.company.dto.CreateCompanyRequest;
import com.autocare.company.dto.CreditAccountDto;
import com.autocare.company.dto.RegisterCompanyVehicleRequest;
import com.autocare.company.dto.UpdateCompanyRequest;
import com.autocare.company.dto.UpdateCreditAccountRequest;
import com.autocare.company.service.CompanyFleetService;
import com.autocare.company.service.CompanyService;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.vehicle.dto.VehicleDto;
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

/**
 * REST Controller for Company Customer Management and Credit Account Configuration.
 * Credit limit/configuration modifications are strictly restricted to Administrators.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/companies")
public class CompanyController {

    private final CompanyService companyService;
    private final CompanyFleetService companyFleetService;

    public CompanyController(CompanyService companyService, CompanyFleetService companyFleetService) {
        this.companyService = companyService;
        this.companyFleetService = companyFleetService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<CompanyDto>>> listCompanies(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CustomerStatus status,
            @PageableDefault(size = 15, sort = "companyName", direction = Sort.Direction.ASC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        Page<CompanyDto> companies = companyService.listCompanies(search, status, pageable, currentUser);
        return ResponseEntity.ok(ApiResponse.success(companies));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CompanyDto>> getCompanyById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        CompanyDto company = companyService.getCompanyById(id, currentUser);
        return ResponseEntity.ok(ApiResponse.success(company));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CompanyDto>> createCompany(
            @Valid @RequestBody CreateCompanyRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CompanyDto created = companyService.createCompany(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("Company '%s' registered successfully.", created.companyName()),
                        created
                ));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CompanyDto>> updateCompany(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCompanyRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CompanyDto updated = companyService.updateCompany(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Company profile updated successfully.", updated));
    }

    @GetMapping("/{id}/credit-account")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CreditAccountDto>> getCreditAccount(@PathVariable Long id) {
        CreditAccountDto account = companyService.getCreditAccount(id);
        return ResponseEntity.ok(ApiResponse.success(account));
    }

    @GetMapping("/{id}/vehicles")
    public ResponseEntity<ApiResponse<Page<VehicleDto>>> listCompanyVehicles(
            @PathVariable Long id,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long vehicleTypeId,
            @PageableDefault(size = 15, sort = "vehicleNumber", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        Page<VehicleDto> vehicles = companyFleetService.listCompanyVehicles(id, search, vehicleTypeId, pageable);
        return ResponseEntity.ok(ApiResponse.success(vehicles));
    }

    @PostMapping("/{id}/vehicles")
    public ResponseEntity<ApiResponse<VehicleDto>> registerCompanyVehicle(
            @PathVariable Long id,
            @Valid @RequestBody RegisterCompanyVehicleRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleDto created = companyFleetService.registerCompanyVehicle(id, request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("Vehicle '%s' added to company fleet.", created.vehicleNumber()),
                        created
                ));
    }

    @PostMapping("/{id}/credit-account")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CreditAccountDto>> initializeCreditAccount(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CreditAccountDto account = companyService.initializeCreditAccountIfMissing(id, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Credit account initialized.", account));
    }

    @PatchMapping("/{id}/credit-account")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CreditAccountDto>> updateCreditAccount(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCreditAccountRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CreditAccountDto updated = companyService.updateCreditAccount(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Credit account configuration updated.", updated));
    }
}
