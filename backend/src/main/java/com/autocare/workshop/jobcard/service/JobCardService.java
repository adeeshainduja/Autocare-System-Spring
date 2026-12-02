package com.autocare.workshop.jobcard.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategory;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.entity.Vehicle;
import com.autocare.vehicle.repository.VehicleRepository;
import com.autocare.workshop.jobcard.dto.*;
import com.autocare.workshop.jobcard.entity.JobCard;
import com.autocare.workshop.jobcard.entity.JobCardCarpet;
import com.autocare.workshop.jobcard.repository.JobCardRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Workshop Job Card service managing branch-scoped vehicle intake,
 * carpet tracking snapshots, optimistic locking, and lifecycle transitions.
 */
@Service
public class JobCardService {

    private final JobCardRepository jobCardRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final BranchContextService branchContextService;
    private final JobNumberService jobNumberService;
    private final AuditService auditService;

    public JobCardService(
            JobCardRepository jobCardRepository,
            VehicleRepository vehicleRepository,
            UserRepository userRepository,
            BranchContextService branchContextService,
            JobNumberService jobNumberService,
            AuditService auditService
    ) {
        this.jobCardRepository = jobCardRepository;
        this.vehicleRepository = vehicleRepository;
        this.userRepository = userRepository;
        this.branchContextService = branchContextService;
        this.jobNumberService = jobNumberService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public JobCardPageResponse listJobCards(
            String search,
            String status,
            String dateFilter,
            Pageable pageable,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);
        LocalDate today = LocalDate.now();

        String trimmedSearch = trimToNull(search);
        String normalizedSearch = trimmedSearch != null
                ? trimmedSearch.replaceAll("[^A-Za-z0-9]", "").toUpperCase()
                : null;

        String effectiveStatus = trimToNull(status);
        LocalDate dateFrom = null;
        LocalDate dateBefore = null;

        if ("today".equalsIgnoreCase(dateFilter)) {
            dateFrom = today;
            dateBefore = today.plusDays(1);
            effectiveStatus = null;
        } else if ("previous_pending".equalsIgnoreCase(dateFilter)) {
            effectiveStatus = JobCard.STATUS_PENDING;
            dateBefore = today;
        } else if (effectiveStatus != null && !isValidStatusFilter(effectiveStatus)) {
            effectiveStatus = null;
        }

        Page<JobCardDto> page = jobCardRepository.findFilteredByBranch(
                activeBranch.getId(),
                trimmedSearch,
                normalizedSearch,
                effectiveStatus,
                dateFrom,
                dateBefore,
                pageable
        ).map(JobCardDto::fromSummaryEntity);

        long branchId = activeBranch.getId();
        return JobCardPageResponse.of(
                page,
                jobCardRepository.countByBranchId(branchId),
                jobCardRepository.countByBranchIdAndJobDate(branchId, today),
                jobCardRepository.countByBranchIdAndStatusIgnoreCase(branchId, JobCard.STATUS_PENDING),
                jobCardRepository.countByBranchIdAndStatusIgnoreCase(branchId, JobCard.STATUS_IN_PROGRESS),
                jobCardRepository.countByBranchIdAndStatusIgnoreCase(branchId, JobCard.STATUS_COMPLETED),
                jobCardRepository.countByBranchIdAndStatusIgnoreCaseAndJobDateBefore(branchId, JobCard.STATUS_PENDING, today)
        );
    }

    @Transactional(readOnly = true)
    public JobCardDto getJobCardById(
            Long id,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", id));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        return JobCardDto.fromDetailEntity(jobCard);
    }

