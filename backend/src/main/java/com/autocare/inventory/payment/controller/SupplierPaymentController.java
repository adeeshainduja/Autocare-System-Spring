package com.autocare.inventory.payment.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.inventory.payment.dto.CreateSupplierPaymentRequest;
import com.autocare.inventory.payment.dto.ReverseSupplierPaymentRequest;
import com.autocare.inventory.payment.dto.SupplierPayableSummaryDto;
import com.autocare.inventory.payment.dto.SupplierPaymentDto;
import com.autocare.inventory.payment.dto.SupplierPaymentPageResponse;
import com.autocare.inventory.payment.service.SupplierPaymentService;
import com.autocare.security.authentication.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * REST endpoints for branch-scoped Supplier Payments & Accounts Payable (Phase 5.5).
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/inventory")
public class SupplierPaymentController {

    private final SupplierPaymentService paymentService;

    public SupplierPaymentController(SupplierPaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/supplier-payments")
    public ResponseEntity<ApiResponse<SupplierPaymentPageResponse>> listPayments(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @PageableDefault(size = 10, sort = {"paymentDate", "id"}, direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.listPayments(search, supplierId, status, paymentMethod, dateFrom, dateTo, pageable, currentUser, httpRequest)
        ));
    }

    @GetMapping("/supplier-payments/{id}")
    public ResponseEntity<ApiResponse<SupplierPaymentDto>> getPaymentById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getPaymentById(id, currentUser, httpRequest)));
    }

    @GetMapping("/grns/{grnId}/payments")
    public ResponseEntity<ApiResponse<List<SupplierPaymentDto>>> listPaymentsForGrn(
            @PathVariable Long grnId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.listPaymentsForGrn(grnId, currentUser, httpRequest)));
    }

    @PostMapping("/grns/{grnId}/payments")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SupplierPaymentDto>> recordPayment(
            @PathVariable Long grnId,
            @Valid @RequestBody CreateSupplierPaymentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        SupplierPaymentDto created = paymentService.recordPayment(grnId, request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("Payment %s of LKR %s recorded successfully.", created.paymentNumber(), created.amount().toPlainString()),
                        created
                ));
    }

    @PostMapping("/supplier-payments/{id}/reverse")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SupplierPaymentDto>> reversePayment(
            @PathVariable Long id,
            @Valid @RequestBody ReverseSupplierPaymentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        SupplierPaymentDto reversed = paymentService.reversePayment(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Payment %s has been reversed.", reversed.paymentNumber()),
                reversed
        ));
    }

    @GetMapping("/suppliers/{supplierId}/payable-summary")
    public ResponseEntity<ApiResponse<SupplierPayableSummaryDto>> getSupplierPayableSummary(
            @PathVariable Long supplierId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.getSupplierPayableSummary(supplierId, currentUser, httpRequest)
        ));
    }
}
