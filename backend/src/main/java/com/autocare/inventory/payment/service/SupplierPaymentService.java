package com.autocare.inventory.payment.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.grn.repository.GoodsReceivedNoteRepository;
import com.autocare.inventory.payment.dto.CreateSupplierPaymentRequest;
import com.autocare.inventory.payment.dto.ReverseSupplierPaymentRequest;
import com.autocare.inventory.payment.dto.SupplierPayableSummaryDto;
import com.autocare.inventory.payment.dto.SupplierPaymentDto;
import com.autocare.inventory.payment.dto.SupplierPaymentPageResponse;
import com.autocare.inventory.payment.entity.SupplierPayment;
import com.autocare.inventory.payment.repository.SupplierPaymentRepository;
import com.autocare.inventory.supplier.entity.Supplier;
import com.autocare.inventory.supplier.repository.SupplierRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Branch-scoped Accounts Payable service for recording supplier payments against confirmed GRNs,
 * preventing overpayments under concurrency, and executing Admin-only payment reversals.
 */
@Service
public class SupplierPaymentService {

    private final SupplierPaymentRepository paymentRepository;
    private final GoodsReceivedNoteRepository grnRepository;
    private final SupplierRepository supplierRepository;
    private final SupplierPaymentNumberService numberService;
    private final BranchContextService branchContextService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public SupplierPaymentService(
            SupplierPaymentRepository paymentRepository,
            GoodsReceivedNoteRepository grnRepository,
            SupplierRepository supplierRepository,
            SupplierPaymentNumberService numberService,
            BranchContextService branchContextService,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.paymentRepository = paymentRepository;
        this.grnRepository = grnRepository;
        this.supplierRepository = supplierRepository;
        this.numberService = numberService;
        this.branchContextService = branchContextService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public SupplierPaymentDto recordPayment(
            Long grnId,
            CreateSupplierPaymentRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        if (!actor.isAdmin()) {
            throw new ApiException("Only administrators can record supplier payments.", HttpStatus.FORBIDDEN);
        }

        // Pessimistic write lock on GRN row prevents concurrent overpayments
        GoodsReceivedNote grn = grnRepository.findByIdWithDetailsForUpdate(grnId)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", grnId));

        verifyBranchAccessAndSession(actor, grn.getBranch().getId(), httpRequest);

        if (!GoodsReceivedNote.STATUS_CONFIRMED.equalsIgnoreCase(grn.getStatus())) {
            throw new ApiException(
                    String.format("GRN #%s is still a draft. Confirm the GRN before recording payments.", grn.getGrnNumber()),
                    HttpStatus.CONFLICT
            );
        }

        BigDecimal totalAmount = (grn.getTotalAmount() != null ? grn.getTotalAmount() : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        // Locking query forces a current read in MySQL InnoDB REPEATABLE_READ
        BigDecimal paidAmount = paymentRepository.findCompletedByGrnIdForUpdate(grn.getId()).stream()
                .map(SupplierPayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = totalAmount.subtract(paidAmount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(
                    String.format("GRN #%s is already fully paid.", grn.getGrnNumber()),
                    HttpStatus.CONFLICT
            );
        }

        BigDecimal paymentAmount = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (paymentAmount.compareTo(outstanding) > 0) {
            throw new ApiException(
                    String.format(
                            "Payment amount (LKR %s) cannot exceed the outstanding balance of LKR %s.",
                            paymentAmount.toPlainString(),
                            outstanding.toPlainString()
                    ),
                    HttpStatus.CONFLICT
            );
        }

        String paymentNumber = numberService.generateNextPaymentNumber(request.paymentDate());

        SupplierPayment payment = new SupplierPayment();
        payment.setPaymentNumber(paymentNumber);
        payment.setBranch(grn.getBranch());
        payment.setSupplier(grn.getSupplier());
        payment.setGrn(grn);
        payment.setPaymentDate(request.paymentDate());
        payment.setAmount(paymentAmount);
        payment.setPaymentMethod(request.paymentMethod().trim().toLowerCase());
        payment.setReferenceNumber(trimToNull(request.referenceNumber()));
        payment.setNotes(trimToNull(request.notes()));
        payment.setStatus(SupplierPayment.STATUS_COMPLETED);
        payment.setCreatedBy(actor);

        SupplierPayment saved = paymentRepository.saveAndFlush(payment);

        auditService.log(
                actor,
                "SUPPLIER_PAYMENT_RECORDED",
                "Purchasing (AP)",
                String.format(
                        "Recorded supplier payment %s of LKR %s for GRN #%s (%s) via %s.",
                        paymentNumber,
                        paymentAmount.toPlainString(),
                        grn.getGrnNumber(),
                        grn.getSupplier().getName(),
                        saved.getPaymentMethod()
                ),
                httpRequest
        );

        return SupplierPaymentDto.fromEntity(saved);
    }

    @Transactional
    public SupplierPaymentDto reversePayment(
            Long paymentId,
            ReverseSupplierPaymentRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        if (!actor.isAdmin()) {
            throw new ApiException("Only administrators can reverse supplier payments.", HttpStatus.FORBIDDEN);
        }

        // Lock parent GRN first to maintain identical lock order (GRN -> Payment) with recordPayment()
        Long grnId = paymentRepository.findGrnIdByPaymentId(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("SupplierPayment", "id", paymentId));
        grnRepository.findByIdWithDetailsForUpdate(grnId)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", grnId));

        SupplierPayment payment = paymentRepository.findByIdWithDetailsForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("SupplierPayment", "id", paymentId));

        verifyBranchAccessAndSession(actor, payment.getBranch().getId(), httpRequest);

        if (request.expectedVersion() != null && !request.expectedVersion().equals(payment.getVersion())) {
            throw new ApiException(
                    "Payment record was modified by another request. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        if (payment.isReversed()) {
            throw new ApiException(
                    String.format("Payment %s has already been reversed.", payment.getPaymentNumber()),
                    HttpStatus.CONFLICT
            );
        }

        String reason = request.reversalReason().trim();
        payment.setStatus(SupplierPayment.STATUS_REVERSED);
        payment.setReversedAt(Instant.now());
        payment.setReversedBy(actor);
        payment.setReversalReason(reason);

        SupplierPayment saved = paymentRepository.saveAndFlush(payment);

        auditService.log(
                actor,
                "SUPPLIER_PAYMENT_REVERSED",
                "Purchasing (AP)",
                String.format(
                        "Reversed supplier payment %s of LKR %s for GRN #%s. Reason: %s",
                        saved.getPaymentNumber(),
                        saved.getAmount().toPlainString(),
                        saved.getGrn().getGrnNumber(),
                        reason
                ),
                httpRequest
        );

        return SupplierPaymentDto.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public SupplierPaymentPageResponse listPayments(
            String search,
            Long supplierId,
            String status,
            String paymentMethod,
            LocalDate dateFrom,
            LocalDate dateTo,
            Pageable pageable,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        String trimmedSearch = trimToNull(search);
        String trimmedStatus = trimToNull(status);
        String trimmedMethod = trimToNull(paymentMethod);

        Page<SupplierPaymentDto> page = paymentRepository.findFilteredByBranch(
                activeBranch.getId(),
                trimmedSearch,
                supplierId,
                trimmedStatus,
                trimmedMethod,
                dateFrom,
                dateTo,
                pageable
        ).map(SupplierPaymentDto::fromEntity);

        BigDecimal completedTotal = paymentRepository.sumCompletedAmountByBranchId(activeBranch.getId());
        long completedCount = paymentRepository.countByBranchIdAndStatusIgnoreCase(
                activeBranch.getId(), SupplierPayment.STATUS_COMPLETED);
        long reversedCount = paymentRepository.countByBranchIdAndStatusIgnoreCase(
                activeBranch.getId(), SupplierPayment.STATUS_REVERSED);

        return SupplierPaymentPageResponse.of(page, completedTotal, completedCount, reversedCount);
    }

    @Transactional(readOnly = true)
    public SupplierPaymentDto getPaymentById(Long id, CustomUserDetails currentUser, HttpServletRequest httpRequest) {
        User actor = resolveActor(currentUser);
        SupplierPayment payment = paymentRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("SupplierPayment", "id", id));

        verifyBranchAccessAndSession(actor, payment.getBranch().getId(), httpRequest);
        return SupplierPaymentDto.fromEntity(payment);
    }

    @Transactional(readOnly = true)
    public List<SupplierPaymentDto> listPaymentsForGrn(Long grnId, CustomUserDetails currentUser, HttpServletRequest httpRequest) {
        User actor = resolveActor(currentUser);
        GoodsReceivedNote grn = grnRepository.findByIdWithDetails(grnId)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", grnId));

        verifyBranchAccessAndSession(actor, grn.getBranch().getId(), httpRequest);
        return paymentRepository.findByGrnIdWithDetails(grnId).stream()
                .map(SupplierPaymentDto::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public SupplierPayableSummaryDto getSupplierPayableSummary(
            Long supplierId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", "id", supplierId));

        BigDecimal confirmedTotal = paymentRepository.sumConfirmedGrnAmountByBranchAndSupplier(
                activeBranch.getId(), supplier.getId()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPaid = paymentRepository.sumCompletedAmountByBranchAndSupplier(
                activeBranch.getId(), supplier.getId()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = confirmedTotal.subtract(totalPaid).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        long confirmedCount = paymentRepository.countConfirmedGrnsByBranchAndSupplier(
                activeBranch.getId(), supplier.getId());

        List<SupplierPaymentDto> recentPayments = paymentRepository.findTopByBranchAndSupplier(
                        activeBranch.getId(), supplier.getId(), PageRequest.of(0, 10))
                .stream()
                .map(SupplierPaymentDto::fromEntity)
                .toList();

        return new SupplierPayableSummaryDto(
                supplier.getId(),
                supplier.getName(),
                activeBranch.getId(),
                activeBranch.getBranchCode(),
                activeBranch.getBranchName(),
                confirmedTotal,
                totalPaid,
                outstanding,
                confirmedCount,
                recentPayments
        );
    }

    private void verifyBranchAccessAndSession(User actor, Long targetBranchId, HttpServletRequest httpRequest) {
        if (!branchContextService.canAccessBranch(actor, targetBranchId)) {
            throw new ApiException("Unauthorized access to this branch's supplier payments.", HttpStatus.FORBIDDEN);
        }
        if (httpRequest != null) {
            HttpSession session = httpRequest.getSession(false);
            if (session != null && session.getAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY) != null) {
                Branch activeBranch = branchContextService.getActiveBranch(actor, httpRequest);
                if (activeBranch == null || !activeBranch.getId().equals(targetBranchId)) {
                    throw new ApiException("Switch to the target branch before accessing its supplier payments.", HttpStatus.FORBIDDEN);
                }
            }
        }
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
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
