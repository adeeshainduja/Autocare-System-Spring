package com.autocare.masterdata.vehicletype.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeDto;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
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
 * Validates, stores, replaces, and serves Vehicle Type images securely (Section 3.2.2).
 * Uses magic-byte signature inspection, ImageIO decoding with dimension/pixel bounds,
 * pessimistic row locking during replacement, and transaction synchronization for file cleanup.
 */
@Service
public class VehicleTypeImageService {

    public static final long MAX_IMAGE_BYTES = 2L * 1024L * 1024L;
    private static final int MAX_DIMENSION = 8192;
    private static final long MAX_PIXEL_COUNT = 25_000_000L;

    private final VehicleTypeRepository vehicleTypeRepository;
    private final VehicleTypeImageStorage imageStorage;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public VehicleTypeImageService(
            VehicleTypeRepository vehicleTypeRepository,
            VehicleTypeImageStorage imageStorage,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.vehicleTypeRepository = vehicleTypeRepository;
        this.imageStorage = imageStorage;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public VehicleTypeDto uploadImage(
            Long vehicleTypeId,
            MultipartFile file,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        if (file == null || file.isEmpty()) {
            throw new ApiException("Please select an image file to upload.", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new ApiException("Vehicle image size cannot exceed 2 MB.", HttpStatus.PAYLOAD_TOO_LARGE);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException("Unable to read uploaded image file.", HttpStatus.BAD_REQUEST);
        }

        if (bytes.length == 0) {
            throw new ApiException("Uploaded image file is empty.", HttpStatus.BAD_REQUEST);
        }
        if (bytes.length > MAX_IMAGE_BYTES) {
            throw new ApiException("Vehicle image size cannot exceed 2 MB.", HttpStatus.PAYLOAD_TOO_LARGE);
        }

        ImageFormat format = detectAndValidateImage(bytes);

        VehicleType vehicleType = vehicleTypeRepository.findByIdForUpdate(vehicleTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", vehicleTypeId));

        String previousKey = vehicleType.getImage();
        String newKey = imageStorage.store(bytes, format.extension);

        registerCleanupSynchronization(previousKey, newKey);

        vehicleType.setImage(newKey);
        VehicleType saved = vehicleTypeRepository.saveAndFlush(vehicleType);

        auditService.log(
                resolveActor(currentUser),
                "VEHICLE_TYPE_IMAGE_UPDATED",
                "Vehicle Types",
                String.format("Updated image for vehicle type #%d (%s).", saved.getId(), saved.getName()),
                httpRequest
        );

        return VehicleTypeDto.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public ImagePayload loadImage(Long vehicleTypeId) {
        VehicleType vehicleType = vehicleTypeRepository.findById(vehicleTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", vehicleTypeId));

        String storageKey = vehicleType.getImage();
        if (storageKey == null || storageKey.isBlank()) {
            throw new ResourceNotFoundException("VehicleTypeImage", "vehicleTypeId", vehicleTypeId);
        }

        Resource resource = imageStorage.loadAsResource(storageKey);
        if (resource == null) {
            throw new ResourceNotFoundException("VehicleTypeImage", "vehicleTypeId", vehicleTypeId);
        }

        MediaType mediaType = resolveMediaType(storageKey);
        return new ImagePayload(resource, mediaType);
    }

    private void registerCleanupSynchronization(String previousKey, String newKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            if (previousKey != null && !previousKey.equals(newKey)) {
                imageStorage.deleteQuietly(previousKey);
            }
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    if (previousKey != null && !previousKey.equals(newKey)) {
                        imageStorage.deleteQuietly(previousKey);
                    }
                } else {
                    imageStorage.deleteQuietly(newKey);
                }
            }
        });
    }

    ImageFormat detectAndValidateImage(byte[] bytes) {
        ImageFormat format = detectMagicSignature(bytes);
        if (format == null) {
            throw new ApiException(
                    "Vehicle image must be a valid JPG, JPEG, PNG, or WebP file.",
                    HttpStatus.BAD_REQUEST
            );
        }

        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (iis == null) {
                throw new ApiException("Invalid or unreadable image file.", HttpStatus.BAD_REQUEST);
            }
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(format.imageIoFormat);
            if (!readers.hasNext()) {
                throw new ApiException(
                        "Image decoder unavailable for format: " + format.extension,
                        HttpStatus.INTERNAL_SERVER_ERROR
                );
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION
                        || (long) width * height > MAX_PIXEL_COUNT) {
                    throw new ApiException(
                            "Image dimensions exceed permitted safety limits.",
                            HttpStatus.BAD_REQUEST
                    );
                }

                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new ApiException("Uploaded image could not be decoded.", HttpStatus.BAD_REQUEST);
                }
            } finally {
                reader.dispose();
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("Uploaded file is not a valid or complete image.", HttpStatus.BAD_REQUEST);
        }

        return format;
    }

    private ImageFormat detectMagicSignature(byte[] bytes) {
        // JPEG: FF D8 FF
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return ImageFormat.JPEG;
        }

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return ImageFormat.PNG;
        }

        // WebP: "RIFF" + 4-byte size + "WEBP"
        if (bytes.length >= 12) {
            String riff = new String(bytes, 0, 4, StandardCharsets.US_ASCII);
            String webp = new String(bytes, 8, 4, StandardCharsets.US_ASCII);
            if ("RIFF".equals(riff) && "WEBP".equals(webp)) {
                return ImageFormat.WEBP;
            }
        }

        return null;
    }

    private MediaType resolveMediaType(String storageKey) {
        String lower = storageKey.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG;
        }
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (lower.endsWith(".webp")) {
            return MediaType.parseMediaType("image/webp");
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return null;
        }
        return userRepository.findById(currentUser.getId()).orElse(null);
    }

    public record ImagePayload(Resource resource, MediaType mediaType) {
    }

    enum ImageFormat {
        JPEG("jpg", "JPEG"),
        PNG("png", "PNG"),
        WEBP("webp", "webp");

        final String extension;
        final String imageIoFormat;

        ImageFormat(String extension, String imageIoFormat) {
            this.extension = extension;
            this.imageIoFormat = imageIoFormat;
        }
    }
}
