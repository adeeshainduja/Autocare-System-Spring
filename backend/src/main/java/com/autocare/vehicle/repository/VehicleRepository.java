package com.autocare.vehicle.repository;

import com.autocare.vehicle.entity.Vehicle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long>, JpaSpecificationExecutor<Vehicle> {

    @Override
    @EntityGraph(attributePaths = {"customer", "vehicleType"})
    Page<Vehicle> findAll(Specification<Vehicle> spec, Pageable pageable);

    @Query("SELECT v FROM Vehicle v JOIN FETCH v.customer JOIN FETCH v.vehicleType WHERE v.id = :id")
    Optional<Vehicle> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT v FROM Vehicle v JOIN FETCH v.customer JOIN FETCH v.vehicleType WHERE v.vehicleNumberNormalized = :normalized")
    Optional<Vehicle> findByVehicleNumberNormalizedWithDetails(@Param("normalized") String normalized);

    @Query("SELECT v FROM Vehicle v JOIN FETCH v.customer JOIN FETCH v.vehicleType WHERE v.customer.id = :customerId ORDER BY v.id DESC")
    List<Vehicle> findByCustomerIdWithDetailsOrderByIdDesc(@Param("customerId") Long customerId);

    boolean existsByVehicleNumberNormalized(String normalized);

    boolean existsByVehicleNumberNormalizedAndIdNot(String normalized, Long id);

    long countByCustomerId(Long customerId);

    @Query("SELECT v.customer.id, COUNT(v.id) FROM Vehicle v WHERE v.customer.id IN :customerIds GROUP BY v.customer.id")
    List<Object[]> countVehiclesByCustomerIds(@Param("customerIds") List<Long> customerIds);
}
