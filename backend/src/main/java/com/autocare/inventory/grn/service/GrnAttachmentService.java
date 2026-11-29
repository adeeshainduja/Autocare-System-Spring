package com.autocare.inventory.grn.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.grn.dto.GrnDto;
import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.grn.repository.GoodsReceivedNoteRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/**
 * Validates, stores, and serves GRN supplier invoice attachments (PDF, JPG, PNG up to 4 MB).
 */
@Service
public class GrnAttachmentService {

    public static final long MAX_ATTACHMENT_BYTES = 4L * 1024L * 1024L;
    private static final int MAX_IMAGE_DIMENSION = 8192;
    private static final long MAX_IMAGE_PIXELS = 25_000_000L;

    private final GoodsReceivedNoteRepository grnRepository;
    private final LocalGrnAttachmentStorage attachmentStorage;
    private final BranchContextService branchContextService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public GrnAttachmentService(
            GoodsReceivedNoteRepository grnRepository,
            LocalGrnAttachmentStorage attachmentStorage,
            BranchContextService branchContextService,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.grnRepository = grnRepository;
        this.attachmentStorage = attachmentStorage;
        this.branchContextService = branchContextService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public GrnDto uploadAttachment(
            Long grnId,
            MultipartFile file,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        if (file == null || file.isEmpty()) {
            throw new ApiException("Please select an invoice attachment file (PDF, JPG, or PNG).", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > MAX_ATTACHMENT_BYTES) {
            throw new ApiException("Invoice attachment size cannot exceed 4 MB.", HttpStatus.PAYLOAD_TOO_LARGE);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException("Unable to read uploaded attachment file.", HttpStatus.BAD_REQUEST);
        }

        if (bytes.length == 0) {
            throw new ApiException("Uploaded attachment file is empty.", HttpStatus.BAD_REQUEST);
        }
        if (bytes.length > MAX_ATTACHMENT_BYTES) {
            throw new ApiException("Invoice attachment size cannot exceed 4 MB.", HttpStatus.PAYLOAD_TOO_LARGE);
        }

        AttachmentFormat format = detectAndValidateAttachment(bytes);

        GoodsReceivedNote grn = grnRepository.findByIdWithDetails(grnId)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", grnId));

        if (!branchContextService.canAccessBranch(actor, grn.getBranch().getId())) {
            throw new ApiException("Unauthorized access to this branch's GRN.", HttpStatus.FORBIDDEN);
        }

        if (!grn.isDraft()) {
            throw new ApiException("Attachments can only be modified on draft GRNs.", HttpStatus.CONFLICT);
        }

        String previousKey = grn.getInvoiceAttachment();
        String newKey = attachmentStorage.store(bytes, format.extension);

        registerCleanupSynchronization(previousKey, newKey);

        grn.setInvoiceAttachment(newKey);
        GoodsReceivedNote saved = grnRepository.saveAndFlush(grn);

        auditService.log(
                actor,
                "UPLOAD_ATTACHMENT",
                "Purchasing (GRN)",
                "Uploaded invoice attachment for GRN #" + saved.getGrnNumber(),
                httpRequest
        );

        return GrnDto.fromDetailEntity(saved);
    }

    @Transactional(readOnly = true)
    public AttachmentResource loadAttachment(Long grnId, CustomUserDetails currentUser) {
        User actor = resolveActor(currentUser);
        GoodsReceivedNote grn = grnRepository.findByIdWithDetails(grnId)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceivedNote", "id", grnId));

        if (!branchContextService.canAccessBranch(actor, grn.getBranch().getId())) {
            throw new ApiException("Unauthorized access to this branch's GRN attachment.", HttpStatus.FORBIDDEN);
        }

        String storageKey = grn.getInvoiceAttachment();
        if (storageKey == null || storageKey.isBlank()) {
            throw new ResourceNotFoundException("InvoiceAttachment", "grnId", grnId);
        }

        Resource resource = attachmentStorage.loadAsResource(storageKey);
        if (resource == null) {
            throw new ResourceNotFoundException("InvoiceAttachment", "grnId", grnId);
        }

        AttachmentFormat format = formatFromStorageKey(storageKey);
        String downloadName = grn.getGrnNumber().toLowerCase() + "-invoice." + format.extension;
        return new AttachmentResource(resource, format.mediaType, downloadName, format == AttachmentFormat.PDF);
    }

    private AttachmentFormat detectAndValidateAttachment(byte[] bytes) {
        if (isPdf(bytes)) {
            return AttachmentFormat.PDF;
        }
        if (isJpeg(bytes)) {
            validateImageDecode(bytes, "jpeg");
            return AttachmentFormat.JPEG;
        }
        if (isPng(bytes)) {
            validateImageDecode(bytes, "png");
            return AttachmentFormat.PNG;
        }
        throw new ApiException("Unsupported attachment format. Allowed types are PDF, JPG, and PNG.", HttpStatus.BAD_REQUEST);
    }

    private static boolean isPdf(byte[] bytes) {
        if (bytes.length < 5) {
            return false;
        }
        String header = new String(bytes, 0, 5, StandardCharsets.US_ASCII);
        return "%PDF-".equals(header);
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] bytes) {
        return bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && (bytes[1] & 0xFF) == 0x50
                && (bytes[2] & 0xFF) == 0x4E
                && (bytes[3] & 0xFF) == 0x47
                && (bytes[4] & 0xFF) == 0x0D
                && (bytes[5] & 0xFF) == 0x0A
                && (bytes[6] & 0xFF) == 0x1A
                && (bytes[7] & 0xFF) == 0x0A;
    }

    private void validateImageDecode(byte[] bytes, String expectedFormat) {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (iis == null) {
                throw new ApiException("Uploaded attachment is not a valid image.", HttpStatus.BAD_REQUEST);
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new ApiException("Uploaded attachment is not a valid image.", HttpStatus.BAD_REQUEST);
            }
            ImageReader reader = readers.next();
            try {
                if (!expectedFormat.equalsIgnoreCase(reader.getFormatName())) {
                    throw new ApiException("Image file signature does not match its content.", HttpStatus.BAD_REQUEST);
                }
                reader.setInput(iis, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION
                        || (long) width * (long) height > MAX_IMAGE_PIXELS) {
                    throw new ApiException("Image dimensions exceed maximum allowed limits.", HttpStatus.BAD_REQUEST);
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new ApiException("Uploaded attachment could not be decoded as an image.", HttpStatus.BAD_REQUEST);
                }
            } finally {
                reader.dispose();
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("Uploaded attachment is corrupted or unreadable.", HttpStatus.BAD_REQUEST);
        }
    }

    private void registerCleanupSynchronization(String previousKey, String newKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                if (previousKey != null && !previousKey.isBlank() && !previousKey.equals(newKey)) {
                    attachmentStorage.deleteQuietly(previousKey);
                }
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED && newKey != null && !newKey.isBlank()) {
                    attachmentStorage.deleteQuietly(newKey);
                }
            }
        });
    }

    private AttachmentFormat formatFromStorageKey(String storageKey) {
        String lower = storageKey.toLowerCase();
        if (lower.endsWith(".pdf")) {
            return AttachmentFormat.PDF;
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return AttachmentFormat.JPEG;
        }
        if (lower.endsWith(".png")) {
            return AttachmentFormat.PNG;
        }
        throw new ApiException("Unsupported stored attachment format.", HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ApiException("Authentication required.", HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ApiException("Authenticated user not found.", HttpStatus.UNAUTHORIZED));
    }

    private enum AttachmentFormat {
        PDF("pdf", MediaType.APPLICATION_PDF),
        JPEG("jpg", MediaType.IMAGE_JPEG),
        PNG("png", MediaType.IMAGE_PNG);

        private final String extension;
        private final MediaType mediaType;

        AttachmentFormat(String extension, MediaType mediaType) {
            this.extension = extension;
            this.mediaType = mediaType;
        }
    }

    public record AttachmentResource(Resource resource, MediaType mediaType, String filename, boolean isPdf) {
    }
}
