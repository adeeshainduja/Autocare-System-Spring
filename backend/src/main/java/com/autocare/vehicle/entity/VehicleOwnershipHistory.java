package com.autocare.vehicle.entity;

import com.autocare.customer.entity.Customer;
import com.autocare.user.entity.User;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/**
 * Append-only immutable audit entity recording vehicle ownership transfers.
 * Table: vehicle_ownership_histories.
 */
@Entity
@Immutable
@Table(name = "vehicle_ownership_histories")
public class VehicleOwnershipHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false, updatable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "previous_customer_id", nullable = false, updatable = false)
    private Customer previousCustomer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "new_customer_id", nullable = false, updatable = false)
    private Customer newCustomer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transferred_by", nullable = false, updatable = false)
    private User transferredBy;

    @Column(name = "reason", length = 500, updatable = false)
    private String reason;

    @Column(name = "ip_address", length = 45, updatable = false)
    private String ipAddress;

    @Column(name = "transferred_at", nullable = false, updatable = false)
    private Instant transferredAt;

    protected VehicleOwnershipHistory() {
    }

    public VehicleOwnershipHistory(
            Vehicle vehicle,
            Customer previousCustomer,
            Customer newCustomer,
            User transferredBy,
            String reason,
            String ipAddress
    ) {
        this.vehicle = vehicle;
        this.previousCustomer = previousCustomer;
        this.newCustomer = newCustomer;
        this.transferredBy = transferredBy;
        this.reason = reason;
        this.ipAddress = ipAddress;
        this.transferredAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Customer getPreviousCustomer() {
        return previousCustomer;
    }

    public Customer getNewCustomer() {
        return newCustomer;
    }

    public User getTransferredBy() {
        return transferredBy;
    }

    public String getReason() {
        return reason;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public Instant getTransferredAt() {
        return transferredAt;
    }
}
