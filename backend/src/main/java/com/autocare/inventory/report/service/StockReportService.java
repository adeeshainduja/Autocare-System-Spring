package com.autocare.inventory.report.service;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.common.util.CsvExportUtils;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.product.repository.ProductRepository;
import com.autocare.inventory.report.dto.PriceHistoryEntryDto;
import com.autocare.inventory.report.dto.ProductPriceHistoryResponse;
import com.autocare.inventory.report.dto.StockReportBatchDto;
import com.autocare.inventory.report.dto.StockReportItemDto;
import com.autocare.inventory.report.dto.StockReportPageResponse;
import com.autocare.inventory.report.repository.StockReportRepository;
import com.autocare.inventory.stock.entity.StockBatch;
import com.autocare.inventory.stock.repository.StockBatchRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Branch-scoped, database-aggregated Stock Reporting, Low-Stock Alerts,
 * FIFO Inventory Valuation, Batch Traceability, and Admin-only CSV Export.
 */
@Service
public class StockReportService {

    private final StockReportRepository stockReportRepository;
    private final StockBatchRepository stockBatchRepository;
    private final ProductRepository productRepository;
    private final BranchContextService branchContextService;
    private final UserRepository userRepository;

    public StockReportService(
            StockReportRepository stockReportRepository,
            StockBatchRepository stockBatchRepository,
            ProductRepository productRepository,
            BranchContextService branchContextService,
            UserRepository userRepository
    ) {
        this.stockReportRepository = stockReportRepository;
        this.stockBatchRepository = stockBatchRepository;
        this.productRepository = productRepository;
        this.branchContextService = branchContextService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public StockReportPageResponse getStockReport(
            String search,
            Long supplierId,
            boolean lowStockOnly,
            Pageable pageable,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);
        boolean includeValuation = actor.isAdmin();

        String trimmedSearch = trimToNull(search);
        validateSortFields(pageable);
        Pageable unsortedPage = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());

        Page<Object[]> rawPage = stockReportRepository.findBranchStockReport(
                activeBranch.getId(),
                trimmedSearch,
                supplierId,
                lowStockOnly,
                unsortedPage
        );

        List<StockReportItemDto> items = rawPage.getContent().stream()
                .map(row -> mapRowToItemDto(row, includeValuation))
                .toList();

        long totalProducts = 0L;
        long lowStockCount = 0L;
        long outOfStockCount = 0L;
        List<Object[]> summaryRows = stockReportRepository.computeBranchStockSummaryCounts(activeBranch.getId());
        if (summaryRows != null && !summaryRows.isEmpty()) {
            Object[] sRow = summaryRows.get(0);
            totalProducts = toLong(sRow[0]);
            lowStockCount = toLong(sRow[1]);
            outOfStockCount = toLong(sRow[2]);
        }

        BigDecimal totalInventoryValue = includeValuation
                ? toBigDecimal(stockReportRepository.sumBranchInventoryValue(activeBranch.getId()), 2)
                : null;

