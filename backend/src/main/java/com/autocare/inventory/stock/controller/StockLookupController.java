package com.autocare.inventory.stock.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.inventory.stock.dto.StockAvailabilityDto;
import com.autocare.inventory.stock.dto.StockBatchDto;
import com.autocare.inventory.stock.dto.StockMovementDto;
import com.autocare.inventory.stock.service.StockService;
import com.autocare.security.authentication.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Branch-scoped read-only endpoints for stock availability, FIFO batches, and movement ledger.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/inventory/stock")
public class StockLookupController {

    private final StockService stockService;

    public StockLookupController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping("/availability")
    public ResponseEntity<ApiResponse<StockAvailabilityDto>> getAvailability(
            @RequestParam Long productId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                stockService.getAvailableStock(productId, currentUser, httpRequest)
        ));
    }

    @GetMapping("/batches")
    public ResponseEntity<ApiResponse<Page<StockBatchDto>>> listBatches(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String status,
            @PageableDefault(size = 10, sort = {"purchaseDate", "id"}, direction = Sort.Direction.ASC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                stockService.listBranchBatches(productId, status, pageable, currentUser, httpRequest)
        ));
    }

    @GetMapping("/movements")
    public ResponseEntity<ApiResponse<Page<StockMovementDto>>> listMovements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String movementType,
            @PageableDefault(size = 15, sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                stockService.listBranchMovements(productId, movementType, pageable, currentUser, httpRequest)
        ));
    }
}
