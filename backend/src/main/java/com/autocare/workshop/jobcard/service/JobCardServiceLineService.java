package com.autocare.workshop.jobcard.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.service.dto.ServicePriceResolutionDto;
import com.autocare.masterdata.service.entity.ServiceVehiclePrice;
import com.autocare.masterdata.service.entity.WorkshopService;
import com.autocare.masterdata.service.repository.ServiceRepository;
import com.autocare.masterdata.service.repository.ServiceVehiclePriceRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import com.autocare.workshop.jobcard.dto.AddJobCardServiceRequest;
import com.autocare.workshop.jobcard.dto.JobCardDto;
import com.autocare.workshop.jobcard.dto.UpdateJobCardServiceRequest;
import com.autocare.workshop.jobcard.entity.JobCard;
import com.autocare.workshop.jobcard.entity.JobCardServiceItem;
import com.autocare.workshop.jobcard.repository.JobCardRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Manages Job Card Service / Labor lines: vehicle-type price lookup, historical snapshots,
 * admin-restricted price overrides, quantity updates, and server-side BigDecimal total recalculation.
 */
@Service
public class JobCardServiceLineService {

    private final JobCardRepository jobCardRepository;
    private final ServiceRepository serviceRepository;
    private final ServiceVehiclePriceRepository serviceVehiclePriceRepository;
    private final UserRepository userRepository;
    private final BranchContextService branchContextService;
    private final AuditService auditService;

    public JobCardServiceLineService(
            JobCardRepository jobCardRepository,
            ServiceRepository serviceRepository,
            ServiceVehiclePriceRepository serviceVehiclePriceRepository,
            UserRepository userRepository,
            BranchContextService branchContextService,
            AuditService auditService
    ) {
        this.jobCardRepository = jobCardRepository;
        this.serviceRepository = serviceRepository;
        this.serviceVehiclePriceRepository = serviceVehiclePriceRepository;
        this.userRepository = userRepository;
        this.branchContextService = branchContextService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public ServicePriceResolutionDto resolveServicePrice(
            Long jobCardId,
            Long serviceId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetails(jobCardId)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", jobCardId));
        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);

        WorkshopService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service", "id", serviceId));

        ServiceVehiclePrice pricing = serviceVehiclePriceRepository
                .findByServiceIdAndVehicleTypeId(service.getId(), jobCard.getVehicleType().getId())
                .orElse(null);

        boolean configured = pricing != null && pricing.getServicePrice() != null;
        String vtName = jobCard.getVehicleType().getName();

        return new ServicePriceResolutionDto(
                service.getId(),
                service.getCode(),
                service.getName(),
                jobCard.getVehicleType().getId(),
                vtName,
                configured,
                configured ? pricing.getServicePrice() : null,
                configured
                        ? String.format("Configured price for %s.", vtName)
                        : String.format("Price not configured for %s.", vtName)
        );
    }

    @Transactional
    public JobCardDto addServiceLine(
            Long jobCardId,
            AddJobCardServiceRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetailsForUpdate(jobCardId)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", jobCardId));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        checkExpectedVersion(request.expectedVersion(), jobCard.getVersion());
        ensureMutable(jobCard);

        WorkshopService service = serviceRepository.findById(request.serviceId())
                .orElseThrow(() -> new ResourceNotFoundException("Service", "id", request.serviceId()));

        if (!service.isActive()) {
            throw new ApiException(
                    String.format("Service '%s' is inactive and cannot be added to a job card.", service.getName()),
                    HttpStatus.CONFLICT
            );
        }

        boolean priceCustom = false;
        boolean pricePending = false;
        BigDecimal unitPrice;

        if (request.customPrice() != null) {
            if (!actor.isAdmin()) {
                throw new ApiException("Only administrators can override service prices.", HttpStatus.FORBIDDEN);
            }
            unitPrice = request.customPrice().setScale(2, RoundingMode.HALF_UP);
            priceCustom = true;
        } else {
            ServiceVehiclePrice pricing = serviceVehiclePriceRepository
                    .findByServiceIdAndVehicleTypeId(service.getId(), jobCard.getVehicleType().getId())
                    .orElse(null);

            if (pricing != null
                    && pricing.getServicePrice() != null
                    && pricing.getServicePrice().compareTo(BigDecimal.ZERO) > 0) {
                unitPrice = pricing.getServicePrice().setScale(2, RoundingMode.HALF_UP);
            } else {
                unitPrice = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                pricePending = true;
            }
        }

        BigDecimal qty = request.quantity() != null
                ? request.quantity().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);