        return new StockReportPageResponse(
                activeBranch.getId(),
                activeBranch.getBranchCode(),
                activeBranch.getBranchName(),
                items,
                rawPage.getNumber(),
                rawPage.getSize(),
                rawPage.getTotalElements(),
                rawPage.getTotalPages(),
                totalProducts,
                lowStockCount,
                outOfStockCount,
                totalInventoryValue
        );
    }

    @Transactional(readOnly = true)
    public List<StockReportBatchDto> getProductBatches(
            Long productId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);
        boolean includeCosts = actor.isAdmin();

        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product", "id", productId);
        }

        List<StockBatch> batches = stockBatchRepository.findByBranchIdAndProductIdWithDetails(
                activeBranch.getId(), productId
        );

        return batches.stream().map(b -> {
            BigDecimal batchValue = includeCosts
                    ? b.getRemainingQuantity().multiply(b.getInventoryUnitCost()).setScale(2, RoundingMode.HALF_UP)
                    : null;
            return new StockReportBatchDto(
                    b.getId(),
                    b.getBatchNumber(),
                    b.getGrn() != null ? b.getGrn().getId() : null,
                    b.getGrn() != null ? b.getGrn().getGrnNumber() : "-",
                    b.getSupplier() != null ? b.getSupplier().getName() : "N/A",
                    b.getPurchaseDate(),
                    b.getReceivedQuantity(),
                    b.getFreeQuantity(),
                    b.getRemainingQuantity(),
                    includeCosts ? b.getOriginalPurchaseUnitPrice() : null,
                    includeCosts ? b.getInventoryUnitCost() : null,
                    batchValue,
                    b.getStatus()
            );
        }).toList();
    }

    @Transactional(readOnly = true)
    public ProductPriceHistoryResponse getProductPriceHistory(
            Long productId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        if (!actor.isAdmin()) {
            throw new ApiException("Only administrators can view supplier purchase price history.", HttpStatus.FORBIDDEN);
        }
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        List<StockBatch> batches = stockBatchRepository.findByBranchIdAndProductIdWithDetails(
                activeBranch.getId(), productId
        );

        List<PriceHistoryEntryDto> history = batches.stream()
                .map(b -> new PriceHistoryEntryDto(
                        b.getId(),
                        b.getBatchNumber(),
                        b.getPurchaseDate(),
                        b.getGrn() != null ? b.getGrn().getId() : null,
                        b.getGrn() != null ? b.getGrn().getGrnNumber() : "-",
                        b.getSupplier() != null ? b.getSupplier().getName() : "N/A",
                        b.getOriginalPurchaseUnitPrice(),
                        b.getInventoryUnitCost(),
                        b.getReceivedQuantity(),
                        b.getSellingPriceAtReceipt()
                ))
                .toList();

        return new ProductPriceHistoryResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getSellingPrice(),
                history
        );
    }

    @Transactional(readOnly = true)
    public void exportStockReportCsv(
            String search,
            Long supplierId,
            boolean lowStockOnly,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest,
            OutputStream outputStream
    ) throws IOException {
        User actor = resolveActor(currentUser);
        if (!actor.isAdmin()) {
            throw new ApiException("Only administrators can export stock valuation reports.", HttpStatus.FORBIDDEN);
        }
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        // UTF-8 BOM for Excel compatibility
        outputStream.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        String header = CsvExportUtils.toCsvLine(
                "Branch Code",
                "SKU / Code",
                "Product Name",
                "UOM",
                "Preferred Supplier",
                "Selling Price (LKR)",
                "Available Stock",
                "Min Stock Alert",
                "Inventory Value (LKR)",
                "Stock Status"
        );
        outputStream.write(header.getBytes(StandardCharsets.UTF_8));

        String trimmedSearch = trimToNull(search);
        int pageIndex = 0;
        Page<Object[]> chunk;
        do {
            chunk = stockReportRepository.findBranchStockReport(
                    activeBranch.getId(),
                    trimmedSearch,
                    supplierId,
                    lowStockOnly,
                    PageRequest.of(pageIndex, 200)
            );
            for (Object[] row : chunk.getContent()) {
                StockReportItemDto item = mapRowToItemDto(row, true);
                String line = CsvExportUtils.toCsvLine(
                        activeBranch.getBranchCode(),
                        item.sku() != null ? item.sku() : "",
                        item.productName(),
                        item.uomCode() != null ? item.uomCode() : item.uomName(),
                        item.preferredSupplierName() != null ? item.preferredSupplierName() : "",
                        item.sellingPrice().toPlainString(),
                        item.availableStock().toPlainString(),
                        item.minStock().toPlainString(),
                        item.inventoryValue() != null ? item.inventoryValue().toPlainString() : "0.00",
                        item.stockStatus()
                );
                outputStream.write(line.getBytes(StandardCharsets.UTF_8));
            }
            outputStream.flush();
            pageIndex++;
        } while (chunk.hasNext());
    }

    private StockReportItemDto mapRowToItemDto(Object[] row, boolean includeValuation) {
        Long productId = toLong(row[0]);
        String sku = row[1] != null ? row[1].toString() : null;
        String productName = row[2] != null ? row[2].toString() : "";
        String uomName = row[3] != null ? row[3].toString() : "";
        String uomCode = row[4] != null ? row[4].toString() : null;
        Long preferredSupplierId = row[5] != null ? toLong(row[5]) : null;
        String preferredSupplierName = row[6] != null ? row[6].toString() : null;
        BigDecimal minStock = toBigDecimal(row[7], 2);
        BigDecimal maxStock = row[8] != null ? toBigDecimal(row[8], 2) : null;
        BigDecimal sellingPrice = toBigDecimal(row[9], 2);
        BigDecimal availableStock = toBigDecimal(row[10], 2);
        BigDecimal inventoryValue = includeValuation ? toBigDecimal(row[11], 2) : null;
        long activeBatchCount = toLong(row[12]);
        boolean isActive = toBoolean(row[13]);

        boolean lowStock = minStock.compareTo(BigDecimal.ZERO) > 0 && availableStock.compareTo(minStock) <= 0;
        String stockStatus;
        if (lowStock) {
            stockStatus = "Low Stock";
        } else if (availableStock.compareTo(BigDecimal.ZERO) > 0) {
            stockStatus = "In Stock";
        } else {
            stockStatus = "Out of Stock";
        }

        return new StockReportItemDto(
                productId,
                sku,
                productName,
                uomName,
                uomCode,
                preferredSupplierId,
                preferredSupplierName,
                minStock,
                maxStock,
                sellingPrice,
                availableStock,
                inventoryValue,
                activeBatchCount,
                lowStock,
                stockStatus,
                isActive
        );
    }

    private Branch requireActiveBranch(User actor, HttpServletRequest httpRequest) {
        Branch activeBranch = branchContextService.getActiveBranch(actor, httpRequest);
        if (activeBranch == null) {
            throw new ApiException("No active branch is selected or assigned to your account.", HttpStatus.FORBIDDEN);
        }
        if (!branchContextService.canAccessBranch(actor, activeBranch.getId())) {
            throw new ApiException("Unauthorized access to the selected branch.", HttpStatus.FORBIDDEN);
        }
        return activeBranch;
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ApiException("Authentication required.", HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ApiException("Authenticated user not found.", HttpStatus.UNAUTHORIZED));
    }

    private static long toLong(Object value) {
        if (value == null) return 0L;
        if (value instanceof Number num) return num.longValue();
        return Long.parseLong(value.toString());
    }

    private static boolean toBoolean(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean b) return b;
        if (value instanceof Number num) return num.intValue() != 0;
        return Boolean.parseBoolean(value.toString());
    }

    private static BigDecimal toBigDecimal(Object value, int scale) {
        if (value == null) return BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
        if (value instanceof BigDecimal bd) return bd.setScale(scale, RoundingMode.HALF_UP);
        return new BigDecimal(value.toString()).setScale(scale, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static void validateSortFields(Pageable pageable) {
        if (pageable == null || pageable.getSort().isUnsorted()) {
            return;
        }
        java.util.Set<String> allowed = java.util.Set.of("name", "sku", "availableStock", "minStock", "sellingPrice");
        pageable.getSort().forEach(order -> {
            if (!allowed.contains(order.getProperty())) {
                throw new ApiException(
                        String.format("Sorting by '%s' is not supported.", order.getProperty()),
                        HttpStatus.BAD_REQUEST
                );
            }
        });
    }
}
