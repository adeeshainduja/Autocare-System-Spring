package com.autocare.vehicle.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.dto.TransferVehicleOwnershipRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.dto.VehicleOwnershipHistoryDto;
import com.autocare.vehicle.entity.Vehicle;
import com.autocare.vehicle.entity.VehicleOwnershipHistory;
import com.autocare.vehicle.mapper.VehicleMapper;
import com.autocare.vehicle.repository.VehicleOwnershipHistoryRepository;
import com.autocare.vehicle.repository.VehicleRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Handles secure, optimistic-locked vehicle ownership transfers to eligible company accounts.
 * Preserves historical job card/invoice integrity by never modifying past transaction snapshots
 * and appending an immutable record to vehicle_ownership_histories.
 */
@Service
public class VehicleTransferService {

    private final VehicleRepository vehicleRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final VehicleOwnershipHistoryRepository historyRepository;
    private final VehicleMapper vehicleMapper;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public VehicleTransferService(
            VehicleRepository vehicleRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            VehicleOwnershipHistoryRepository historyRepository,
            VehicleMapper vehicleMapper,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.vehicleRepository = vehicleRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.historyRepository = historyRepository;
        this.vehicleMapper = vehicleMapper;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public Page<VehicleOwnershipHistoryDto> getOwnershipHistory(Long vehicleId, Pageable pageable) {
        if (!vehicleRepository.existsById(vehicleId)) {
            throw new ResourceNotFoundException("Vehicle", "id", vehicleId);
        }
        return historyRepository.findByVehicleIdWithDetails(vehicleId, pageable)
                .map(h -> new VehicleOwnershipHistoryDto(
                        h.getId(),
                        vehicleId,
                        h.getPreviousCustomer().getId(),
                        formatOwnerName(h.getPreviousCustomer()),
                        h.getNewCustomer().getId(),
                        formatOwnerName(h.getNewCustomer()),
                        h.getTransferredBy().getId(),
                        h.getTransferredBy().getName(),
                        h.getReason(),
                        h.getTransferredAt()
                ));
    }

    public VehicleDto transferOwnership(
            Long vehicleId,
            TransferVehicleOwnershipRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ApiException("Authentication required to transfer vehicle ownership.", HttpStatus.UNAUTHORIZED);
        }

        try {
            return transactionTemplate.execute(status -> {
                Vehicle vehicle = vehicleRepository.findByIdWithDetails(vehicleId)
                        .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", vehicleId));

                Customer previousOwner = vehicle.getCustomer();
                Customer targetCompany = customerRepository.findById(request.targetCustomerId())
                        .orElseThrow(() -> new ResourceNotFoundException("Customer", "id", request.targetCustomerId()));

                if (targetCompany.getCustomerType() != CustomerType.COMPANY) {
                    throw new ApiException(
                            "Target customer must be a registered company account.",
                            HttpStatus.BAD_REQUEST
                    );
                }

                if (targetCompany.getStatus() != CustomerStatus.ACTIVE) {
                    throw new ApiException(
                            "Target company account is inactive and cannot receive vehicle transfers.",
                            HttpStatus.BAD_REQUEST
                    );
                }

                if (previousOwner.getId().equals(targetCompany.getId())) {
                    throw new ApiException(
                            "Vehicle is already owned by this company.",
                            HttpStatus.CONFLICT
                    );
                }

                if (!previousOwner.getId().equals(request.expectedCurrentCustomerId())) {
                    throw new ApiException(
                            "Vehicle ownership has changed since you loaded this record. Please refresh and try again.",
                            HttpStatus.CONFLICT
                    );
                }

                if (!vehicle.getVersion().equals(request.expectedVersion())) {
                    throw new ApiException(
                            "Vehicle record was modified concurrently. Please refresh and try again.",
                            HttpStatus.CONFLICT
                    );
                }

                User actor = userRepository.findById(currentUser.getId())
                        .orElseThrow(() -> new ApiException("Authenticated user not found.", HttpStatus.UNAUTHORIZED));

                String normalizedReason = normalizeReason(request.reason());

                vehicle.setCustomer(targetCompany);
                Vehicle updated = vehicleRepository.saveAndFlush(vehicle);

                VehicleOwnershipHistory history = new VehicleOwnershipHistory(
                        updated,
                        previousOwner,
                        targetCompany,
                        actor,
                        normalizedReason,
                        extractClientIp(httpRequest)
                );
                historyRepository.saveAndFlush(history);

                auditService.log(
                        actor,
                        "VEHICLE_OWNERSHIP_TRANSFERRED",
                        "Vehicles",
                        String.format(
                                "Transferred vehicle #%d (%s) from customer #%d to company #%d. Reason: %s",
                                updated.getId(),
                                updated.getVehicleNumberNormalized(),
                                previousOwner.getId(),
                                targetCompany.getId(),
                                normalizedReason != null ? normalizedReason : "N/A"
                        ),
                        httpRequest
                );

                return vehicleMapper.toDto(updated);
            });
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(
                    "Concurrent modification detected while transferring vehicle ownership. Please refresh and retry.",
                    HttpStatus.CONFLICT
            );
        }
    }

    private String formatOwnerName(Customer customer) {
        if (customer == null) {
            return "Unknown";
        }
        if (customer.getCustomerType() == CustomerType.COMPANY && customer.getCompanyName() != null) {
            return customer.getCompanyName();
        }
        return customer.getCustomerName();
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new ApiException("Transfer reason is required.", HttpStatus.BAD_REQUEST);
        }
        return reason.trim();
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