        String resolvedTechName = trimToNull(request.technicianName());
        if (resolvedTechName == null && jobCard.getAssignedTo() != null) {
            resolvedTechName = jobCard.getAssignedTo().getName();
        }

        if (!priceCustom) {
            JobCardServiceItem existing = jobCard.getServices().stream()
                    .filter(s -> s.getService() != null
                            && Objects.equals(s.getService().getId(), service.getId())
                            && !s.isPriceCustom())
                    .findFirst()
                    .orElse(null);

            if (existing != null) {
                existing.setQuantity(existing.getQuantity().add(qty).setScale(2, RoundingMode.HALF_UP));
                existing.recalculateLineTotal();
                jobCard.recalculateTotals();
                JobCard saved = jobCardRepository.saveAndFlush(jobCard);

                auditService.log(
                        actor,
                        "JOB_CARD_SERVICE_UPDATED",
                        "Workshop (Job Cards)",
                        String.format(
                                "Incremented quantity for service '%s' on Job #%s to %s.",
                                service.getName(), saved.getJobNumber(), existing.getQuantity()
                        ),
                        httpRequest
                );
                return JobCardDto.fromDetailEntity(saved);
            }
        }

        JobCardServiceItem item = new JobCardServiceItem();
        item.setService(service);
        item.setServiceCode(service.getCode());
        item.setServiceName(service.getName());
        item.setUnitPrice(unitPrice);
        item.setQuantity(qty);
        item.setPriceCustom(priceCustom);
        item.setPricePending(pricePending);
        item.setTechnicianName(resolvedTechName);
        item.setNotes(trimToNull(request.notes()));
        item.recalculateLineTotal();

