package com.autocare.masterdata.vehicletype.repository;

import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VehicleTypeRepository extends JpaRepository<VehicleType, Long> {

    List<VehicleType> findByStatusOrderByNameAsc(VehicleTypeStatus status);

    List<VehicleType> findAllByOrderByNameAsc();
}
