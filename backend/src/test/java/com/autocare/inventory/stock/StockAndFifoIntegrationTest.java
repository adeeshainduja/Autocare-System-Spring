package com.autocare.inventory.stock;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.inventory.grn.dto.CreateGrnItemRequest;
import com.autocare.inventory.grn.dto.CreateGrnRequest;
import com.autocare.inventory.grn.dto.GrnDto;
import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.grn.repository.GoodsReceivedNoteRepository;
import com.autocare.inventory.grn.service.GrnNumberService;
import com.autocare.inventory.grn.service.GrnService;
import com.autocare.inventory.product.dto.CreateProductRequest;
import com.autocare.inventory.product.dto.ProductDto;
import com.autocare.inventory.product.service.ProductService;
import com.autocare.inventory.stock.dto.FifoAllocationDto;
import com.autocare.inventory.stock.entity.StockBatch;
import com.autocare.inventory.stock.entity.StockMovement;
import com.autocare.inventory.stock.repository.StockBatchRepository;
import com.autocare.inventory.stock.repository.StockMovementRepository;
import com.autocare.inventory.stock.service.FifoStockService;
import com.autocare.inventory.stock.service.GrnConfirmationService;
import com.autocare.inventory.supplier.dto.CreateSupplierRequest;
import com.autocare.inventory.supplier.dto.SupplierDto;
import com.autocare.inventory.supplier.entity.Supplier;
import com.autocare.inventory.supplier.repository.SupplierRepository;
import com.autocare.inventory.supplier.service.SupplierService;
import com.autocare.inventory.uom.entity.UnitOfMeasurement;
import com.autocare.inventory.uom.repository.UnitOfMeasurementRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class StockAndFifoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private SupplierService supplierService;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private UnitOfMeasurementRepository uomRepository;

    @Autowired
    private GrnService grnService;

    @Autowired
    private GrnConfirmationService grnConfirmationService;

    @Autowired
    private FifoStockService fifoStockService;

    @Autowired
    private GoodsReceivedNoteRepository grnRepository;

    @Autowired
    private GrnNumberService grnNumberService;

    @Autowired
    private StockBatchRepository stockBatchRepository;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    private User adminUser;
    private User staffBranchA;
    private User staffBranchB;
    private Branch branchA;
    private Branch branchB;
    private SupplierDto supplier;
    private ProductDto discreteProduct;
    private ProductDto fractionalProduct;

    @BeforeEach
    void setUp() {
        branchA = branchRepository.findByBranchCode("MAIN").orElseGet(() ->
                branchRepository.save(new Branch("MAIN", "Main Branch", "Colombo", "0112223344", "main@autocare.lk", true, true))
        );
        branchB = branchRepository.findByBranchCode("BR-B").orElseGet(() ->
                branchRepository.save(new Branch("BR-B", "Kandy Branch", "Kandy", "0812223344", "kandy@autocare.lk", false, true))
        );

        adminUser = userRepository.findByEmail("stock-admin@autocare.lk").orElseGet(() -> {
            User u = new User();
            u.setName("Stock Admin");
            u.setEmail("stock-admin@autocare.lk");
            u.setPassword(passwordEncoder.encode("Password123!"));
            u.setRole(UserRole.ADMIN);
            u.setStatus(UserStatus.ACTIVE);
            u.setBranches(new HashSet<>(List.of(branchA, branchB)));
            return userRepository.save(u);
        });

        staffBranchA = userRepository.findByEmail("stock-staff-a@autocare.lk").orElseGet(() -> {
            User u = new User();
            u.setName("Colombo Staff");
            u.setEmail("stock-staff-a@autocare.lk");
            u.setPassword(passwordEncoder.encode("Password123!"));
            u.setRole(UserRole.STAFF);
            u.setStatus(UserStatus.ACTIVE);
            u.setBranches(new HashSet<>(List.of(branchA)));
            return userRepository.save(u);
        });

        staffBranchB = userRepository.findByEmail("stock-staff-b@autocare.lk").orElseGet(() -> {
            User u = new User();
            u.setName("Kandy Staff");
            u.setEmail("stock-staff-b@autocare.lk");
            u.setPassword(passwordEncoder.encode("Password123!"));
            u.setRole(UserRole.STAFF);
            u.setStatus(UserStatus.ACTIVE);
            u.setBranches(new HashSet<>(List.of(branchB)));
            return userRepository.save(u);
        });

        CustomUserDetails adminDetails = new CustomUserDetails(adminUser);
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        supplier = supplierService.createSupplier(
                new CreateSupplierRequest("Stock Supplier " + suffix, "REG-" + suffix, "Colombo", "0771234567", null, null, true),
                adminDetails,
                null
        );

        UnitOfMeasurement pktUom = uomRepository.findAll().stream()
                .filter(u -> "PKT".equalsIgnoreCase(u.getCode()))
                .findFirst()
                .orElseThrow();
        UnitOfMeasurement lseUom = uomRepository.findAll().stream()
                .filter(u -> "LSE".equalsIgnoreCase(u.getCode()))
                .findFirst()
                .orElseThrow();

        discreteProduct = productService.createProduct(
                new CreateProductRequest(
                        "STK-PKT-" + suffix,
                        "Spark Plug Pack " + suffix,
                        "Discrete packet product",
                        pktUom.getId(),
                        supplier.id(),
                        new BigDecimal("2"),
                        new BigDecimal("50"),
                        new BigDecimal("1800.00"),
                        true
                ),
                adminDetails,
                null
        );

        fractionalProduct = productService.createProduct(
                new CreateProductRequest(
                        "STK-LSE-" + suffix,
                        "Engine Oil Loose " + suffix,
                        "Fractional loose product",
                        lseUom.getId(),
                        supplier.id(),
                        new BigDecimal("5.00"),
                        new BigDecimal("100.00"),
                        new BigDecimal("950.00"),
                        true
                ),
                adminDetails,
                null
        );
    }

    @Test
    @DisplayName("Admin confirms GRN atomically with free-qty effective unit cost, receipt movement, and availability")
    @WithUserDetails(value = "stock-admin@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldConfirmGrnAtomicallyWithEffectiveUnitCost() throws Exception {
        GrnDto draft = createDraftInBranch(branchA, LocalDate.of(2026, 11, 10), List.of(
                new CreateGrnItemRequest(
                        discreteProduct.id(),
                        new BigDecimal("10"),
                        new BigDecimal("2"),
                        new BigDecimal("400.00"),
                        new BigDecimal("600.00")
                ),
                new CreateGrnItemRequest(
                        fractionalProduct.id(),
                        new BigDecimal("2.50"),
                        new BigDecimal("0.50"),
                        BigDecimal.ZERO,
                        new BigDecimal("950.00")
                )
        ));

        // Draft creates zero batches and zero movements
        assertThat(stockBatchRepository.findByGrnIdWithDetails(draft.id())).isEmpty();
        assertThat(stockMovementRepository.countByReferenceTypeAndReferenceIdAndMovementType(
                StockMovement.REF_GRN, draft.id(), StockMovement.TYPE_GRN_RECEIPT)).isZero();

        MockHttpSession session = branchSession(branchA);

        mockMvc.perform(patch("/api/v1/inventory/grns/" + draft.id() + "/confirm")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("confirmed"))
                .andExpect(jsonPath("$.data.postedByName").value("Stock Admin"))
                .andExpect(jsonPath("$.data.batches.length()").value(2))
                .andExpect(jsonPath("$.data.batches[0].receivedQuantity").value(12.00))
                .andExpect(jsonPath("$.data.batches[0].freeQuantity").value(2.00))
                .andExpect(jsonPath("$.data.batches[0].inventoryUnitCost").value(333.3333))
                .andExpect(jsonPath("$.data.batches[1].receivedQuantity").value(3.00))
                .andExpect(jsonPath("$.data.batches[1].inventoryUnitCost").value(0.0000));

        // Re-confirming must return 409 Conflict
        mockMvc.perform(patch("/api/v1/inventory/grns/" + draft.id() + "/confirm")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isConflict());

        // Confirmed GRN cannot be deleted
        mockMvc.perform(delete("/api/v1/inventory/grns/" + draft.id())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isConflict());

        // Read-only availability reflects exact branch stock
        mockMvc.perform(get("/api/v1/inventory/stock/availability")
                        .param("productId", String.valueOf(discreteProduct.id()))
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableQuantity").value(12.00))
                .andExpect(jsonPath("$.data.branchId").value(branchA.getId()));
    }

    @Test
    @DisplayName("Blocks anonymous, missing-CSRF, non-admin Staff, wrong-branch, missing, and empty GRN confirmations")
    void shouldEnforceSecurityAndValidationOnGrnConfirmation() throws Exception {
        GrnDto draft = createDraftInBranch(branchA, LocalDate.of(2026, 11, 10), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("5"), BigDecimal.ZERO, new BigDecimal("100.00"), null)
        ));

        // Anonymous -> 401
        mockMvc.perform(patch("/api/v1/inventory/grns/" + draft.id() + "/confirm").with(csrf()))
                .andExpect(status().isUnauthorized());

        // Missing CSRF -> 403
        mockMvc.perform(patch("/api/v1/inventory/grns/" + draft.id() + "/confirm"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Staff cannot confirm GRN and cannot view sensitive batch cost fields")
    @WithUserDetails(value = "stock-staff-a@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldRejectStaffConfirmationAndHideCostsInReadApis() throws Exception {
        GrnDto draft = createDraftInBranch(branchA, LocalDate.of(2026, 11, 10), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("4"), BigDecimal.ZERO, new BigDecimal("250.00"), null)
        ));
        grnConfirmationService.confirmGrn(draft.id(), new CustomUserDetails(adminUser), null);

        MockHttpSession session = branchSession(branchA);

        mockMvc.perform(patch("/api/v1/inventory/grns/" + draft.id() + "/confirm")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/inventory/stock/batches")
                        .param("productId", String.valueOf(discreteProduct.id()))
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].inventoryUnitCost").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].originalPurchaseUnitPrice").doesNotExist());
    }

    @Test
    @DisplayName("Rejects wrong-branch confirmation, missing GRN (404), and empty-line GRN (400)")
    @WithUserDetails(value = "stock-admin@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldRejectWrongBranchMissingAndEmptyGrnConfirmations() throws Exception {
        GrnDto draftA = createDraftInBranch(branchA, LocalDate.of(2026, 11, 10), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("2"), BigDecimal.ZERO, new BigDecimal("100.00"), null)
        ));

        MockHttpSession sessionB = branchSession(branchB);
        mockMvc.perform(patch("/api/v1/inventory/grns/" + draftA.id() + "/confirm")
                        .session(sessionB)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/inventory/grns/9999999/confirm")
                        .session(branchSession(branchA))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        // Empty-line GRN persisted directly
        GoodsReceivedNote emptyGrn = new GoodsReceivedNote();
        emptyGrn.setGrnNumber(grnNumberService.generateNextGrnNumber(LocalDate.of(2026, 11, 12)));
        emptyGrn.setBranch(branchA);
        Supplier supEntity = supplierRepository.findById(supplier.id()).orElseThrow();
        emptyGrn.setSupplier(supEntity);
        emptyGrn.setReceivedDate(LocalDate.of(2026, 11, 12));
        emptyGrn.setStatus(GoodsReceivedNote.STATUS_DRAFT);
        emptyGrn.setTotalAmount(BigDecimal.ZERO);
        emptyGrn.setCreatedBy(adminUser);
        GoodsReceivedNote savedEmpty = grnRepository.saveAndFlush(emptyGrn);

        mockMvc.perform(patch("/api/v1/inventory/grns/" + savedEmpty.getId() + "/confirm")
                        .session(branchSession(branchA))
                        .with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Two concurrent confirmations on the same GRN produce exactly one posting")
    void shouldPreventDuplicatePostingUnderConcurrentConfirmation() throws Exception {
        GrnDto draft = createDraftInBranch(branchA, LocalDate.of(2026, 11, 11), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("6"), BigDecimal.ZERO, new BigDecimal("500.00"), null)
        ));

        CustomUserDetails adminDetails = new CustomUserDetails(adminUser);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> task = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                grnConfirmationService.confirmGrn(draft.id(), adminDetails, null);
                return true;
            } catch (ApiException | ObjectOptimisticLockingFailureException ex) {
                return false;
            }
        };

        Future<Boolean> f1 = executor.submit(task);
        Future<Boolean> f2 = executor.submit(task);
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        boolean r1 = f1.get(10, TimeUnit.SECONDS);
        boolean r2 = f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(List.of(r1, r2)).containsExactlyInAnyOrder(true, false);
        assertThat(stockBatchRepository.findByGrnIdWithDetails(draft.id())).hasSize(1);
        assertThat(stockMovementRepository.countByReferenceTypeAndReferenceIdAndMovementType(
                StockMovement.REF_GRN, draft.id(), StockMovement.TYPE_GRN_RECEIPT)).isEqualTo(1);
    }

    @Test
    @DisplayName("FIFO consumes oldest batch first across multiple batches, enforces branch isolation, and reverses safely")
    void shouldIssueStockFifoAcrossBatchesIsolateBranchesAndReverseSafely() {
        CustomUserDetails adminDetails = new CustomUserDetails(adminUser);

        // Batch 1 in Branch A: 5 units at 100.00
        GrnDto grn1 = createDraftInBranch(branchA, LocalDate.of(2026, 11, 1), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("5"), BigDecimal.ZERO, new BigDecimal("100.00"), null)
        ));
        grnConfirmationService.confirmGrn(grn1.id(), adminDetails, null);

        // Batch 2 in Branch A: 8 units at 120.00
        GrnDto grn2 = createDraftInBranch(branchA, LocalDate.of(2026, 11, 5), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("8"), BigDecimal.ZERO, new BigDecimal("120.00"), null)
        ));
        grnConfirmationService.confirmGrn(grn2.id(), adminDetails, null);

        // Batch in Branch B: 20 units (must never be touched by Branch A!)
        GrnDto grnB = createDraftInBranch(branchB, LocalDate.of(2026, 11, 1), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("20"), BigDecimal.ZERO, new BigDecimal("90.00"), null)
        ));
        grnConfirmationService.confirmGrn(grnB.id(), adminDetails, null);

        // Requesting 15 from Branch A (available 13) must fail without touching Branch B
        assertThatThrownBy(() -> fifoStockService.issueStockFifo(
                discreteProduct.id(), branchA.getId(), new BigDecimal("15"),
                StockMovement.TYPE_JOB_ISSUE, StockMovement.REF_JOB_CARD, 1001L, adminUser))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Insufficient branch stock");

        // Issue 9 units from Branch A: 5*100 + 4*120 = 980.00
        FifoAllocationDto issued = fifoStockService.issueStockFifo(
                discreteProduct.id(), branchA.getId(), new BigDecimal("9"),
                StockMovement.TYPE_JOB_ISSUE, StockMovement.REF_JOB_CARD, 1001L, adminUser);

        assertThat(issued.totalQuantity()).isEqualByComparingTo("9.00");
        assertThat(issued.totalCost()).isEqualByComparingTo("980.00");
        assertThat(issued.batches()).hasSize(2);
        assertThat(issued.batches().get(0).quantity()).isEqualByComparingTo("5.00");
        assertThat(issued.batches().get(0).remainingInBatch()).isEqualByComparingTo("0.00");
        assertThat(issued.batches().get(1).quantity()).isEqualByComparingTo("4.00");
        assertThat(issued.batches().get(1).remainingInBatch()).isEqualByComparingTo("4.00");

        StockBatch batch1 = stockBatchRepository.findById(issued.batches().get(0).batchId()).orElseThrow();
        StockBatch batch2 = stockBatchRepository.findById(issued.batches().get(1).batchId()).orElseThrow();
        assertThat(batch1.getStatus()).isEqualTo(StockBatch.STATUS_EXHAUSTED);
        assertThat(batch2.getStatus()).isEqualTo(StockBatch.STATUS_ACTIVE);

        // Wrong-branch reversal must fail with 403
        List<FifoAllocationDto.ReversalItem> reverseAll = issued.batches().stream()
                .map(b -> new FifoAllocationDto.ReversalItem(b.issueMovementId(), b.quantity()))
                .toList();

        assertThatThrownBy(() -> fifoStockService.reverseStockFifo(
                reverseAll, branchB.getId(), StockMovement.REF_JOB_CARD, 1001L, adminUser, "Cross-branch test"))
                .isInstanceOf(ApiException.class);

        // Valid reversal restores both batches
        List<StockMovement> reversals = fifoStockService.reverseStockFifo(
                reverseAll, branchA.getId(), StockMovement.REF_JOB_CARD, 1001L, adminUser, "Job cancelled");
        assertThat(reversals).hasSize(2);
        assertThat(stockBatchRepository.findById(batch1.getId()).orElseThrow().getStatus()).isEqualTo(StockBatch.STATUS_ACTIVE);
        assertThat(stockBatchRepository.sumAvailableQuantityByBranchAndProduct(branchA.getId(), discreteProduct.id()))
                .isEqualByComparingTo("13.00");

        // Duplicate reversal must fail with 409 Conflict
        assertThatThrownBy(() -> fifoStockService.reverseStockFifo(
                reverseAll, branchA.getId(), StockMovement.REF_JOB_CARD, 1001L, adminUser, "Duplicate"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("exceeds eligible remaining issued quantity");
    }

    @Test
    @DisplayName("Concurrent FIFO stock issues cannot oversell or produce negative remaining quantities")
    void shouldPreventOversellingUnderConcurrentFifoIssues() throws Exception {
        CustomUserDetails adminDetails = new CustomUserDetails(adminUser);
        GrnDto grn = createDraftInBranch(branchA, LocalDate.of(2026, 11, 2), List.of(
                new CreateGrnItemRequest(discreteProduct.id(), new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("200.00"), null)
        ));
        grnConfirmationService.confirmGrn(grn.id(), adminDetails, null);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> issue7 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                fifoStockService.issueStockFifo(
                        discreteProduct.id(), branchA.getId(), new BigDecimal("7"),
                        StockMovement.TYPE_FIFO_SALE, StockMovement.REF_DIRECT_SALE, 501L, adminUser);
                return true;
            } catch (ApiException ex) {
                return false;
            }
        };

        Future<Boolean> f1 = executor.submit(issue7);
        Future<Boolean> f2 = executor.submit(issue7);
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        boolean r1 = f1.get(10, TimeUnit.SECONDS);
        boolean r2 = f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(List.of(r1, r2)).containsExactlyInAnyOrder(true, false);
        assertThat(stockBatchRepository.sumAvailableQuantityByBranchAndProduct(branchA.getId(), discreteProduct.id()))
                .isEqualByComparingTo("3.00");
    }

    private GrnDto createDraftInBranch(Branch branch, LocalDate date, List<CreateGrnItemRequest> items) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = branchSession(branch);
        req.setSession(session);
        return grnService.createDraftGrn(
                new CreateGrnRequest(supplier.id(), "INV-STK", date, "Integration test", items),
                new CustomUserDetails(adminUser),
                req
        );
    }

    private static MockHttpSession branchSession(Branch branch) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY, branch.getId());
        return session;
    }
}
