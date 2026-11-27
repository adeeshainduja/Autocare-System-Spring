package com.autocare.vehicle.mapper;

import com.autocare.customer.entity.Customer;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.vehicle.dto.CreateVehicleRequest;
import com.autocare.vehicle.dto.UpdateVehicleRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.entity.Vehicle;
import org.springframework.stereotype.Component;

/**
 * Maps between Vehicle JPA entities and API DTOs.
 */
@Component
public class VehicleMapper {

    public VehicleDto toDto(Vehicle entity) {
        if (entity == null) {
            return null;
        }
        Customer customer = entity.getCustomer();
        VehicleType vehicleType = entity.getVehicleType();

        return new VehicleDto(
                entity.getId(),
                customer != null ? customer.getId() : null,
                customer != null ? customer.getCustomerName() : null,
                customer != null ? customer.getCustomerType() : null,
                customer != null ? customer.getCompanyName() : null,
                vehicleType != null ? vehicleType.getId() : null,
                vehicleType != null ? vehicleType.getName() : null,
                vehicleType != null ? vehicleType.getStatus() : null,
                entity.getVehicleNumber(),
                entity.getVehicleNumberNormalized(),
                entity.getMakeModel(),
                entity.getBrand(),
                entity.getModel(),
                entity.getYearOfManufacture(),
                entity.getColor(),
                entity.getChassisNumber(),
                entity.getEngineNumber(),
                entity.getDriverName(),
                entity.getDriverMobile(),
                entity.getCurrentMileage(),
                entity.getNextServiceMileage(),
                entity.getNotes(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public Vehicle toEntity(
            CreateVehicleRequest request,
            Customer customer,
            VehicleType vehicleType,
            String normalizedNumber
    ) {
        Vehicle vehicle = new Vehicle();
        vehicle.setCustomer(customer);
        vehicle.setVehicleType(vehicleType);
        vehicle.setVehicleNumber(request.vehicleNumber().trim());
        vehicle.setVehicleNumberNormalized(normalizedNumber);
        vehicle.setBrand(normalizeOptionalText(request.brand()));
        vehicle.setModel(normalizeOptionalText(request.model()));
        vehicle.setMakeModel(resolveMakeModel(request.makeModel(), request.brand(), request.model()));
        vehicle.setYearOfManufacture(normalizeOptionalText(request.yearOfManufacture()));
        vehicle.setColor(normalizeOptionalText(request.color()));
        vehicle.setChassisNumber(normalizeOptionalText(request.chassisNumber()));
        vehicle.setEngineNumber(normalizeOptionalText(request.engineNumber()));
        vehicle.setDriverName(normalizeOptionalText(request.driverName()));
        vehicle.setDriverMobile(normalizeOptionalText(request.driverMobile()));
        vehicle.setCurrentMileage(request.currentMileage() != null ? request.currentMileage() : 0);
        vehicle.setNextServiceMileage(request.nextServiceMileage());
        vehicle.setNotes(normalizeOptionalText(request.notes()));
        return vehicle;
    }

    public void updateEntity(
            Vehicle vehicle,
            UpdateVehicleRequest request,
            VehicleType vehicleType,
            String normalizedNumber
    ) {
        vehicle.setVehicleType(vehicleType);
        vehicle.setVehicleNumber(request.vehicleNumber().trim());
        vehicle.setVehicleNumberNormalized(normalizedNumber);
        vehicle.setBrand(normalizeOptionalText(request.brand()));
        vehicle.setModel(normalizeOptionalText(request.model()));
        vehicle.setMakeModel(resolveMakeModel(request.makeModel(), request.brand(), request.model()));
        vehicle.setYearOfManufacture(normalizeOptionalText(request.yearOfManufacture()));
        vehicle.setColor(normalizeOptionalText(request.color()));
        vehicle.setChassisNumber(normalizeOptionalText(request.chassisNumber()));
        vehicle.setEngineNumber(normalizeOptionalText(request.engineNumber()));
        vehicle.setDriverName(normalizeOptionalText(request.driverName()));
        vehicle.setDriverMobile(normalizeOptionalText(request.driverMobile()));
        vehicle.setCurrentMileage(request.currentMileage() != null ? request.currentMileage() : 0);
        vehicle.setNextServiceMileage(request.nextServiceMileage());
        vehicle.setNotes(normalizeOptionalText(request.notes()));
    }

    private String resolveMakeModel(String makeModel, String brand, String model) {
        String explicit = normalizeOptionalText(makeModel);
        if (explicit != null) {
            return explicit;
        }
        String b = normalizeOptionalText(brand);
        String m = normalizeOptionalText(model);
        if (b != null && m != null) {
            String combined = b + " " + m;
            return combined.length() > 100 ? combined.substring(0, 100) : combined;
        }
        return b != null ? b : m;
    }

    private String normalizeOptionalText(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
