package com.autocare.inventory.report.repository;

import com.autocare.inventory.product.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

/**
 * Database-aggregated branch-scoped stock reporting queries.
 */
public interface StockReportRepository extends JpaRepository<Product, Long> {

    @Query(
            value = """
                    SELECT
                        p.id AS productId,
                        p.sku AS sku,
                        p.name AS productName,
                        u.name AS uomName,
                        u.code AS uomCode,
                        s.id AS preferredSupplierId,
                        s.name AS preferredSupplierName,
                        p.min_stock AS minStock,
                        p.max_stock AS maxStock,
                        p.selling_price AS sellingPrice,
                        COALESCE(SUM(b.remaining_quantity), 0) AS availableStock,
                        COALESCE(SUM(b.remaining_quantity * b.inventory_unit_cost), 0) AS inventoryValue,
                        COUNT(b.id) AS activeBatchCount,
                        p.is_active AS isActive
                    FROM products p
                    INNER JOIN units_of_measurement u ON u.id = p.uom_id
                    LEFT JOIN suppliers s ON s.id = p.preferred_supplier_id
                    LEFT JOIN stock_batches b
                        ON b.product_id = p.id
                       AND b.branch_id = :branchId
                       AND b.status = 'active'
                       AND b.remaining_quantity > 0
                    WHERE (:search IS NULL OR :search = ''
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(p.sku, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(s.name, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:supplierId IS NULL OR p.preferred_supplier_id = :supplierId)
                    GROUP BY
                        p.id, p.sku, p.name, u.name, u.code,
                        s.id, s.name, p.min_stock, p.max_stock,
                        p.selling_price, p.is_active
                    HAVING (:lowStockOnly = FALSE OR (p.min_stock > 0 AND COALESCE(SUM(b.remaining_quantity), 0) <= p.min_stock))
                    ORDER BY p.name ASC, p.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(*) FROM (
                        SELECT p.id
                        FROM products p
                        LEFT JOIN suppliers s ON s.id = p.preferred_supplier_id
                        LEFT JOIN stock_batches b
                            ON b.product_id = p.id
                           AND b.branch_id = :branchId
                           AND b.status = 'active'
                           AND b.remaining_quantity > 0
                        WHERE (:search IS NULL OR :search = ''
                               OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                               OR LOWER(COALESCE(p.sku, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                               OR LOWER(COALESCE(s.name, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                          AND (:supplierId IS NULL OR p.preferred_supplier_id = :supplierId)
                        GROUP BY p.id, p.min_stock
                        HAVING (:lowStockOnly = FALSE OR (p.min_stock > 0 AND COALESCE(SUM(b.remaining_quantity), 0) <= p.min_stock))
                    ) AS filtered_products
                    """,
            nativeQuery = true
    )
    Page<Object[]> findBranchStockReport(
            @Param("branchId") Long branchId,
            @Param("search") String search,
            @Param("supplierId") Long supplierId,
            @Param("lowStockOnly") boolean lowStockOnly,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT
                        p.id AS productId,
                        p.sku AS sku,
                        p.name AS productName,
                        u.name AS uomName,
                        u.code AS uomCode,
                        s.id AS preferredSupplierId,
                        s.name AS preferredSupplierName,
                        p.min_stock AS minStock,
                        p.max_stock AS maxStock,
                        p.selling_price AS sellingPrice,
                        COALESCE(SUM(b.remaining_quantity), 0) AS availableStock,
                        COALESCE(SUM(b.remaining_quantity * b.inventory_unit_cost), 0) AS inventoryValue,
                        COUNT(b.id) AS activeBatchCount,
                        p.is_active AS isActive
                    FROM products p
                    INNER JOIN units_of_measurement u ON u.id = p.uom_id
                    LEFT JOIN suppliers s ON s.id = p.preferred_supplier_id
                    LEFT JOIN stock_batches b
                        ON b.product_id = p.id
                       AND b.branch_id = :branchId
                       AND b.status = 'active'
                       AND b.remaining_quantity > 0
                    WHERE (:search IS NULL OR :search = ''
                           OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(p.sku, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(s.name, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:supplierId IS NULL OR p.preferred_supplier_id = :supplierId)
                    GROUP BY
                        p.id, p.sku, p.name, u.name, u.code,
                        s.id, s.name, p.min_stock, p.max_stock,
                        p.selling_price, p.is_active
                    HAVING (:lowStockOnly = FALSE OR (p.min_stock > 0 AND COALESCE(SUM(b.remaining_quantity), 0) <= p.min_stock))
                    ORDER BY p.name ASC, p.id ASC
                    """,
            nativeQuery = true
    )
    List<Object[]> findAllBranchStockReportForExport(
            @Param("branchId") Long branchId,
            @Param("search") String search,
            @Param("supplierId") Long supplierId,
            @Param("lowStockOnly") boolean lowStockOnly
    );

    @Query(
            value = """
                    SELECT
                        COUNT(*) AS totalProducts,
                        COALESCE(SUM(CASE WHEN t.min_stock > 0 AND t.avail <= t.min_stock THEN 1 ELSE 0 END), 0) AS lowStockCount,
                        COALESCE(SUM(CASE WHEN t.avail <= 0 THEN 1 ELSE 0 END), 0) AS outOfStockCount
                    FROM (
                        SELECT
                            p.id,
                            p.min_stock,
                            COALESCE(SUM(b.remaining_quantity), 0) AS avail
                        FROM products p
                        LEFT JOIN stock_batches b
                            ON b.product_id = p.id
                           AND b.branch_id = :branchId
                           AND b.status = 'active'
                           AND b.remaining_quantity > 0
                        GROUP BY p.id, p.min_stock
                    ) AS t
                    """,
            nativeQuery = true
    )
    List<Object[]> computeBranchStockSummaryCounts(@Param("branchId") Long branchId);

    @Query(
            value = """
                    SELECT COALESCE(SUM(b.remaining_quantity * b.inventory_unit_cost), 0)
                    FROM stock_batches b
                    WHERE b.branch_id = :branchId
                      AND b.status = 'active'
                      AND b.remaining_quantity > 0
                    """,
            nativeQuery = true
    )
    BigDecimal sumBranchInventoryValue(@Param("branchId") Long branchId);
}
