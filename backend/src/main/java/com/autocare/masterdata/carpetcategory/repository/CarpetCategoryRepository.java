package com.autocare.masterdata.carpetcategory.repository;

import com.autocare.masterdata.carpetcategory.entity.CarpetCategory;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface CarpetCategoryRepository extends JpaRepository<CarpetCategory, Long>, JpaSpecificationExecutor<CarpetCategory> {

    List<CarpetCategory> findByStatusOrderByNameAsc(CarpetCategoryStatus status);

    List<CarpetCategory> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
