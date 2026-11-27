package com.autocare.masterdata.service.mapper;

import com.autocare.masterdata.service.dto.CreateServiceRequest;
import com.autocare.masterdata.service.dto.ServiceDto;
import com.autocare.masterdata.service.dto.UpdateServiceRequest;
import com.autocare.masterdata.service.entity.WorkshopService;
import org.springframework.stereotype.Component;

/**
 * Maps between WorkshopService JPA entities and API DTOs.
 */
@Component
public class ServiceMapper {

    public ServiceDto toDto(WorkshopService entity) {
        if (entity == null) {
            return null;
        }
        return new ServiceDto(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public WorkshopService toEntity(CreateServiceRequest request) {
        return new WorkshopService(
                request.code().trim(),
                request.name().trim(),
                normalizeOptionalText(request.description()),
                request.status()
        );
    }

    public void updateEntity(WorkshopService entity, UpdateServiceRequest request) {
        entity.setCode(request.code().trim());
        entity.setName(request.name().trim());
        entity.setDescription(normalizeOptionalText(request.description()));
        entity.setStatus(request.status());
    }

    private String normalizeOptionalText(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
