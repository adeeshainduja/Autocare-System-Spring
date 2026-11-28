package com.autocare.inventory.stock.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.grn.service.GrnQuantityValidator;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.product.repository.ProductRepository;
import com.autocare.inventory.stock.dto.FifoAllocationDto;
import com.autocare.inventory.stock.entity.StockBatch;
import com.autocare.inventory.stock.entity.StockMovement;
import com.autocare.inventory.stock.repository.StockBatchRepository;
import com.autocare.inventory.stock.repository.StockMovementRepository;
import com.autocare.user.entity.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Reusable branch-scoped FIFO stock issuance and controlled reversal engine.
 * Intended for internal service invocation by future Job Card and Direct Sale modules.
 */
@Service
public class FifoStockService {

    private final StockBatchRepository stockBatchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;
    private final BranchRepository branchRepository;
    private final BranchContextService branchContextService;
    private final AuditService auditService;

    public FifoStockService(
            StockBatchRepository stockBatchRepository,
            StockMovementRepository stockMovementRepository,
            ProductRepository productRepository,
            BranchRepository branchRepository,
            BranchContextService branchContextService,
            AuditService auditService
    ) {
        this.stockBatchRepository = stockBatchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.productRepository = productRepository;
        this.branchRepository = branchRepository;
        this.branchContextService = branchContextService;
        this.auditService = auditService;
    }

