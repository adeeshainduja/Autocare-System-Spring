package com.autocare.company.service;

import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.company.dto.RegisterCompanyVehicleRequest;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.vehicle.dto.CreateVehicleRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.entity.Vehicle;
import com.autocare.vehicle.repository.VehicleRepository;
import com.autocare.vehicle.service.VehicleService;
import com.autocare.vehicle.util.VehicleNumberNormalizer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Coordinates Company Fleet operations by validating company ownership/status
 * and delegating vehicle persistence, normalization, and audit logging to VehicleService.
 */
@Service
public class CompanyFleetService {

    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;
    private final VehicleService vehicleService;

    public CompanyFleetService(
            CustomerRepository customerRepository,
            VehicleRepository vehicleRepository,
            VehicleService vehicleService
    ) {
        this.customerRepository = customerRepository;
        this.vehicleRepository = vehicleRepository;
        this.vehicleService = vehicleService;
    }

    @Transactional(readOnly = true)
    public Page<VehicleDto> listCompanyVehicles(
            Long companyId,
            String search,
            Long vehicleTypeId,
            Pageable pageable
    ) {
        requireCompany(companyId);
        return vehicleService.listVehicles(search, companyId, vehicleTypeId, pageable);
    }

    public VehicleDto registerCompanyVehicle(
            Long companyId,
            RegisterCompanyVehicleRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Customer company = requireCompany(companyId);
        if (company.getStatus() != CustomerStatus.ACTIVE) {
            throw new ApiException(
                    "Cannot register vehicles under an inactive company account.",
                    HttpStatus.BAD_REQUEST
            );
        }

        String normalized = VehicleNumberNormalizer.normalizeRequired(request.vehicleNumber());
        Optional<Vehicle> existing = vehicleRepository.findByVehicleNumberNormalizedWithDetails(normalized);
        if (existing.isPresent()) {
            Vehicle found = existing.get();
            if (found.getCustomer() != null && found.getCustomer().getId().equals(companyId)) {
                throw new ApiException(
                        String.format("Vehicle '%s' is already registered under this company.", normalized),
                        HttpStatus.CONFLICT
                );
            }
            throw new ApiException(
                    String.format(
                            "Vehicle '%s' is already registered to another owner. An authorized ownership transfer workflow is required.",
                            normalized
                    ),
                    HttpStatus.CONFLICT
            );
        }

        CreateVehicleRequest createRequest = new CreateVehicleRequest(
                companyId,
                request.vehicleTypeId(),
                request.vehicleNumber(),
                request.makeModel(),
                request.brand(),
                request.model(),
                request.yearOfManufacture(),
                request.color(),
                request.chassisNumber(),
                request.engineNumber(),
                request.driverName(),
                request.driverMobile(),
                request.currentMileage(),
                request.nextServiceMileage(),
                request.notes()
        );

        return vehicleService.createVehicle(createRequest, currentUser, httpRequest);
    }

    private Customer requireCompany(Long companyId) {
        Customer customer = customerRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));
        if (customer.getCustomerType() != CustomerType.COMPANY) {
            throw new ResourceNotFoundException("Company", "id", companyId);
        }
        return customer;
    }
}
