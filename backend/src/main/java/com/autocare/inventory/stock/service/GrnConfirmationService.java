package com.autocare.inventory.stock.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.grn.dto.GrnDto;
import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.grn.entity.GoodsReceivedNoteItem;
import com.autocare.inventory.grn.repository.GoodsReceivedNoteRepository;
import com.autocare.inventory.grn.service.GrnQuantityValidator;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.stock.dto.StockBatchDto;
import com.autocare.inventory.stock.entity.StockBatch;
import com.autocare.inventory.stock.entity.StockMovement;
import com.autocare.inventory.stock.repository.StockBatchRepository;
import com.autocare.inventory.stock.repository.StockMovementRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Atomically confirms a draft GRN, creates branch-scoped StockBatches with effective
 * BigDecimal unit costs, records positive grn_receipt StockMovements, and logs audit history.
 */
@Service
public class GrnConfirmationService {

    private static final DateTimeFormatter BATCH_YYMM = DateTimeFormatter.ofPattern("yyMM");
    private static final BigDecimal MAX_MONETARY_AMOUNT = new BigDecimal("9999999999.99");

    private final GoodsReceivedNoteRepository grnRepository;
    private final StockBatchRepository stockBatchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final BranchContextService branchContextService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public GrnConfirmationService(
            GoodsReceivedNoteRepository grnRepository,
            StockBatchRepository stockBatchRepository,
            StockMovementRepository stockMovementRepository,
            BranchContextService branchContextService,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.grnRepository = grnRepository;
        this.stockBatchRepository = stockBatchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.branchContextService = branchContextService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public GrnDto confirmGrn(Long grnId, CustomUserDetails currentUser, HttpServletRequest httpRequest) {
        User actor = resolveActor(currentUser);
        if (!actor.isAdmin()) {
            throw new ApiException("Only administrators can confirm GRNs and post stock into inventory.", HttpStatus.FORBIDDEN);
        }

        // Acquire pessimistic write lock on the GRN row to prevent concurrent double posting
        GoodsReceivedNote grn = grnRepository.findByIdWithDetailsForUpdate(grnId)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", grnId));

        if (!branchContextService.canAccessBranch(actor, grn.getBranch().getId())) {
            throw new ApiException("Unauthorized access to this branch's GRN.", HttpStatus.FORBIDDEN);
        }

        if (httpRequest != null) {
            HttpSession session = httpRequest.getSession(false);
            if (session != null && session.getAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY) != null) {
                Branch activeBranch = branchContextService.getActiveBranch(actor, httpRequest);
                if (activeBranch == null || !activeBranch.getId().equals(grn.getBranch().getId())) {
                    throw new ApiException("Switch to the GRN's branch before confirming it.", HttpStatus.FORBIDDEN);
                }
            }
        }

        if (!grn.isDraft()) {
            throw new ApiException(
                    String.format("GRN #%s has already been confirmed and posted to stock.", grn.getGrnNumber()),
                    HttpStatus.CONFLICT
            );
        }

        List<GoodsReceivedNoteItem> items = grn.getItems();
        if (items == null || items.isEmpty()) {
            throw new ApiException("Cannot confirm a GRN with no line items.", HttpStatus.BAD_REQUEST);
        }

        List<StockBatchDto> createdBatchDtos = new ArrayList<>();
        String yymm = grn.getReceivedDate().format(BATCH_YYMM);

        for (int index = 0; index < items.size(); index++) {
            GoodsReceivedNoteItem item = items.get(index);
            Product product = item.getProduct();
            if (product == null || product.getUom() == null) {
                throw new ApiException("GRN item is missing a valid product or unit of measurement.", HttpStatus.BAD_REQUEST);
            }

            BigDecimal purchaseQty = item.getPurchaseQuantity();
            BigDecimal freeQty = item.getFreeQuantity() != null ? item.getFreeQuantity() : BigDecimal.ZERO;
            BigDecimal unitPrice = item.getPurchaseUnitPrice();

            if (purchaseQty == null || purchaseQty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException("Purchased quantity must be greater than zero.", HttpStatus.BAD_REQUEST);
            }
            if (freeQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new ApiException("Free quantity cannot be negative.", HttpStatus.BAD_REQUEST);
            }
            if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw new ApiException("Purchase unit price cannot be negative.", HttpStatus.BAD_REQUEST);
            }

            GrnQuantityValidator.validateForProduct(product, purchaseQty, freeQty);

            BigDecimal physicalQuantity = purchaseQty.add(freeQty).setScale(2, RoundingMode.HALF_UP);
            if (physicalQuantity.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException("Physical received quantity must be greater than zero.", HttpStatus.BAD_REQUEST);
            }

            BigDecimal lineTotal = purchaseQty.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            if (lineTotal.compareTo(MAX_MONETARY_AMOUNT) > 0) {
                throw new ApiException("Line total exceeds maximum supported monetary precision.", HttpStatus.BAD_REQUEST);
            }

            BigDecimal inventoryUnitCost = lineTotal.divide(physicalQuantity, 4, RoundingMode.HALF_UP);

            String batchNumber = generateUniqueBatchNumber(yymm, grn.getId(), index + 1);

            StockBatch batch = new StockBatch();
            batch.setBatchNumber(batchNumber);
            batch.setBranch(grn.getBranch());
            batch.setGrn(grn);
            batch.setGrnItem(item);
            batch.setProduct(product);
            batch.setSupplier(grn.getSupplier());
            batch.setPurchaseDate(grn.getReceivedDate());
            batch.setReceivedQuantity(physicalQuantity);
            batch.setFreeQuantity(freeQty.setScale(2, RoundingMode.HALF_UP));
            batch.setRemainingQuantity(physicalQuantity);
            batch.setOriginalPurchaseUnitPrice(unitPrice.setScale(2, RoundingMode.HALF_UP));
            batch.setInventoryUnitCost(inventoryUnitCost);
            batch.setSellingPriceAtReceipt(item.getSellingPriceSnapshot());
            batch.setStatus(StockBatch.STATUS_ACTIVE);

            StockBatch savedBatch = stockBatchRepository.saveAndFlush(batch);

            StockMovement receiptMovement = new StockMovement();
            receiptMovement.setBranch(grn.getBranch());
            receiptMovement.setProduct(product);
            receiptMovement.setStockBatch(savedBatch);
            receiptMovement.setMovementType(StockMovement.TYPE_GRN_RECEIPT);
            receiptMovement.setQuantity(physicalQuantity);
            receiptMovement.setUnitCost(inventoryUnitCost);
            receiptMovement.setReferenceType(StockMovement.REF_GRN);
            receiptMovement.setReferenceId(grn.getId());
            receiptMovement.setNotes(String.format(
                    "Stock receipt from GRN #%s (Batch %s)",
                    grn.getGrnNumber(),
                    batchNumber
            ));
            receiptMovement.setCreatedBy(actor);

            stockMovementRepository.saveAndFlush(receiptMovement);
            createdBatchDtos.add(StockBatchDto.fromEntity(savedBatch, true));
        }

        grn.setStatus(GoodsReceivedNote.STATUS_CONFIRMED);
        grn.setPostedAt(Instant.now());
        grn.setPostedBy(actor);
        GoodsReceivedNote confirmedGrn = grnRepository.saveAndFlush(grn);

        auditService.log(
                actor,
                "GRN_CONFIRMED",
                "Purchasing (GRN)",
                String.format(
                        "Confirmed GRN #%s in branch '%s' and posted %d stock batch(es).",
                        confirmedGrn.getGrnNumber(),
                        confirmedGrn.getBranch().getBranchName(),
                        createdBatchDtos.size()
                ),
                httpRequest
        );

        return GrnDto.fromDetailEntity(confirmedGrn, createdBatchDtos);
    }

    private String generateUniqueBatchNumber(String yymm, Long grnId, int position) {
        String base = String.format("B%s-%04d-%03d", yymm, grnId, position);
        String candidate = base;
        int suffix = 1;
        while (stockBatchRepository.existsByBatchNumber(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ApiException("Authentication required.", HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ApiException("Authenticated user not found.", HttpStatus.UNAUTHORIZED));
    }
}