    @Transactional(readOnly = true)
    public List<TechnicianOptionDto> listBranchTechnicians(
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);
        return userRepository.findActiveTechniciansForBranch(activeBranch.getId()).stream()
                .map(TechnicianOptionDto::fromEntity)
                .toList();
    }

    @Transactional
    public JobCardDto createJobCard(
            CreateJobCardRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        Vehicle vehicle = vehicleRepository.findById(request.vehicleId())
                .orElseThrow(() -> new ApiException("Selected vehicle does not exist.", HttpStatus.BAD_REQUEST));

        if (request.nextServiceMileage() != null && request.nextServiceMileage() < request.currentMileage()) {
            throw new ApiException(
                    "Next service mileage cannot be less than current mileage.",
                    HttpStatus.BAD_REQUEST
            );
        }

        User assignedTech = resolveAndValidateTechnician(request.assignedToUserId(), activeBranch.getId());
        LocalDate jobDate = request.jobDate() != null ? request.jobDate() : LocalDate.now();
        String jobNumber = jobNumberService.generateNextJobNumber(jobDate);

        JobCard jobCard = new JobCard();
        jobCard.setJobNumber(jobNumber);
        jobCard.setBranch(activeBranch);
        jobCard.setJobDate(jobDate);
        jobCard.setCustomer(vehicle.getCustomer());
        jobCard.setVehicle(vehicle);
        jobCard.setVehicleType(vehicle.getVehicleType());
        jobCard.setCurrentMileage(request.currentMileage());
        jobCard.setNextServiceMileage(request.nextServiceMileage());
        jobCard.setStatus(JobCard.STATUS_PENDING);
        jobCard.setAssignedTo(assignedTech);
        jobCard.setDriverName(trimToNull(request.driverName()));
        jobCard.setDriverMobile(trimToNull(request.driverMobile()));
        jobCard.setCustomerNotes(trimToNull(request.customerNotes()));
        jobCard.setServiceNotes(trimToNull(request.serviceNotes()));
        jobCard.setCreatedBy(actor);

        applyCarpetSnapshots(jobCard, vehicle.getVehicleType(), request.carpets());

        // Keep global vehicle odometer current if intake mileage is higher
        if (request.currentMileage() > (vehicle.getCurrentMileage() != null ? vehicle.getCurrentMileage() : 0)) {
            vehicle.setCurrentMileage(request.currentMileage());
            if (request.nextServiceMileage() != null) {
                vehicle.setNextServiceMileage(request.nextServiceMileage());
            }
            vehicleRepository.saveAndFlush(vehicle);
        }

        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_CREATED",
                "Workshop (Job Cards)",
                String.format(
                        "Created Job Card #%s for vehicle '%s' in branch '%s'.",
                        saved.getJobNumber(),
                        vehicle.getVehicleNumber(),
                        activeBranch.getBranchName()
                ),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    @Transactional
    public JobCardDto updateJobCard(
            Long id,
            UpdateJobCardRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetailsForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", id));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        checkExpectedVersion(request.expectedVersion(), jobCard.getVersion());

        if (jobCard.isCancelled()) {
            throw new ApiException("Cancelled job cards cannot be modified.", HttpStatus.CONFLICT);
        }

        Integer effectiveCurrentMileage = request.currentMileage() != null
                ? request.currentMileage()
                : jobCard.getCurrentMileage();
        Integer effectiveNextMileage = request.nextServiceMileage() != null
                ? request.nextServiceMileage()
                : jobCard.getNextServiceMileage();

        if (effectiveNextMileage != null && effectiveNextMileage < effectiveCurrentMileage) {
            throw new ApiException(
                    "Next service mileage cannot be less than current mileage.",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (request.assignedToUserId() != null) {
            User tech = resolveAndValidateTechnician(request.assignedToUserId(), jobCard.getBranch().getId());
            jobCard.setAssignedTo(tech);
        } else {
            jobCard.setAssignedTo(null);
        }

        jobCard.setCurrentMileage(effectiveCurrentMileage);
        jobCard.setNextServiceMileage(effectiveNextMileage);
        jobCard.setDriverName(trimToNull(request.driverName()));
        jobCard.setDriverMobile(trimToNull(request.driverMobile()));
        jobCard.setCustomerNotes(trimToNull(request.customerNotes()));
        jobCard.setServiceNotes(trimToNull(request.serviceNotes()));

        Vehicle vehicle = jobCard.getVehicle();
        if (effectiveCurrentMileage > (vehicle.getCurrentMileage() != null ? vehicle.getCurrentMileage() : 0)) {
            vehicle.setCurrentMileage(effectiveCurrentMileage);
            if (effectiveNextMileage != null) {
                vehicle.setNextServiceMileage(effectiveNextMileage);
            }
            vehicleRepository.saveAndFlush(vehicle);
        }

        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_UPDATED",
                "Workshop (Job Cards)",
                String.format("Updated Job Card #%s details.", saved.getJobNumber()),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    @Transactional
    public JobCardDto updateCarpets(
            Long id,
            UpdateJobCardCarpetsRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetailsForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", id));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        checkExpectedVersion(request.expectedVersion(), jobCard.getVersion());

        if (jobCard.isFinishedOrCancelled()) {
            throw new ApiException(
                    "Cannot modify carpets on a completed, delivered, or cancelled job card.",
                    HttpStatus.CONFLICT
            );
        }

        jobCard.getCarpets().clear();
        jobCardRepository.flush();
        applyCarpetSnapshots(jobCard, jobCard.getVehicleType(), request.carpets());

        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_CARPETS_UPDATED",
                "Workshop (Job Cards)",
                String.format("Updated carpet tracking snapshots for Job Card #%s.", saved.getJobNumber()),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    @Transactional
    public JobCardDto updateStatus(
            Long id,
            UpdateJobCardStatusRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        JobCard jobCard = jobCardRepository.findByIdWithDetailsForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", id));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        checkExpectedVersion(request.expectedVersion(), jobCard.getVersion());

        String action = request.action().trim().toLowerCase();
        Instant now = Instant.now();

        switch (action) {
            case "start_work" -> {
                if (!JobCard.STATUS_PENDING.equalsIgnoreCase(jobCard.getStatus())) {
                    throw new ApiException("Only pending job cards can be started.", HttpStatus.CONFLICT);
                }
                jobCard.setStatus(JobCard.STATUS_IN_PROGRESS);
                jobCard.setStartedAt(now);
            }
            case "complete_job" -> {
                if (!JobCard.STATUS_PENDING.equalsIgnoreCase(jobCard.getStatus())
                        && !JobCard.STATUS_IN_PROGRESS.equalsIgnoreCase(jobCard.getStatus())) {
                    throw new ApiException(
                            "Only pending or in-progress job cards can be completed.",
                            HttpStatus.CONFLICT
                    );
                }
                if (jobCard.getStartedAt() == null) {
                    jobCard.setStartedAt(now);
                }
                jobCard.setStatus(JobCard.STATUS_COMPLETED);
                jobCard.setCompletedAt(now);
                jobCard.setCompletedBy(actor);
            }
            case "mark_delivered" -> {
                if (!JobCard.STATUS_COMPLETED.equalsIgnoreCase(jobCard.getStatus())) {
                    throw new ApiException("Only completed job cards can be marked delivered.", HttpStatus.CONFLICT);
                }
                jobCard.setStatus(JobCard.STATUS_DELIVERED);
                jobCard.setDeliveredAt(now);
            }
            default -> throw new ApiException("Unsupported lifecycle action: " + action, HttpStatus.BAD_REQUEST);
        }

        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_STATUS_CHANGED",
                "Workshop (Job Cards)",
                String.format("Job Card #%s transitioned to '%s' via '%s'.", saved.getJobNumber(), saved.getStatus(), action),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    @Transactional
    public JobCardDto cancelJobCard(
            Long id,
            CancelJobCardRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        if (!actor.isAdmin()) {
            throw new ApiException("Only administrators can cancel job cards.", HttpStatus.FORBIDDEN);
        }

        JobCard jobCard = jobCardRepository.findByIdWithDetailsForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobCard", "id", id));

        verifyBranchAccessAndSession(actor, jobCard.getBranch().getId(), httpRequest);
        checkExpectedVersion(request.expectedVersion(), jobCard.getVersion());

        if (JobCard.STATUS_CANCELLED.equalsIgnoreCase(jobCard.getStatus())) {
            throw new ApiException("Job card is already cancelled.", HttpStatus.CONFLICT);
        }
        if (JobCard.STATUS_DELIVERED.equalsIgnoreCase(jobCard.getStatus())) {
            throw new ApiException("Delivered job cards cannot be cancelled.", HttpStatus.CONFLICT);
        }

        String reason = request.cancellationReason().trim();
        jobCard.setStatus(JobCard.STATUS_CANCELLED);
        jobCard.setCancellationReason(reason);
        jobCard.setCancelledBy(actor);
        jobCard.setCancelledAt(Instant.now());

        JobCard saved = jobCardRepository.saveAndFlush(jobCard);

        auditService.log(
                actor,
                "JOB_CARD_CANCELLED",
                "Workshop (Job Cards)",
                String.format("Cancelled Job Card #%s. Reason: %s", saved.getJobNumber(), reason),
                httpRequest
        );

        return JobCardDto.fromDetailEntity(saved);
    }

    private void applyCarpetSnapshots(JobCard jobCard, VehicleType vehicleType, List<CarpetItemRequest> carpets) {
        if (carpets == null || carpets.isEmpty()) {
            return;
        }
        if (!vehicleType.isEnableCarpets()) {
            throw new ApiException(
                    String.format("Carpet tracking is not enabled for vehicle type '%s'.", vehicleType.getName()),
                    HttpStatus.BAD_REQUEST
            );
        }

        Map<Long, CarpetCategory> allowedCategories = vehicleType.getCarpetCategories().stream()
                .filter(c -> c.getStatus() == CarpetCategoryStatus.ACTIVE)
                .collect(Collectors.toMap(CarpetCategory::getId, Function.identity()));

        Set<Long> seenCategoryIds = new HashSet<>();
        for (CarpetItemRequest item : carpets) {
            if (!seenCategoryIds.add(item.carpetCategoryId())) {
                throw new ApiException("Duplicate carpet category submitted in the same request.", HttpStatus.BAD_REQUEST);
            }
            CarpetCategory category = allowedCategories.get(item.carpetCategoryId());
            if (category == null) {
                throw new ApiException(
                        String.format(
                                "Carpet category #%d is not enabled for vehicle type '%s'.",
                                item.carpetCategoryId(),
                                vehicleType.getName()
                        ),
                        HttpStatus.BAD_REQUEST
                );
            }
            JobCardCarpet snapshot = new JobCardCarpet();
            snapshot.setCarpetCategory(category);
            snapshot.setCategoryName(category.getName());
            snapshot.setQuantity(item.quantity());
            jobCard.addCarpet(snapshot);
        }
    }

    private User resolveAndValidateTechnician(Long technicianId, Long branchId) {
        if (technicianId == null) {
            return null;
        }
        User tech = userRepository.findByIdWithBranches(technicianId)
                .orElseThrow(() -> new ApiException("Selected technician does not exist.", HttpStatus.BAD_REQUEST));
        if (tech.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException("Selected technician is inactive.", HttpStatus.BAD_REQUEST);
        }
        if (!branchContextService.canAccessBranch(tech, branchId)) {
            throw new ApiException("Selected technician does not have access to this branch.", HttpStatus.BAD_REQUEST);
        }
        return tech;
    }

    private void checkExpectedVersion(Long expectedVersion, Long actualVersion) {
        if (expectedVersion != null && !expectedVersion.equals(actualVersion)) {
            throw new ApiException(
                    "Job Card was modified by another request. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }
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

    private static boolean isValidStatusFilter(String status) {
        return JobCard.STATUS_PENDING.equalsIgnoreCase(status)
                || JobCard.STATUS_IN_PROGRESS.equalsIgnoreCase(status)
                || JobCard.STATUS_COMPLETED.equalsIgnoreCase(status)
                || JobCard.STATUS_DELIVERED.equalsIgnoreCase(status)
                || JobCard.STATUS_CANCELLED.equalsIgnoreCase(status);
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
