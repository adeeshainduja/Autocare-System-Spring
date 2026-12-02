package com.autocare.inventory.grn.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.grn.dto.CreateGrnItemRequest;
import com.autocare.inventory.grn.dto.CreateGrnRequest;
import com.autocare.inventory.grn.dto.GrnDto;
import com.autocare.inventory.grn.dto.GrnPageResponse;
import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.grn.entity.GoodsReceivedNoteItem;
import com.autocare.inventory.grn.repository.GoodsReceivedNoteRepository;
import com.autocare.inventory.payment.dto.SupplierPaymentDto;
import com.autocare.inventory.payment.repository.SupplierPaymentRepository;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.product.repository.ProductRepository;
import com.autocare.inventory.stock.dto.StockBatchDto;
import com.autocare.inventory.stock.repository.StockBatchRepository;
import com.autocare.inventory.supplier.entity.Supplier;
import com.autocare.inventory.supplier.repository.SupplierRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Business logic for Goods Received Notes (GRN) draft workflow (Phase 5.3).
 * Enforces branch context isolation, active supplier/product validation,
 * UOM quantity rules, server-calculated BigDecimal totals, and Admin-only draft deletion.
 */
@Service
public class GrnService {

    private final GoodsReceivedNoteRepository grnRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final BranchContextService branchContextService;
    private final GrnNumberService grnNumberService;
    private final LocalGrnAttachmentStorage attachmentStorage;
    private final StockBatchRepository stockBatchRepository;
    private final SupplierPaymentRepository supplierPaymentRepository;
    private final AuditService auditService;

    public GrnService(
            GoodsReceivedNoteRepository grnRepository,
            SupplierRepository supplierRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            BranchContextService branchContextService,
            GrnNumberService grnNumberService,
            LocalGrnAttachmentStorage attachmentStorage,
            StockBatchRepository stockBatchRepository,
            SupplierPaymentRepository supplierPaymentRepository,
            AuditService auditService
    ) {
        this.grnRepository = grnRepository;
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.branchContextService = branchContextService;
        this.grnNumberService = grnNumberService;
        this.attachmentStorage = attachmentStorage;
        this.stockBatchRepository = stockBatchRepository;
        this.supplierPaymentRepository = supplierPaymentRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public GrnPageResponse listGrns(
            String search,
            Long supplierId,
            String status,
            LocalDate dateFrom,
            LocalDate dateTo,
            Pageable pageable,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        String trimmedSearch = search != null ? search.trim() : null;
        String trimmedStatus = status != null ? status.trim().toLowerCase() : null;
        if (trimmedStatus != null && !trimmedStatus.isEmpty()
                && !GoodsReceivedNote.STATUS_DRAFT.equals(trimmedStatus)
                && !GoodsReceivedNote.STATUS_CONFIRMED.equals(trimmedStatus)) {
            trimmedStatus = null;
        }

        Page<GoodsReceivedNote> rawPage = grnRepository.findFilteredByBranch(
                activeBranch.getId(),
                trimmedSearch,
                supplierId,
                trimmedStatus,
                dateFrom,
                dateTo,
                pageable
        );

        List<Long> confirmedGrnIds = rawPage.getContent().stream()
                .filter(g -> GoodsReceivedNote.STATUS_CONFIRMED.equalsIgnoreCase(g.getStatus()))
                .map(GoodsReceivedNote::getId)
                .toList();

        java.util.Map<Long, BigDecimal> paidByGrnId = new java.util.HashMap<>();
        if (!confirmedGrnIds.isEmpty()) {
            for (Object[] row : supplierPaymentRepository.sumCompletedAmountsByGrnIds(confirmedGrnIds)) {
                Long gId = ((Number) row[0]).longValue();
                BigDecimal sum = row[1] instanceof BigDecimal bd ? bd : new BigDecimal(row[1].toString());
                paidByGrnId.put(gId, sum);
            }
        }

        Page<GrnDto> page = rawPage.map(grn ->
                GrnDto.fromSummaryEntity(grn, paidByGrnId.getOrDefault(grn.getId(), BigDecimal.ZERO))
        );

        long totalCount = grnRepository.countByBranchId(activeBranch.getId());
        long draftCount = grnRepository.countByBranchIdAndStatusIgnoreCase(activeBranch.getId(), GoodsReceivedNote.STATUS_DRAFT);
        BigDecimal confirmedTotalValue = grnRepository.sumTotalAmountByBranchIdAndStatus(
                activeBranch.getId(),
                GoodsReceivedNote.STATUS_CONFIRMED
        );

        return GrnPageResponse.of(page, totalCount, draftCount, confirmedTotalValue);
    }

    @Transactional(readOnly = true)
    public GrnDto getGrnById(Long id, CustomUserDetails currentUser) {
        User actor = resolveActor(currentUser);
        GoodsReceivedNote grn = grnRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", id));

        if (!branchContextService.canAccessBranch(actor, grn.getBranch().getId())) {
            throw new ApiException("Unauthorized access to this branch's GRN.", HttpStatus.FORBIDDEN);
        }

        boolean isConfirmed = GoodsReceivedNote.STATUS_CONFIRMED.equalsIgnoreCase(grn.getStatus());
        List<StockBatchDto> batches = isConfirmed
                ? stockBatchRepository.findByGrnIdWithDetails(grn.getId()).stream()
                .map(b -> StockBatchDto.fromEntity(b, actor.isAdmin()))
                .toList()
                : List.<StockBatchDto>of();

        BigDecimal paidAmount = isConfirmed
                ? supplierPaymentRepository.sumCompletedAmountByGrnId(grn.getId())
                : BigDecimal.ZERO;
        List<SupplierPaymentDto> payments = isConfirmed
                ? supplierPaymentRepository.findByGrnIdWithDetails(grn.getId()).stream()
                .map(SupplierPaymentDto::fromEntity)
                .toList()
                : List.<SupplierPaymentDto>of();

        return GrnDto.fromDetailEntity(grn, batches, paidAmount, payments);
    }

    @Transactional
    public GrnDto createDraftGrn(
            CreateGrnRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        Supplier supplier = supplierRepository.findById(request.supplierId())
                .orElseThrow(() -> new ApiException("The selected supplier does not exist.", HttpStatus.BAD_REQUEST));
        if (!supplier.isActive()) {
            throw new ApiException("The selected supplier is inactive and cannot be used on a new GRN.", HttpStatus.BAD_REQUEST);
        }

        String grnNumber = grnNumberService.generateNextGrnNumber(request.receivedDate());

        GoodsReceivedNote grn = new GoodsReceivedNote();
        grn.setGrnNumber(grnNumber);
        grn.setBranch(activeBranch);
        grn.setSupplier(supplier);
        grn.setSupplierInvoiceNumber(trimToNull(request.supplierInvoiceNumber()));
        grn.setReceivedDate(request.receivedDate());
        grn.setStatus(GoodsReceivedNote.STATUS_DRAFT);
        grn.setNotes(trimToNull(request.notes()));
        grn.setCreatedBy(actor);

        BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (CreateGrnItemRequest itemReq : request.items()) {
            Product product = productRepository.findByIdWithDetails(itemReq.productId())
                    .orElseThrow(() -> new ApiException("Selected product does not exist.", HttpStatus.BAD_REQUEST));
            if (!product.isActive()) {
                throw new ApiException(
                        String.format("Product '%s' is inactive and cannot be added to a GRN.", product.getName()),
                        HttpStatus.BAD_REQUEST
                );
            }

            BigDecimal purchaseQty = itemReq.purchaseQuantity().setScale(2, RoundingMode.HALF_UP);
            BigDecimal freeQty = (itemReq.freeQuantity() != null ? itemReq.freeQuantity() : BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal unitPrice = itemReq.purchaseUnitPrice().setScale(2, RoundingMode.HALF_UP);

            GrnQuantityValidator.validateForProduct(product, purchaseQty, freeQty);

            BigDecimal lineTotal = purchaseQty.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);

            GoodsReceivedNoteItem item = new GoodsReceivedNoteItem();
            item.setProduct(product);
            item.setPurchaseQuantity(purchaseQty);
            item.setFreeQuantity(freeQty);
            item.setPurchaseUnitPrice(unitPrice);
            item.setSellingPriceSnapshot(
                    itemReq.sellingPriceSnapshot() != null
                            ? itemReq.sellingPriceSnapshot().setScale(2, RoundingMode.HALF_UP)
                            : null
            );
            item.setLineTotal(lineTotal);

            grn.addItem(item);
            totalAmount = totalAmount.add(lineTotal);
        }

        grn.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));

