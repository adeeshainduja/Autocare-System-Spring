package com.autocare.inventory.grn.controller;

import com.autocare.common.dto.ApiResponse;
import com.autocare.common.util.AppConstants;
import com.autocare.inventory.grn.dto.CreateGrnRequest;
import com.autocare.inventory.grn.dto.GrnDto;
import com.autocare.inventory.grn.dto.GrnPageResponse;
import com.autocare.inventory.grn.service.GrnAttachmentService;
import com.autocare.inventory.grn.service.GrnService;
import com.autocare.inventory.stock.service.GrnConfirmationService;
import com.autocare.security.authentication.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/inventory/grns")
public class GrnController {

    private final GrnService grnService;
    private final GrnAttachmentService grnAttachmentService;
    private final GrnConfirmationService grnConfirmationService;

    public GrnController(
            GrnService grnService,
            GrnAttachmentService grnAttachmentService,
            GrnConfirmationService grnConfirmationService
    ) {
        this.grnService = grnService;
        this.grnAttachmentService = grnAttachmentService;
        this.grnConfirmationService = grnConfirmationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<GrnPageResponse>> listGrns(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @PageableDefault(size = 10, sort = {"receivedDate", "id"}, direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                grnService.listGrns(search, supplierId, status, dateFrom, dateTo, pageable, currentUser, httpRequest)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<GrnDto>> getGrnById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.success(grnService.getGrnById(id, currentUser)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<GrnDto>> createDraftGrn(
            @Valid @RequestBody CreateGrnRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        GrnDto created = grnService.createDraftGrn(request, currentUser, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        String.format("GRN #%s saved as draft.", created.grnNumber()),
                        created
                ));
    }

    @PostMapping(value = "/{id}/attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<GrnDto>> uploadAttachment(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        GrnDto updated = grnAttachmentService.uploadAttachment(id, file, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Invoice attachment uploaded successfully.", updated));
    }

    @GetMapping("/{id}/attachment")
    public ResponseEntity<Resource> getAttachment(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        GrnAttachmentService.AttachmentResource attachment = grnAttachmentService.loadAttachment(id, currentUser);
        ContentDisposition disposition = attachment.isPdf()
                ? ContentDisposition.attachment().filename(attachment.filename()).build()
                : ContentDisposition.inline().filename(attachment.filename()).build();

        return ResponseEntity.ok()
                .contentType(attachment.mediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(attachment.resource());
    }

    @PatchMapping("/{id}/confirm")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<GrnDto>> confirmGrn(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        GrnDto confirmed = grnConfirmationService.confirmGrn(id, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success(
                String.format("GRN #%s confirmed and stock batches created successfully.", confirmed.grnNumber()),
                confirmed
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteDraftGrn(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        grnService.deleteDraftGrn(id, currentUser, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Draft GRN discarded successfully.", null));
    }
}
