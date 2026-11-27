package com.autocare.customer.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.customer.dto.CreateCustomerRequest;
import com.autocare.customer.dto.CustomerDto;
import com.autocare.customer.dto.UpdateCustomerRequest;
import com.autocare.customer.dto.UpdateCustomerStatusRequest;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.service.CustomerService;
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

import java.util.List;

/**
 * REST Controller for Customer Management (Individual & Company directory).
 * All endpoints require authentication; status activation/deactivation is restricted to Administrators.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<CustomerDto>>> listCustomers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CustomerType customerType,
            @RequestParam(required = false) CustomerStatus status,
            @PageableDefault(size = 15, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<CustomerDto> customers = customerService.listCustomers(search, customerType, status, pageable);
        return ResponseEntity.ok(ApiResponse.success(customers));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerDto>> getCustomerById(@PathVariable Long id) {
        CustomerDto customer = customerService.getCustomerById(id);
        return ResponseEntity.ok(ApiResponse.success(customer));
    }

    @GetMapping("/{id}/vehicles")
    public ResponseEntity<ApiResponse<List<VehicleDto>>> getCustomerVehicles(@PathVariable Long id) {
        List<VehicleDto> vehicles = customerService.getCustomerVehicles(id);
        return ResponseEntity.ok(ApiResponse.success(vehicles));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CustomerDto>> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CustomerDto created = customerService.createCustomer(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("Customer '%s' registered successfully.", created.customerName()),
                        created
                ));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerDto>> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCustomerRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CustomerDto updated = customerService.updateCustomer(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Customer profile updated successfully.", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CustomerDto>> updateCustomerStatus(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid UpdateCustomerStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CustomerDto updated = customerService.updateCustomerStatus(id, request, currentUser, httpRequest);
        String msg = updated.status() == CustomerStatus.ACTIVE
                ? String.format("Customer '%s' has been activated.", updated.customerName())
                : String.format("Customer '%s' has been deactivated.", updated.customerName());
        return ResponseEntity.ok(ApiResponse.success(msg, updated));
    }
}
