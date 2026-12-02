package com.autocare.workshop.jobcard.entity;

import com.autocare.masterdata.carpetcategory.entity.CarpetCategory;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/**
 * Visit-specific carpet tracking snapshot recorded at Job Card intake or update.
 * Preserves category_name even if the underlying CarpetCategory is later renamed or disabled.
 */
@Entity
@Table(name = "job_card_carpets")
@EntityListeners(AuditingEntityListener.class)
public class JobCardCarpet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_card_id", nullable = false)
    private JobCard jobCard;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "carpet_category_id")
    private CarpetCategory carpetCategory;

    @Column(name = "category_name", nullable = false, length = 100)
    private String categoryName;

    @Column(name = "quantity", nullable = false)
    private Integer quantity = 1;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public JobCardCarpet() {
    }

    public Long getId() {
        return id;
    }

    public JobCard getJobCard() {
        return jobCard;
    }

    public void setJobCard(JobCard jobCard) {
        this.jobCard = jobCard;
    }

    public CarpetCategory getCarpetCategory() {
        return carpetCategory;
    }

    public void setCarpetCategory(CarpetCategory carpetCategory) {
        this.carpetCategory = carpetCategory;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
