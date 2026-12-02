package com.autocare.masterdata.service.entity;

import com.autocare.masterdata.vehicletype.entity.VehicleType;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Vehicle-type-specific selling price and internal labor cost for a master workshop service.
 */
@Entity
@Table(
        name = "service_vehicle_prices",
        uniqueConstraints = @UniqueConstraint(name = "uk_service_vehicle_price", columnNames = {"service_id", "vehicle_type_id"})
)
@EntityListeners(AuditingEntityListener.class)
public class ServiceVehiclePrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private WorkshopService service;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_type_id", nullable = false)
    private VehicleType vehicleType;

    @Column(name = "service_price", precision = 15, scale = 2)
    private BigDecimal servicePrice;

    @Column(name = "service_cost", precision = 15, scale = 2)
    private BigDecimal serviceCost;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ServiceVehiclePrice() {
    }

    public ServiceVehiclePrice(WorkshopService service, VehicleType vehicleType, BigDecimal servicePrice, BigDecimal serviceCost) {
        this.service = service;
        this.vehicleType = vehicleType;
        this.servicePrice = servicePrice;
        this.serviceCost = serviceCost;
    }

    public boolean isConfigured() {
        return servicePrice != null;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public WorkshopService getService() {
        return service;
    }

    public void setService(WorkshopService service) {
        this.service = service;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(VehicleType vehicleType) {
        this.vehicleType = vehicleType;
    }

    public BigDecimal getServicePrice() {
        return servicePrice;
    }

    public void setServicePrice(BigDecimal servicePrice) {
        this.servicePrice = servicePrice;
    }

    public BigDecimal getServiceCost() {
        return serviceCost;
    }

    public void setServiceCost(BigDecimal serviceCost) {
        this.serviceCost = serviceCost;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