        jobCard.addServiceItem(item);
        jobCard.recalculateTotals();

        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_SERVICE_ADDED",
                "Workshop (Job Cards)",
                String.format(
                        "Added service '%s' (%s) x%s @ %s to Job #%s%s.",
                        service.getName(),
                        service.getCode(),
                        qty,
                        pricePending ? "PENDING" : unitPrice,
                        saved.getJobNumber(),
                        priceCustom ? " [CUSTOM PRICE]" : ""
                ),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    @Transactional
    public JobCardDto updateServiceLine(
            Long jobCardId,
            Long itemId,
            UpdateJobCardServiceRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetailsForUpdate(jobCardId)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", jobCardId));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        checkExpectedVersion(request.expectedVersion(), jobCard.getVersion());
        ensureMutable(jobCard);

        JobCardServiceItem item = jobCard.getServices().stream()
                .filter(s -> Objects.equals(s.getId(), itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("JobCardServiceItem", "id", itemId));

        BigDecimal newQty = item.getQuantity();
        String action = trimToNull(request.action());
        if ("increase".equalsIgnoreCase(action)) {
            newQty = newQty.add(BigDecimal.ONE);
        } else if ("decrease".equalsIgnoreCase(action)) {
            newQty = newQty.subtract(BigDecimal.ONE);
        } else if (request.quantity() != null) {
            newQty = request.quantity();
        }

        if (newQty.compareTo(BigDecimal.ZERO) <= 0) {
            String removedName = item.getServiceName();
            jobCard.getServices().remove(item);
            jobCard.recalculateTotals();
            JobCard saved = jobCardRepository.saveAndFlush(jobCard);

            auditService.log(
                    actor,
                    "JOB_CARD_SERVICE_REMOVED",
                    "Workshop (Job Cards)",
                    String.format("Removed service '%s' from Job #%s via quantity reduction.", removedName, saved.getJobNumber()),
                    httpRequest
            );
            return JobCardDto.fromDetailEntity(saved);
        }

        item.setQuantity(newQty.setScale(2, RoundingMode.HALF_UP));

        if (request.technicianName() != null) {
            item.setTechnicianName(trimToNull(request.technicianName()));
        }
        if (request.notes() != null) {
            item.setNotes(trimToNull(request.notes()));
        }

        if (request.customPrice() != null) {
            if (!item.isPricePending() && !actor.isAdmin()) {
                throw new ApiException("Only administrators can override configured service prices.", HttpStatus.FORBIDDEN);
            }
            BigDecimal oldPrice = item.getUnitPrice();
            BigDecimal newPrice = request.customPrice().setScale(2, RoundingMode.HALF_UP);
            item.setUnitPrice(newPrice);
            item.setPriceCustom(true);
            item.setPricePending(false);

            auditService.log(
                    actor,
                    "JOB_CARD_SERVICE_PRICE_UPDATED",
                    "Workshop (Job Cards)",
                    String.format(
                            "Updated price for service '%s' on Job #%s from %s to %s.",
                            item.getServiceName(), jobCard.getJobNumber(), oldPrice, newPrice
                    ),
                    httpRequest
            );
        }

        item.recalculateLineTotal();
        jobCard.recalculateTotals();
        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_SERVICE_UPDATED",
                "Workshop (Job Cards)",
                String.format(
                        "Updated service '%s' on Job #%s (qty=%s, total=%s).",
                        item.getServiceName(), saved.getJobNumber(), item.getQuantity(), item.getLineTotal()
                ),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    @Transactional
    public JobCardDto removeServiceLine(
            Long jobCardId,
            Long itemId,
            Long expectedVersion,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetailsForUpdate(jobCardId)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", jobCardId));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        checkExpectedVersion(expectedVersion, jobCard.getVersion());
        ensureMutable(jobCard);

        JobCardServiceItem item = jobCard.getServices().stream()
                .filter(s -> Objects.equals(s.getId(), itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("JobCardServiceItem", "id", itemId));

        String removedName = item.getServiceName();
        jobCard.getServices().remove(item);
        jobCard.recalculateTotals();

        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_SERVICE_REMOVED",
                "Workshop (Job Cards)",
                String.format("Removed service '%s' from Job #%s.", removedName, saved.getJobNumber()),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    private void ensureMutable(JobCard jobCard) {
        if (jobCard.isFinishedOrCancelled()) {
            throw new ApiException(
                    "Cannot modify services on a finished or cancelled job.",
                    HttpStatus.CONFLICT
            );
        }
    }

    private void checkExpectedVersion(Long expectedVersion, Long currentVersion) {
        if (expectedVersion != null && !Objects.equals(expectedVersion, currentVersion)) {
            throw new ApiException(
                    "Job card was modified by another user. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ApiException("Authentication required.", HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", currentUser.getId()));
    }

    private void verifyBranchAccessAndSession(User actor, Long targetBranchId, HttpServletRequest httpRequest) {
        if (!branchContextService.canAccessBranch(actor, targetBranchId)) {
            throw new ApiException("Unauthorized access to this branch's job card.", HttpStatus.FORBIDDEN);
        }
        if (httpRequest != null) {
            HttpSession session = httpRequest.getSession(false);
            if (session != null && session.getAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY) != null) {
                Branch activeBranch = branchContextService.getActiveBranch(actor, httpRequest);
                if (activeBranch == null || !activeBranch.getId().equals(targetBranchId)) {
                    throw new ApiException("Switch to the target branch before accessing its job cards.", HttpStatus.FORBIDDEN);
                }
            }
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
