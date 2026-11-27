package com.autocare.vehicle.repository;

import com.autocare.vehicle.entity.VehicleOwnershipHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehicleOwnershipHistoryRepository extends JpaRepository<VehicleOwnershipHistory, Long> {

    @Query(
            value = """
                    SELECT h FROM VehicleOwnershipHistory h
                    JOIN FETCH h.previousCustomer
                    JOIN FETCH h.newCustomer
                    JOIN FETCH h.transferredBy
                    WHERE h.vehicle.id = :vehicleId
                    """,
            countQuery = "SELECT COUNT(h) FROM VehicleOwnershipHistory h WHERE h.vehicle.id = :vehicleId"
    )
    Page<VehicleOwnershipHistory> findByVehicleIdWithDetails(
            @Param("vehicleId") Long vehicleId,
            Pageable pageable
    );
}
