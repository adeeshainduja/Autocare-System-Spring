package com.autocare.masterdata.service.repository;

import com.autocare.masterdata.service.entity.ServiceVehiclePrice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ServiceVehiclePriceRepository extends JpaRepository<ServiceVehiclePrice, Long> {

    List<ServiceVehiclePrice> findByServiceId(Long serviceId);

    Optional<ServiceVehiclePrice> findByServiceIdAndVehicleTypeId(Long serviceId, Long vehicleTypeId);
}
