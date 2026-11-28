package com.autocare.masterdata.vehicletype.service;

import org.springframework.core.io.Resource;

/**
 * Storage abstraction for Vehicle Type images, isolating controllers/services
 * from underlying filesystem or future object-storage implementations.
 */
public interface VehicleTypeImageStorage {

    /**
     * Persists validated image bytes using a server-generated storage key.
     */
    String store(byte[] validatedBytes, String extension);

    /**
     * Loads a previously stored image by its server-controlled storage key.
     */
    Resource loadAsResource(String storageKey);

    /**
     * Safely removes a stored image key if present, ignoring missing files.
     */
    void deleteQuietly(String storageKey);
}
