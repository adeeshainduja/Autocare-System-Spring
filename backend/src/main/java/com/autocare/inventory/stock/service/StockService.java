package com.autocare.inventory.stock.service;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.product.repository.ProductRepository;
import com.autocare.inventory.stock.dto.StockAvailabilityDto;
import com.autocare.inventory.stock.dto.StockBatchDto;
import com.autocare.inventory.stock.dto.StockMovementDto;
import com.autocare.inventory.stock.repository.StockBatchRepository;
import com.autocare.inventory.stock.repository.StockMovementRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Branch-scoped read-only stock availability, batch traceability, and movement ledger queries.
 */
@Service
public class StockService {

    private final StockBatchRepository stockBatchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;
    private final BranchContextService branchContextService;
    private final UserRepository userRepository;

    public StockService(
            StockBatchRepository stockBatchRepository,
            StockMovementRepository stockMovementRepository,
            ProductRepository productRepository,
            BranchContextService branchContextService,
            UserRepository userRepository
    ) {
        this.stockBatchRepository = stockBatchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.productRepository = productRepository;
        this.branchContextService = branchContextService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public StockAvailabilityDto getAvailableStock(
            Long productId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);

        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        BigDecimal available = stockBatchRepository.sumAvailableQuantityByBranchAndProduct(
                activeBranch.getId(),
                product.getId()
        );
        BigDecimal normalized = (available != null ? available : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        return new StockAvailabilityDto(
                product.getId(),
                product.getName(),
                product.getSku(),
                activeBranch.getId(),
                activeBranch.getBranchCode(),
                activeBranch.getBranchName(),
                normalized,
                product.getUom() != null ? product.getUom().getName() : null,
                product.getUom() != null ? product.getUom().getCode() : null
        );
    }

    @Transactional(readOnly = true)
    public Page<StockBatchDto> listBranchBatches(
            Long productId,
            String status,
            Pageable pageable,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);
        boolean includeCosts = actor.isAdmin();

        String normalizedStatus = (status != null && !status.isBlank()) ? status.trim().toLowerCase() : null;
        return stockBatchRepository.findByBranchFiltered(activeBranch.getId(), productId, normalizedStatus, pageable)
                .map(batch -> StockBatchDto.fromEntity(batch, includeCosts));
    }

    @Transactional(readOnly = true)
    public Page<StockMovementDto> listBranchMovements(
            Long productId,
            String movementType,
            Pageable pageable,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        User actor = resolveActor(currentUser);
        Branch activeBranch = requireActiveBranch(actor, httpRequest);
        boolean includeCosts = actor.isAdmin();

        String normalizedType = (movementType != null && !movementType.isBlank()) ? movementType.trim().toLowerCase() : null;
        return stockMovementRepository.findByBranchFiltered(activeBranch.getId(), productId, normalizedType, pageable)
                .map(movement -> StockMovementDto.fromEntity(movement, includeCosts));
    }

    private Branch requireActiveBranch(User actor, HttpServletRequest httpRequest) {
        Branch activeBranch = branchContextService.getActiveBranch(actor, httpRequest);
        if (activeBranch == null) {
            throw new ApiException("No active branch is selected or assigned to your account.", HttpStatus.FORBIDDEN);
        }
        if (!branchContextService.canAccessBranch(actor, activeBranch.getId())) {
            throw new ApiException("Unauthorized access to the selected branch.", HttpStatus.FORBIDDEN);
        }
        return activeBranch;
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ApiException("Authentication required.", HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ApiException("Authenticated user not found.", HttpStatus.UNAUTHORIZED));
    }
}
