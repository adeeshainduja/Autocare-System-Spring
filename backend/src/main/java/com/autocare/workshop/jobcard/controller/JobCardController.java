package com.autocare.workshop.jobcard.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.masterdata.service.dto.ServicePriceResolutionDto;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.workshop.jobcard.dto.*;
import com.autocare.workshop.jobcard.service.JobCardService;
import com.autocare.workshop.jobcard.service.JobCardServiceLineService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Branch-Scoped Workshop Job Cards (Phase 6.1).
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/workshop/job-cards")
public class JobCardController {

    private final JobCardService jobCardService;
    private final JobCardServiceLineService jobCardServiceLineService;

    public JobCardController(
            JobCardService jobCardService,
            JobCardServiceLineService jobCardServiceLineService
    ) {
        this.jobCardService = jobCardService;
        this.jobCardServiceLineService = jobCardServiceLineService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<JobCardPageResponse>> listJobCards(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String dateFilter,
            @PageableDefault(size = 15, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                jobCardService.listJobCards(search, status, dateFilter, pageable, currentUser, httpRequest)
        ));
    }

    @GetMapping("/technicians")
    public ResponseEntity<ApiResponse<List<TechnicianOptionDto>>> listBranchTechnicians(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                jobCardService.listBranchTechnicians(currentUser, httpRequest)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobCardDto>> getJobCardById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                jobCardService.getJobCardById(id, currentUser, httpRequest)
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<JobCardDto>> createJobCard(
            @Valid @RequestBody CreateJobCardRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto created = jobCardService.createJobCard(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("Job Card #%s created successfully.", created.jobNumber()),
                        created
                ));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<JobCardDto>> updateJobCard(
            @PathVariable Long id,
            @Valid @RequestBody UpdateJobCardRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto updated = jobCardService.updateJobCard(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Job Card #%s updated successfully.", updated.jobNumber()),
                updated
        ));
    }

    @PutMapping("/{id}/carpets")
    public ResponseEntity<ApiResponse<JobCardDto>> updateCarpets(
            @PathVariable Long id,
            @Valid @RequestBody UpdateJobCardCarpetsRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto updated = jobCardService.updateCarpets(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Carpet details updated successfully.", updated));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<JobCardDto>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateJobCardStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto updated = jobCardService.updateStatus(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Job Card #%s is now %s.", updated.jobNumber(), updated.status().replace('_', ' ')),
                updated
        ));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<JobCardDto>> cancelJobCard(
            @PathVariable Long id,
            @Valid @RequestBody CancelJobCardRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto cancelled = jobCardService.cancelJobCard(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Job Card #%s cancelled.", cancelled.jobNumber()),
                cancelled
        ));
    }

    @GetMapping("/{id}/services/{serviceId}/price")
    public ResponseEntity<ApiResponse<ServicePriceResolutionDto>> resolveServicePrice(
            @PathVariable Long id,
            @PathVariable Long serviceId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                jobCardServiceLineService.resolveServicePrice(id, serviceId, currentUser, httpRequest)
        ));
    }

    @PostMapping("/{id}/services")
    public ResponseEntity<ApiResponse<JobCardDto>> addServiceLine(
            @PathVariable Long id,
            @Valid @RequestBody AddJobCardServiceRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto updated = jobCardServiceLineService.addServiceLine(id, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Service added to Job Card #%s.", updated.jobNumber()),
                updated
        ));
    }

    @PutMapping("/{id}/services/{itemId}")
    public ResponseEntity<ApiResponse<JobCardDto>> updateServiceLine(
            @PathVariable Long id,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateJobCardServiceRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto updated = jobCardServiceLineService.updateServiceLine(id, itemId, request, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Service line updated on Job Card #%s.", updated.jobNumber()),
                updated
        ));
    }

    @DeleteMapping("/{id}/services/{itemId}")
    public ResponseEntity<ApiResponse<JobCardDto>> removeServiceLine(
            @PathVariable Long id,
            @PathVariable Long itemId,
            @RequestParam(required = false) Long expectedVersion,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        JobCardDto updated = jobCardServiceLineService.removeServiceLine(id, itemId, expectedVersion, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("Service removed from Job Card #%s.", updated.jobNumber()),
                updated
        ));
    }
}