        GoodsReceivedNote saved = grnRepository.saveAndFlush(grn);

        auditService.log(
                actor,
                "CREATE",
                "Purchasing (GRN)",
                String.format(
                        "Drafted GRN #%s for branch '%s' totaling LKR %s.",
                        saved.getGrnNumber(),
                        activeBranch.getBranchName(),
                        saved.getTotalAmount().toPlainString()
                ),
                httpRequest
        );

        return GrnDto.fromDetailEntity(saved);
    }

    @Transactional
    public void deleteDraftGrn(
            Long id,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        if (!actor.isAdmin()) {
            throw new ApiException("Only administrators can delete draft GRNs.", HttpStatus.FORBIDDEN);
        }

        GoodsReceivedNote grn = grnRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", id));

        if (!branchContextService.canAccessBranch(actor, grn.getBranch().getId())) {
            throw new ApiException("Unauthorized access to this branch's GRN.", HttpStatus.FORBIDDEN);
        }

        if (!grn.isDraft()) {
            throw new ApiException(
                    "Confirmed GRNs cannot be deleted as they represent permanent stock and financial ledger records.",
                    HttpStatus.CONFLICT
            );
        }

        String grnNumber = grn.getGrnNumber();
        String attachmentKey = grn.getInvoiceAttachment();

        grnRepository.delete(grn);
        grnRepository.flush();

        if (attachmentKey != null && !attachmentKey.isBlank() && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    attachmentStorage.deleteQuietly(attachmentKey);
                }
            });
        }

        auditService.log(
                actor,
                "DELETE",
                "Purchasing (GRN)",
                "Discarded draft GRN #" + grnNumber + ".",
                httpRequest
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

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
