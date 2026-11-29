package com.autocare.inventory.stock.entity;

import com.autocare.branch.entity.Branch;
import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.grn.entity.GoodsReceivedNoteItem;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.supplier.entity.Supplier;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Branch-scoped FIFO inventory lot created when a Goods Received Note is confirmed.
 */
@Entity
@Table(name = "stock_batches")
@EntityListeners(AuditingEntityListener.class)
public class StockBatch {

    public static final String STATUS_ACTIVE = "active";
    public static final String STATUS_EXHAUSTED = "exhausted";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "batch_number", nullable = false, unique = true, length = 64)
    private String batchNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grn_id", nullable = false)
    private GoodsReceivedNote grn;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grn_item_id", nullable = false, unique = true)
    private GoodsReceivedNoteItem grnItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    @Column(name = "supplier_lot_number", length = 100)
    private String supplierLotNumber;

    @Column(name = "received_quantity", nullable = false, precision = 10, scale = 2)
    private BigDecimal receivedQuantity;

    @Column(name = "free_quantity", nullable = false, precision = 10, scale = 2)
    private BigDecimal freeQuantity = BigDecimal.ZERO;

    @Column(name = "remaining_quantity", nullable = false, precision = 10, scale = 2)
    private BigDecimal remainingQuantity;

    @Column(name = "original_purchase_unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal originalPurchaseUnitPrice;

    @Column(name = "inventory_unit_cost", nullable = false, precision = 12, scale = 4)
    private BigDecimal inventoryUnitCost;

    @Column(name = "selling_price_at_receipt", precision = 12, scale = 2)
    private BigDecimal sellingPriceAtReceipt;

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StockBatch() {
    }

    public Long getId() {
        return id;
    }

    public String getBatchNumber() {
        return batchNumber;
    }

    public void setBatchNumber(String batchNumber) {
        this.batchNumber = batchNumber;
    }

    public Branch getBranch() {
        return branch;
    }

    public void setBranch(Branch branch) {
        this.branch = branch;
    }

    public GoodsReceivedNote getGrn() {
        return grn;
    }

    public void setGrn(GoodsReceivedNote grn) {
        this.grn = grn;
    }

    public GoodsReceivedNoteItem getGrnItem() {
        return grnItem;
    }

    public void setGrnItem(GoodsReceivedNoteItem grnItem) {
        this.grnItem = grnItem;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public void setSupplier(Supplier supplier) {
        this.supplier = supplier;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public void setPurchaseDate(LocalDate purchaseDate) {
        this.purchaseDate = purchaseDate;
    }

    public String getSupplierLotNumber() {
        return supplierLotNumber;
    }

    public void setSupplierLotNumber(String supplierLotNumber) {
        this.supplierLotNumber = supplierLotNumber;
    }

    public BigDecimal getReceivedQuantity() {
        return receivedQuantity;
    }

    public void setReceivedQuantity(BigDecimal receivedQuantity) {
        this.receivedQuantity = receivedQuantity;
    }

    public BigDecimal getFreeQuantity() {
        return freeQuantity;
    }

    public void setFreeQuantity(BigDecimal freeQuantity) {
        this.freeQuantity = freeQuantity;
    }

    public BigDecimal getRemainingQuantity() {
        return remainingQuantity;
    }

    public void setRemainingQuantity(BigDecimal remainingQuantity) {
        this.remainingQuantity = remainingQuantity;
    }

    public BigDecimal getOriginalPurchaseUnitPrice() {
        return originalPurchaseUnitPrice;
    }

    public void setOriginalPurchaseUnitPrice(BigDecimal originalPurchaseUnitPrice) {
        this.originalPurchaseUnitPrice = originalPurchaseUnitPrice;
    }

    public BigDecimal getInventoryUnitCost() {
        return inventoryUnitCost;
    }

    public void setInventoryUnitCost(BigDecimal inventoryUnitCost) {
        this.inventoryUnitCost = inventoryUnitCost;
    }

    public BigDecimal getSellingPriceAtReceipt() {
        return sellingPriceAtReceipt;
    }

    public void setSellingPriceAtReceipt(BigDecimal sellingPriceAtReceipt) {
        this.sellingPriceAtReceipt = sellingPriceAtReceipt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
