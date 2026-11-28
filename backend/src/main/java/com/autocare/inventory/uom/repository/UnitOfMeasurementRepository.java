package com.autocare.inventory.uom.repository;

import com.autocare.inventory.uom.entity.UnitOfMeasurement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UnitOfMeasurementRepository extends JpaRepository<UnitOfMeasurement, Long> {

    List<UnitOfMeasurement> findByActiveTrueOrderByNameAsc();

    List<UnitOfMeasurement> findAllByOrderByNameAsc();
}
