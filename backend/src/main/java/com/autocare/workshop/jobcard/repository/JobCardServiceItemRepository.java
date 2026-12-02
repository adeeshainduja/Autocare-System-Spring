package com.autocare.workshop.jobcard.repository;

import com.autocare.workshop.jobcard.entity.JobCardServiceItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobCardServiceItemRepository extends JpaRepository<JobCardServiceItem, Long> {

    List<JobCardServiceItem> findByJobCardIdOrderByIdAsc(Long jobCardId);

    Optional<JobCardServiceItem> findByIdAndJobCardId(Long id, Long jobCardId);
}
