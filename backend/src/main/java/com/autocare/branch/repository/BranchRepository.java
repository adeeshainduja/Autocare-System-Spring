package com.autocare.branch.repository;

import com.autocare.branch.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BranchRepository extends JpaRepository<Branch, Long> {

    Optional<Branch> findByBranchCode(String branchCode);

    boolean existsByBranchCode(String branchCode);

    List<Branch> findByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc();

    Optional<Branch> findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc();

    Optional<Branch> findByIdAndIsActiveTrue(Long id);

    @Query("SELECT b FROM Branch b JOIN b.users u WHERE u.id = :userId AND b.isActive = true ORDER BY b.isMainBranch DESC, b.branchName ASC")
    List<Branch> findActiveBranchesByUserId(@Param("userId") Long userId);
}
