package com.autocare.vehicle.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.dto.CreateVehicleRequest;
import com.autocare.vehicle.dto.UpdateVehicleRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.dto.VehicleSearchResponse;
import com.autocare.vehicle.entity.Vehicle;
import com.autocare.vehicle.mapper.VehicleMapper;
import com.autocare.vehicle.repository.VehicleRepository;
import com.autocare.vehicle.util.VehicleNumberNormalizer;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Business logic for Vehicle Registration, Normalized Search, and Updates.
 * Relies on database-level UNIQUE constraint on vehicle_number_normalized
 * for race-condition safety during concurrent registrations.
 */
@Service
public class VehicleService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "vehicleNumber", "vehicleNumberNormalized", "brand", "model",
            "currentMileage", "createdAt", "updatedAt"
    );

    private final VehicleRepository vehicleRepository;
    private final CustomerRepository customerRepository;
    private final VehicleTypeRepository vehicleTypeRepository;
    private final VehicleMapper vehicleMapper;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public VehicleService(
            VehicleRepository vehicleRepository,
            CustomerRepository customerRepository,
            VehicleTypeRepository vehicleTypeRepository,
            VehicleMapper vehicleMapper,
            UserRepository userRepository,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.vehicleRepository = vehicleRepository;
        this.customerRepository = customerRepository;
        this.vehicleTypeRepository = vehicleTypeRepository;
        this.vehicleMapper = vehicleMapper;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public Page<VehicleDto> listVehicles(
            String search,
            Long customerId,
            Long vehicleTypeId,
            Pageable pageable
    ) {
        validateSortFields(pageable.getSort());
        if (search != null && search.trim().length() > 150) {
            throw new ApiException("Search query must not exceed 150 characters.", HttpStatus.BAD_REQUEST);
        }

        Specification<Vehicle> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                String normalizedSearch = VehicleNumberNormalizer.normalize(search);

                var customerJoin = root.join("customer", JoinType.INNER);
                List<Predicate> searchOr = new ArrayList<>();
                searchOr.add(cb.like(cb.lower(root.get("vehicleNumber")), pattern));
                searchOr.add(cb.like(cb.lower(root.get("brand")), pattern));
                searchOr.add(cb.like(cb.lower(root.get("model")), pattern));
                searchOr.add(cb.like(cb.lower(root.get("makeModel")), pattern));
                searchOr.add(cb.like(cb.lower(root.get("driverName")), pattern));
                searchOr.add(cb.like(cb.lower(customerJoin.get("customerName")), pattern));
                searchOr.add(cb.like(cb.lower(customerJoin.get("companyName")), pattern));

                if (!normalizedSearch.isEmpty()) {
                    searchOr.add(cb.like(root.get("vehicleNumberNormalized"), "%" + normalizedSearch + "%"));
                }
                predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
            }

            if (customerId != null) {
                predicates.add(cb.equal(root.get("customer").get("id"), customerId));
            }

            if (vehicleTypeId != null) {
                predicates.add(cb.equal(root.get("vehicleType").get("id"), vehicleTypeId));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return vehicleRepository.findAll(spec, pageable).map(vehicleMapper::toDto);
    }

    @Transactional(readOnly = true)
    public VehicleDto getVehicleById(Long id) {
        Vehicle vehicle = vehicleRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));
        return vehicleMapper.toDto(vehicle);
    }

    @Transactional(readOnly = true)
    public VehicleSearchResponse searchByNumber(String rawNumber) {
        if (rawNumber == null || rawNumber.isBlank()) {
            throw new ApiException("Please enter a vehicle registration number.", HttpStatus.BAD_REQUEST);
        }

        String trimmed = rawNumber.trim();
        if (trimmed.length() > 50) {
            throw new ApiException("Vehicle registration number must not exceed 50 characters.", HttpStatus.BAD_REQUEST);
        }

        String normalized = VehicleNumberNormalizer.normalizeRequired(trimmed);
        Optional<Vehicle> found = vehicleRepository.findByVehicleNumberNormalizedWithDetails(normalized);

        if (found.isEmpty()) {
            return new VehicleSearchResponse(
                    false,
                    normalized,
                    "New Vehicle – Ready for Registration",
                    null
            );
        }

        return new VehicleSearchResponse(
                true,
                normalized,
                "Existing Vehicle Found – Details Loaded",
                vehicleMapper.toDto(found.get())
        );
    }

    public VehicleDto createVehicle(
            CreateVehicleRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String normalizedNumber = VehicleNumberNormalizer.normalizeRequired(request.vehicleNumber());

        try {
            return transactionTemplate.execute(status -> {
                Customer customer = customerRepository.findById(request.customerId())
                        .orElseThrow(() -> new ResourceNotFoundException("Customer", "id", request.customerId()));

                VehicleType vehicleType = vehicleTypeRepository.findById(request.vehicleTypeId())
                        .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", request.vehicleTypeId()));

                if (!vehicleType.isActive()) {
                    throw new ApiException(
                            "Selected vehicle type is inactive. Please choose an active vehicle type.",
                            HttpStatus.BAD_REQUEST
                    );
                }

                if (vehicleRepository.existsByVehicleNumberNormalized(normalizedNumber)) {
                    throw new ApiException(
                            String.format("A vehicle with registration number '%s' is already registered.", normalizedNumber),
                            HttpStatus.CONFLICT
                    );
                }

                Vehicle entity = vehicleMapper.toEntity(request, customer, vehicleType, normalizedNumber);
                Vehicle saved = vehicleRepository.saveAndFlush(entity);

                auditService.log(
                        resolveActor(currentUser),
                        "VEHICLE_CREATED",
                        "Vehicles",
                        String.format("Registered vehicle #%d (%s) for customer #%d.",
                                saved.getId(), saved.getVehicleNumberNormalized(), customer.getId()),
                        httpRequest
                );

                return vehicleMapper.toDto(saved);
            });
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(
                    "Vehicle record was modified concurrently. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateVehicleNumberViolation(ex)) {
                throw new ApiException(
                        String.format("A vehicle with registration number '%s' is already registered.", normalizedNumber),
                        HttpStatus.CONFLICT
                );
            }
            throw ex;
        }
    }

    public VehicleDto updateVehicle(
            Long id,
            UpdateVehicleRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String normalizedNumber = VehicleNumberNormalizer.normalizeRequired(request.vehicleNumber());

        try {
            return transactionTemplate.execute(status -> {
                Vehicle existing = vehicleRepository.findByIdWithDetails(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));

                if (request.expectedVersion() != null && !existing.getVersion().equals(request.expectedVersion())) {
                    throw new ApiException(
                            "Vehicle record was modified concurrently. Please refresh and try again.",
                            HttpStatus.CONFLICT
                    );
                }

                VehicleType targetType = existing.getVehicleType();
                if (!existing.getVehicleType().getId().equals(request.vehicleTypeId())) {
                    targetType = vehicleTypeRepository.findById(request.vehicleTypeId())
                            .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", request.vehicleTypeId()));
                    if (!targetType.isActive()) {
                        throw new ApiException(
                                "Selected vehicle type is inactive. Please choose an active vehicle type.",
                                HttpStatus.BAD_REQUEST
                        );
                    }
                }

                if (vehicleRepository.existsByVehicleNumberNormalizedAndIdNot(normalizedNumber, id)) {
                    throw new ApiException(
                            String.format("Another vehicle with registration number '%s' is already registered.", normalizedNumber),
                            HttpStatus.CONFLICT
                    );
                }

                vehicleMapper.updateEntity(existing, request, targetType, normalizedNumber);
                Vehicle updated = vehicleRepository.saveAndFlush(existing);

                auditService.log(
                        resolveActor(currentUser),
                        "VEHICLE_UPDATED",
                        "Vehicles",
                        String.format("Updated vehicle #%d (%s).", updated.getId(), updated.getVehicleNumberNormalized()),
                        httpRequest
                );

                return vehicleMapper.toDto(updated);
            });
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(
                    "Vehicle record was modified concurrently. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateVehicleNumberViolation(ex)) {
                throw new ApiException(
                        String.format("Another vehicle with registration number '%s' is already registered.", normalizedNumber),
                        HttpStatus.CONFLICT
                );
            }
            throw ex;
        }
    }

    private boolean isDuplicateVehicleNumberViolation(DataIntegrityViolationException ex) {
        String message = ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage();
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase();
        return lower.contains("uk_vehicles_number_normalized")
                || lower.contains("vehicle_number_normalized");
    }

    private void validateSortFields(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return;
        }
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new ApiException(
                        String.format("Sorting by '%s' is not supported.", order.getProperty()),
                        HttpStatus.BAD_REQUEST
                );
            }
        }
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return null;
        }
        return userRepository.findById(currentUser.getId()).orElse(null);
    }
}
