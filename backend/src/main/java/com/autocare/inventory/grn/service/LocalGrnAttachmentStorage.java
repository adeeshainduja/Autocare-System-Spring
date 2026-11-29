package com.autocare.inventory.grn.service;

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
 * Local filesystem storage for GRN supplier invoice attachments (PDF/JPG/PNG)
 * using UUID filenames, atomic temp-to-final moves, and path-traversal protection.
 */
@Component
public class LocalGrnAttachmentStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalGrnAttachmentStorage.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "png");

    private final Path rootLocation;
    private final Path tempLocation;

    public LocalGrnAttachmentStorage(
            @Value("${autocare.storage.grn-attachments.directory:./data/uploads/grn-attachments}") String storageDir
    ) {
        this.rootLocation = Paths.get(storageDir).toAbsolutePath().normalize();
        this.tempLocation = this.rootLocation.resolve(".tmp").normalize();
        try {
            Files.createDirectories(this.rootLocation);
            Files.createDirectories(this.tempLocation);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize GRN attachment storage directory.", ex);
        }
    }

    public String store(byte[] validatedBytes, String extension) {
        if (validatedBytes == null || validatedBytes.length == 0) {
            throw new ApiException("Attachment file cannot be empty.", HttpStatus.BAD_REQUEST);
        }
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ApiException("Unsupported attachment extension.", HttpStatus.BAD_REQUEST);
        }

        String storageKey = "grn_" + UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path tempFile = null;
        try {
            Files.createDirectories(tempLocation);
            tempFile = Files.createTempFile(tempLocation, "upload_", "." + extension);
            Files.write(tempFile, validatedBytes);

            if (Files.size(tempFile) != validatedBytes.length) {
                throw new IOException("Incomplete write to temporary attachment file.");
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
                    // Best-effort cleanup
                }
            }
            log.error("Failed to store GRN attachment", ex);
            throw new ApiException("Unable to store uploaded GRN invoice attachment.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public Resource loadAsResource(String storageKey) {
        Path file = resolveSafe(storageKey);
        if (!Files.exists(file) || !Files.isRegularFile(file) || !Files.isReadable(file)) {
            return null;
        }
        return new PathResource(file);
    }

    public void deleteQuietly(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path target = resolveSafe(storageKey);
            Files.deleteIfExists(target);
        } catch (Exception ex) {
            log.warn("Failed to delete GRN attachment '{}': {}", storageKey, ex.getMessage());
        }
    }

    private Path resolveSafe(String storageKey) {
        if (storageKey == null || storageKey.isBlank()
                || storageKey.contains("..")
                || storageKey.contains("/")
                || storageKey.contains("\\")) {
            throw new ApiException("Invalid attachment storage key.", HttpStatus.BAD_REQUEST);
        }
        Path resolved = rootLocation.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootLocation) || resolved.equals(rootLocation) || resolved.startsWith(tempLocation)) {
            throw new ApiException("Invalid attachment storage path.", HttpStatus.BAD_REQUEST);
        }
        return resolved;
    }
}
