package com.autocare.user.repository;

import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.branches WHERE LOWER(u.email) = LOWER(:email)")
    Optional<User> findByEmailWithBranches(@Param("email") String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.branches WHERE u.id = :id")
    Optional<User> findByIdWithBranches(@Param("id") Long id);

    boolean existsByEmail(String email);

    boolean existsByRole(UserRole role);

    @EntityGraph(attributePaths = {"branches"})
    Page<User> findAll(Specification<User> spec, Pageable pageable);

    @Query("""
            SELECT DISTINCT u FROM User u
            LEFT JOIN u.branches b
            WHERE u.status = com.autocare.user.entity.UserStatus.ACTIVE
              AND (u.role = com.autocare.user.entity.UserRole.ADMIN OR b.id = :branchId)
            ORDER BY u.name ASC
            """)
    List<User> findActiveTechniciansForBranch(@Param("branchId") Long branchId);
}
