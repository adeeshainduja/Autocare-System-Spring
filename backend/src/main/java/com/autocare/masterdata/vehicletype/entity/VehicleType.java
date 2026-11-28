package com.autocare.masterdata.vehicletype.entity;

import com.autocare.masterdata.carpetcategory.entity.CarpetCategory;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * JPA entity representing a vehicle category/type (e.g. Sedan, SUV, Van, Motorcycle).
 */
@Entity
@Table(name = "vehicle_types")
@EntityListeners(AuditingEntityListener.class)
public class VehicleType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 150)
    private String name;

    @Column(name = "image", length = 255)
    private String image;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "enable_carpets", nullable = false)
    private boolean enableCarpets = false;

    @Convert(converter = VehicleTypeStatusConverter.class)
    @Column(name = "status", nullable = false, length = 20)
    private VehicleTypeStatus status = VehicleTypeStatus.ACTIVE;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "carpet_category_vehicle_type",
            joinColumns = @JoinColumn(name = "vehicle_type_id"),
            inverseJoinColumns = @JoinColumn(name = "carpet_category_id")
    )
    private Set<CarpetCategory> carpetCategories = new LinkedHashSet<>();

    public VehicleType() {
    }

    public boolean isActive() {
        return this.status == VehicleTypeStatus.ACTIVE;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isEnableCarpets() {
        return enableCarpets;
    }

    public void setEnableCarpets(boolean enableCarpets) {
        this.enableCarpets = enableCarpets;
    }

    public VehicleTypeStatus getStatus() {
        return status;
    }

    public void setStatus(VehicleTypeStatus status) {
        this.status = status;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Set<CarpetCategory> getCarpetCategories() {
        return carpetCategories;
    }

    public void setCarpetCategories(Set<CarpetCategory> carpetCategories) {
        this.carpetCategories = carpetCategories != null ? carpetCategories : new LinkedHashSet<>();
    }
}
