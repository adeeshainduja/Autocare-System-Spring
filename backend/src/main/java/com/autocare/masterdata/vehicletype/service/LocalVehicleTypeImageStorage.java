package com.autocare.masterdata.vehicletype.service;

import com.autocare.common.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

/**
 * Local filesystem implementation of VehicleTypeImageStorage.
 * Enforces server-generated filenames, temp-to-final atomic publishing, and path-traversal guards.
 */
@Component
public class LocalVehicleTypeImageStorage implements VehicleTypeImageStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalVehicleTypeImageStorage.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "png", "webp");

    private final Path rootLocation;
    private final Path tempLocation;

    public LocalVehicleTypeImageStorage(
            @Value("${autocare.storage.vehicle-types.directory:./data/uploads/vehicle-types}") String storageDir
    ) {
        this.rootLocation = Paths.get(storageDir).toAbsolutePath().normalize();
        this.tempLocation = this.rootLocation.resolve(".tmp").normalize();
        try {
            Files.createDirectories(this.rootLocation);
            Files.createDirectories(this.tempLocation);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize vehicle type image storage directory.", ex);
        }
    }

    @Override
    public String store(byte[] validatedBytes, String extension) {
        if (validatedBytes == null || validatedBytes.length == 0) {
            throw new ApiException("Image file cannot be empty.", HttpStatus.BAD_REQUEST);
        }
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ApiException("Unsupported image extension.", HttpStatus.BAD_REQUEST);
        }

        String storageKey = "vt_" + UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path tempFile = null;
        try {
            Files.createDirectories(tempLocation);
            tempFile = Files.createTempFile(tempLocation, "upload_", "." + extension);
            Files.write(tempFile, validatedBytes);

            if (Files.size(tempFile) != validatedBytes.length) {
                throw new IOException("Incomplete write to temporary storage file.");
            }

            Path destination = resolveSafe(storageKey);
            try {
                Files.move(tempFile, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tempFile, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            return storageKey;
        } catch (IOException ex) {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Best-effort temp cleanup
                }
            }
            log.error("Failed to store vehicle type image", ex);
            throw new ApiException("Unable to store uploaded image.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public Resource loadAsResource(String storageKey) {
        Path file = resolveSafe(storageKey);
        if (!Files.exists(file) || !Files.isRegularFile(file) || !Files.isReadable(file)) {
            return null;
        }
        return new PathResource(file);
    }

    @Override
    public void deleteQuietly(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path target = resolveSafe(storageKey);
            Files.deleteIfExists(target);
        } catch (Exception ex) {
            log.warn("Failed to clean up vehicle type image key '{}': {}", storageKey, ex.getMessage());
        }
    }

    /**
     * Resolves a storage key strictly within rootLocation, blocking any traversal attempts.
     */
    Path resolveSafe(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new ApiException("Invalid image storage key.", HttpStatus.BAD_REQUEST);
        }
        String trimmed = storageKey.trim();
        if (trimmed.contains("..") || trimmed.contains("/") || trimmed.contains("\\") || trimmed.contains("\0")) {
            throw new ApiException("Invalid image storage key.", HttpStatus.BAD_REQUEST);
        }
        Path resolved = rootLocation.resolve(trimmed).normalize();
        if (!resolved.startsWith(rootLocation) || resolved.equals(rootLocation) || resolved.startsWith(tempLocation)) {
            throw new ApiException("Invalid image storage key.", HttpStatus.BAD_REQUEST);
        }
        return resolved;
    }
}
