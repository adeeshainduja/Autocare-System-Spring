package com.autocare.inventory.report.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.inventory.report.dto.ProductPriceHistoryResponse;
import com.autocare.inventory.report.dto.StockReportBatchDto;
import com.autocare.inventory.report.dto.StockReportPageResponse;
import com.autocare.inventory.report.service.StockReportService;
import com.autocare.security.authentication.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Branch-scoped Stock Reporting, Low-Stock Alerts, Batch Traceability,
 * Admin-only Price History, and Admin-only CSV Export (Phase 5.6).
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/inventory/stock-report")
public class StockReportController {

    private static final DateTimeFormatter FILENAME_TS = DateTimeFormatter.ofPattern("yyyy_MM_dd_HHmmss");

    private final StockReportService stockReportService;

    public StockReportController(StockReportService stockReportService) {
        this.stockReportService = stockReportService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<StockReportPageResponse>> getStockReport(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false, defaultValue = "false") boolean lowStockOnly,
            @PageableDefault(size = 10) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                stockReportService.getStockReport(search, supplierId, lowStockOnly, pageable, currentUser, httpRequest)
        ));
    }

    @GetMapping("/{productId}/batches")
    public ResponseEntity<ApiResponse<List<StockReportBatchDto>>> getProductBatches(
            @PathVariable Long productId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                stockReportService.getProductBatches(productId, currentUser, httpRequest)
        ));
    }

    @GetMapping("/{productId}/price-history")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ProductPriceHistoryResponse>> getProductPriceHistory(
            @PathVariable Long productId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                stockReportService.getProductPriceHistory(productId, currentUser, httpRequest)
        ));
    }

    @GetMapping("/export")
    @PreAuthorize("hasRole('ADMIN')")
    public void exportStockReportCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false, defaultValue = "false") boolean lowStockOnly,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) throws IOException {
        String fileName = "stock_report_" + LocalDateTime.now().format(FILENAME_TS) + ".csv";
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");

        stockReportService.exportStockReportCsv(
                search, supplierId, lowStockOnly, currentUser, httpRequest, response.getOutputStream()
        );
    }
}
