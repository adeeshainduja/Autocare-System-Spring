package com.autocare.masterdata.service.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.service.dto.ServiceVehiclePriceItemDto;
import com.autocare.masterdata.service.dto.UpdateServiceVehiclePricesRequest;
import com.autocare.masterdata.service.entity.ServiceVehiclePrice;
import com.autocare.masterdata.service.entity.WorkshopService;
import com.autocare.masterdata.service.repository.ServiceRepository;
import com.autocare.masterdata.service.repository.ServiceVehiclePriceRepository;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Manages vehicle-type-specific selling prices and internal costs for workshop services.
 */
@Service
public class ServiceVehiclePriceService {

    private final ServiceRepository serviceRepository;
    private final VehicleTypeRepository vehicleTypeRepository;
    private final ServiceVehiclePriceRepository priceRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public ServiceVehiclePriceService(
            ServiceRepository serviceRepository,
            VehicleTypeRepository vehicleTypeRepository,
            ServiceVehiclePriceRepository priceRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.serviceRepository = serviceRepository;
        this.vehicleTypeRepository = vehicleTypeRepository;
        this.priceRepository = priceRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ServiceVehiclePriceItemDto> getVehiclePrices(Long serviceId, CustomUserDetails currentUser) {
        findServiceOrThrow(serviceId);
        boolean isAdmin = isAdmin(currentUser);

        List<VehicleType> activeTypes = vehicleTypeRepository.findByStatusOrderByNameAsc(VehicleTypeStatus.ACTIVE);
        Map<Long, ServiceVehiclePrice> existingByType = priceRepository.findByServiceId(serviceId).stream()
                .collect(Collectors.toMap(p -> p.getVehicleType().getId(), Function.identity()));

        return activeTypes.stream().map(vt -> {
            ServiceVehiclePrice existing = existingByType.get(vt.getId());
            BigDecimal price = existing != null ? existing.getServicePrice() : null;
            BigDecimal cost = (existing != null && isAdmin) ? existing.getServiceCost() : null;
            return new ServiceVehiclePriceItemDto(
                    vt.getId(),
                    vt.getName(),
                    vt.getStatus() != null ? vt.getStatus().getValue() : null,
                    price,
                    cost,
                    price != null
            );
        }).toList();
    }

    @Transactional
    public List<ServiceVehiclePriceItemDto> updateVehiclePrices(
            Long serviceId,
            UpdateServiceVehiclePricesRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        WorkshopService service = findServiceOrThrow(serviceId);
        User actor = resolveActor(currentUser);

        Map<Long, ServiceVehiclePrice> existingByType = priceRepository.findByServiceId(serviceId).stream()
                .collect(Collectors.toMap(p -> p.getVehicleType().getId(), Function.identity()));

        for (UpdateServiceVehiclePricesRequest.PriceEntry entry : request.prices()) {
            VehicleType vehicleType = vehicleTypeRepository.findById(entry.vehicleTypeId())
                    .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", entry.vehicleTypeId()));

            BigDecimal normalizedPrice = normalizeMoney(entry.servicePrice());
            BigDecimal normalizedCost = normalizeMoney(entry.serviceCost());

            ServiceVehiclePrice record = existingByType.get(vehicleType.getId());
            if (normalizedPrice != null || normalizedCost != null) {
                if (record == null) {
                    record = new ServiceVehiclePrice(service, vehicleType, normalizedPrice, normalizedCost);
                } else {
                    record.setServicePrice(normalizedPrice);
                    record.setServiceCost(normalizedCost);
                }
                priceRepository.save(record);
            } else if (record != null) {
                record.setServicePrice(null);
                record.setServiceCost(null);
                priceRepository.save(record);
            }
        }

        auditService.log(
                actor,
                "SERVICE_PRICES_UPDATED",
                "Services",
                String.format("Updated vehicle-type service prices and costs for '%s' (%s).", service.getName(), service.getCode()),
                httpRequest
        );

        return getVehiclePrices(serviceId, currentUser);
    }

    private BigDecimal normalizeMoney(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : null;
    }

    private WorkshopService findServiceOrThrow(Long id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service", "id", id));
    }

    private boolean isAdmin(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return false;
        }
        return userRepository.findById(currentUser.getId())
                .map(User::isAdmin)
                .orElse(false);
    }

    private User resolveActor(CustomUserDetails currentUser) {
        return userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", currentUser.getId()));
    }
}