    @Transactional
    public FifoAllocationDto issueStockFifo(
            Long productId,
            Long branchId,
            BigDecimal quantityToIssue,
            String movementType,
            String referenceType,
            Long referenceId,
            User actor
    ) {
        if (quantityToIssue == null || quantityToIssue.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException("Quantity to issue must be greater than zero.", HttpStatus.BAD_REQUEST);
        }
        if (quantityToIssue.stripTrailingZeros().scale() > 2) {
            throw new ApiException("Quantity to issue supports at most 2 decimal places.", HttpStatus.BAD_REQUEST);
        }
        if (movementType == null || movementType.isBlank()) {
            throw new ApiException("Movement type is required.", HttpStatus.BAD_REQUEST);
        }
        if (referenceType == null || referenceType.isBlank() || referenceId == null) {
            throw new ApiException("A valid business reference is required for stock issuance.", HttpStatus.BAD_REQUEST);
        }

        Branch branch = branchRepository.findByIdAndIsActiveTrue(branchId)
                .orElseThrow(() -> new ApiException("Target branch is inactive or does not exist.", HttpStatus.BAD_REQUEST));
        if (actor != null && !branchContextService.canAccessBranch(actor, branch.getId())) {
            throw new ApiException("Unauthorized access to issue stock from this branch.", HttpStatus.FORBIDDEN);
        }

        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        BigDecimal normalizedQty = quantityToIssue.setScale(2, RoundingMode.HALF_UP);
        GrnQuantityValidator.validateForProduct(product, normalizedQty, null);

        // Lock eligible branch batches deterministically in FIFO order (purchase_date ASC, id ASC)
        List<StockBatch> batches = stockBatchRepository.findEligibleFifoBatchesForUpdate(branch.getId(), product.getId());
        BigDecimal totalAvailable = batches.stream()
                .map(StockBatch::getRemainingQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAvailable.compareTo(normalizedQty) < 0) {
            throw new ApiException(
                    String.format(
                            "Insufficient branch stock for '%s'. Requested: %s, Available: %s.",
                            product.getName(),
                            normalizedQty.toPlainString(),
                            totalAvailable.toPlainString()
                    ),
                    HttpStatus.CONFLICT
            );
        }

        BigDecimal remainingNeeded = normalizedQty;
        BigDecimal totalCost = BigDecimal.ZERO;
        List<FifoAllocationDto.BatchAllocation> allocations = new ArrayList<>();

        for (StockBatch batch : batches) {
            if (remainingNeeded.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            BigDecimal availableInBatch = batch.getRemainingQuantity();
            BigDecimal deduct = availableInBatch.min(remainingNeeded).setScale(2, RoundingMode.HALF_UP);
            BigDecimal newRemaining = availableInBatch.subtract(deduct).setScale(2, RoundingMode.HALF_UP);

            batch.setRemainingQuantity(newRemaining);
            batch.setStatus(newRemaining.compareTo(BigDecimal.ZERO) <= 0
                    ? StockBatch.STATUS_EXHAUSTED
                    : StockBatch.STATUS_ACTIVE);
            stockBatchRepository.saveAndFlush(batch);

            BigDecimal lineCost = deduct.multiply(batch.getInventoryUnitCost()).setScale(4, RoundingMode.HALF_UP);
            totalCost = totalCost.add(lineCost);
            remainingNeeded = remainingNeeded.subtract(deduct).setScale(2, RoundingMode.HALF_UP);

            StockMovement movement = new StockMovement();
            movement.setBranch(branch);
            movement.setProduct(product);
            movement.setStockBatch(batch);
            movement.setMovementType(movementType.trim());
            movement.setQuantity(deduct.negate());
            movement.setUnitCost(batch.getInventoryUnitCost());
            movement.setReferenceType(referenceType.trim());
            movement.setReferenceId(referenceId);
            movement.setNotes(String.format("FIFO issue from Batch %s", batch.getBatchNumber()));
            movement.setCreatedBy(actor);
            StockMovement savedMovement = stockMovementRepository.saveAndFlush(movement);

            allocations.add(new FifoAllocationDto.BatchAllocation(
                    savedMovement.getId(),
                    batch.getId(),
                    batch.getBatchNumber(),
                    deduct,
                    batch.getInventoryUnitCost(),
                    lineCost,
                    newRemaining
            ));
        }

        if (actor != null) {
            auditService.log(
                    actor,
                    "STOCK_ISSUED",
                    "Inventory (FIFO)",
                    String.format(
                            "Issued %s of '%s' from branch '%s' (%s #%d).",
                            normalizedQty.toPlainString(),
                            product.getName(),
                            branch.getBranchName(),
                            referenceType,
                            referenceId
                    ),
                    null
            );
        }

        return new FifoAllocationDto(
                product.getId(),
                branch.getId(),
                normalizedQty,
                totalCost.setScale(2, RoundingMode.HALF_UP),
                allocations
        );
    }

    @Transactional
    public List<StockMovement> reverseStockFifo(
            List<FifoAllocationDto.ReversalItem> reversals,
            Long branchId,
            String referenceType,
            Long referenceId,
            User actor,
            String reason
    ) {
        if (reversals == null || reversals.isEmpty()) {
            throw new ApiException("At least one allocation reversal item is required.", HttpStatus.BAD_REQUEST);
        }
        if (referenceType == null || referenceType.isBlank() || referenceId == null) {
            throw new ApiException("A valid business reference is required for stock reversal.", HttpStatus.BAD_REQUEST);
        }

        Branch branch = branchRepository.findByIdAndIsActiveTrue(branchId)
                .orElseThrow(() -> new ApiException("Target branch is inactive or does not exist.", HttpStatus.BAD_REQUEST));
        if (actor != null && !branchContextService.canAccessBranch(actor, branch.getId())) {
            throw new ApiException("Unauthorized access to reverse stock in this branch.", HttpStatus.FORBIDDEN);
        }

        // Deterministic ordering by issueMovementId avoids lock-order deadlocks under concurrency
        List<FifoAllocationDto.ReversalItem> ordered = reversals.stream()
                .sorted(Comparator.comparing(FifoAllocationDto.ReversalItem::issueMovementId))
                .toList();

        List<StockMovement> createdReversals = new ArrayList<>();
        String effectiveReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Controlled FIFO reversal";

        for (FifoAllocationDto.ReversalItem item : ordered) {
            if (item.issueMovementId() == null || item.quantity() == null || item.quantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException("Reversal movement ID and positive quantity are required.", HttpStatus.BAD_REQUEST);
            }

            BigDecimal requestedQty = item.quantity().setScale(2, RoundingMode.HALF_UP);

            StockMovement originalIssue = stockMovementRepository.findByIdForUpdate(item.issueMovementId())
                    .orElseThrow(() -> new ResourceNotFoundException("StockMovement", "id", item.issueMovementId()));

            if (originalIssue.getQuantity().compareTo(BigDecimal.ZERO) >= 0
                    || StockMovement.TYPE_GRN_RECEIPT.equalsIgnoreCase(originalIssue.getMovementType())
                    || StockMovement.TYPE_ISSUE_REVERSAL.equalsIgnoreCase(originalIssue.getMovementType())) {
                throw new ApiException("Target movement is not a reversible stock issue.", HttpStatus.BAD_REQUEST);
            }

            if (!originalIssue.getBranch().getId().equals(branch.getId())) {
                throw new ApiException("Cannot reverse a stock issue belonging to another branch.", HttpStatus.FORBIDDEN);
            }

            if (originalIssue.getStockBatch() == null) {
                throw new ApiException("Original stock issue is missing batch linkage.", HttpStatus.BAD_REQUEST);
            }

            StockBatch batch = stockBatchRepository.findByIdForUpdate(originalIssue.getStockBatch().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("StockBatch", "id", originalIssue.getStockBatch().getId()));

            if (!batch.getBranch().getId().equals(branch.getId())) {
                throw new ApiException("Batch branch mismatch during reversal.", HttpStatus.FORBIDDEN);
            }

            BigDecimal alreadyReversed = stockMovementRepository.sumReversedQuantityForIssueMovement(originalIssue.getId());
            BigDecimal originalIssuedQty = originalIssue.getQuantity().abs();
            BigDecimal eligibleRemaining = originalIssuedQty.subtract(alreadyReversed).setScale(2, RoundingMode.HALF_UP);

            if (requestedQty.compareTo(eligibleRemaining) > 0) {
                throw new ApiException(
                        String.format(
                                "Reversal quantity (%s) exceeds eligible remaining issued quantity (%s) for movement #%d.",
                                requestedQty.toPlainString(),
                                eligibleRemaining.toPlainString(),
                                originalIssue.getId()
                        ),
                        HttpStatus.CONFLICT
                );
            }

            BigDecimal newRemaining = batch.getRemainingQuantity().add(requestedQty).setScale(2, RoundingMode.HALF_UP);
            if (newRemaining.compareTo(batch.getReceivedQuantity()) > 0) {
                throw new ApiException(
                        "Reversal would cause remaining quantity to exceed original batch received quantity.",
                        HttpStatus.CONFLICT
                );
            }

            batch.setRemainingQuantity(newRemaining);
            batch.setStatus(StockBatch.STATUS_ACTIVE);
            stockBatchRepository.saveAndFlush(batch);

            StockMovement reversal = new StockMovement();
            reversal.setBranch(branch);
            reversal.setProduct(batch.getProduct());
            reversal.setStockBatch(batch);
            reversal.setMovementType(StockMovement.TYPE_ISSUE_REVERSAL);
            reversal.setQuantity(requestedQty);
            reversal.setUnitCost(batch.getInventoryUnitCost());
            reversal.setReferenceType(referenceType.trim());
            reversal.setReferenceId(referenceId);
            reversal.setReversedMovement(originalIssue);
            reversal.setNotes(String.format("Stock reversal: %s (Restored to Batch %s)", effectiveReason, batch.getBatchNumber()));
            reversal.setCreatedBy(actor);
            createdReversals.add(stockMovementRepository.saveAndFlush(reversal));
        }

        if (actor != null) {
            auditService.log(
                    actor,
                    "STOCK_ISSUE_REVERSED",
                    "Inventory (FIFO)",
                    String.format(
                            "Reversed %d FIFO allocation(s) in branch '%s' (%s #%d): %s",
                            createdReversals.size(),
                            branch.getBranchName(),
                            referenceType,
                            referenceId,
                            effectiveReason
                    ),
                    null
            );
        }

        return createdReversals;
    }
}
