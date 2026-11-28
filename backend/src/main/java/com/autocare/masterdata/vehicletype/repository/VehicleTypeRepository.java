package com.autocare.masterdata.vehicletype.repository;

import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VehicleTypeRepository extends JpaRepository<VehicleType, Long>, JpaSpecificationExecutor<VehicleType> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT vt FROM VehicleType vt WHERE vt.id = :id")
    Optional<VehicleType> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT vt FROM VehicleType vt LEFT JOIN FETCH vt.carpetCategories WHERE vt.id = :id")
    Optional<VehicleType> findByIdWithCarpetCategories(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT vt FROM VehicleType vt LEFT JOIN FETCH vt.carpetCategories WHERE vt.id = :id")
    Optional<VehicleType> findByIdWithCarpetCategoriesForUpdate(@Param("id") Long id);

    @Query(
            value = "SELECT vehicle_type_id, COUNT(*) FROM carpet_category_vehicle_type WHERE vehicle_type_id IN (:ids) GROUP BY vehicle_type_id",
            nativeQuery = true
    )
    List<Object[]> countCarpetCategoriesByVehicleTypeIds(@Param("ids") List<Long> ids);

    List<VehicleType> findByStatusOrderByNameAsc(VehicleTypeStatus status);

    List<VehicleType> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
