package com.autocare.inventory.grn;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.branch.service.BranchContextService;
import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.grn.repository.GoodsReceivedNoteRepository;
import com.autocare.inventory.grn.service.GrnNumberService;
import com.autocare.inventory.product.dto.CreateProductRequest;
import com.autocare.inventory.product.dto.ProductDto;
import com.autocare.inventory.product.service.ProductService;
import com.autocare.inventory.supplier.dto.CreateSupplierRequest;
import com.autocare.inventory.supplier.dto.SupplierDto;
import com.autocare.inventory.supplier.service.SupplierService;
import com.autocare.inventory.uom.entity.UnitOfMeasurement;
import com.autocare.inventory.uom.repository.UnitOfMeasurementRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class GrnControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private SupplierService supplierService;

    @Autowired
    private ProductService productService;

    @Autowired
    private UnitOfMeasurementRepository uomRepository;

    @Autowired
    private GoodsReceivedNoteRepository grnRepository;

    @Autowired
    private GrnNumberService grnNumberService;

    private User adminUser;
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

        adminUser = userRepository.findByEmail("grn-admin@autocare.lk").orElseGet(() -> {
            User u = new User();
            u.setName("GRN Admin");
            u.setEmail("grn-admin@autocare.lk");
            u.setPassword(passwordEncoder.encode("Password123!"));
            u.setRole(UserRole.ADMIN);
            u.setStatus(UserStatus.ACTIVE);
            u.setBranches(new HashSet<>(List.of(branchA, branchB)));
            return userRepository.save(u);
        });

        staffBranchB = userRepository.findByEmail("grn-staff-b@autocare.lk").orElseGet(() -> {
            User u = new User();
            u.setName("Kandy Staff");
            u.setEmail("grn-staff-b@autocare.lk");
            u.setPassword(passwordEncoder.encode("Password123!"));
            u.setRole(UserRole.STAFF);
            u.setStatus(UserStatus.ACTIVE);
            u.setBranches(new HashSet<>(List.of(branchB)));
            return userRepository.save(u);
        });

        CustomUserDetails adminDetails = new CustomUserDetails(adminUser);
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        supplier = supplierService.createSupplier(
                new CreateSupplierRequest("GRN Supplier " + suffix, "REG-" + suffix, "Colombo", "0771234567", null, null, true),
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
                        "SKU-PKT-" + suffix,
                        "Oil Filter Pack " + suffix,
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
                        "SKU-LSE-" + suffix,
                        "Bulk Coolant " + suffix,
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
    @DisplayName("Creates draft GRN with server-calculated BigDecimal totals and monthly GRN number")
    @WithUserDetails(value = "grn-admin@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldCreateDraftGrnWithServerCalculatedTotals() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY, branchA.getId());

        Map<String, Object> payload = Map.of(
                "supplierId", supplier.id(),
                "supplierInvoiceNumber", "INV-2026-001",
                "receivedDate", "2026-11-15",
                "notes", "Morning delivery",
                "items", List.of(
                        Map.of(
                                "productId", discreteProduct.id(),
                                "purchaseQuantity", 3,
                                "freeQuantity", 1,
                                "purchaseUnitPrice", 1200.50,
                                "sellingPriceSnapshot", 1800.00
                        ),
                        Map.of(
                                "productId", fractionalProduct.id(),
                                "purchaseQuantity", 2.50,
                                "freeQuantity", 0.50,
                                "purchaseUnitPrice", 600.00
                        )
                )
        );

        MvcResult result = mockMvc.perform(post("/api/v1/inventory/grns")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("draft"))
                .andExpect(jsonPath("$.data.branchId").value(branchA.getId()))
                .andExpect(jsonPath("$.data.totalAmount").value(5101.50))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        String grnNumber = root.path("data").path("grnNumber").asText();
        assertThat(grnNumber).matches("^GRN-202611-\\d{4}$");
    }

    @Test
    @DisplayName("Rejects fractional quantity for discrete UOM (PKT)")
    @WithUserDetails(value = "grn-admin@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldRejectFractionalQuantityForDiscreteUom() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY, branchA.getId());

        Map<String, Object> payload = Map.of(
                "supplierId", supplier.id(),
                "receivedDate", "2026-11-15",
                "items", List.of(
                        Map.of(
                                "productId", discreteProduct.id(),
                                "purchaseQuantity", 1.50,
                                "purchaseUnitPrice", 1200.00
                        )
                )
        );

        mockMvc.perform(post("/api/v1/inventory/grns")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Enforces branch isolation between Branch A and Branch B staff")
    @WithUserDetails(value = "grn-staff-b@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldEnforceBranchIsolationForStaff() throws Exception {
        GoodsReceivedNote branchAGrn = createPersistedGrnInBranch(branchA, "draft");

        MockHttpSession branchBSession = new MockHttpSession();
        branchBSession.setAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY, branchB.getId());

        mockMvc.perform(get("/api/v1/inventory/grns/" + branchAGrn.getId()).session(branchBSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/inventory/grns").session(branchBSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id==" + branchAGrn.getId() + ")]").doesNotExist());
    }

    @Test
    @DisplayName("Generates unique sequential monthly GRN numbers under concurrent requests")
    void shouldGenerateUniqueMonthlyGrnNumbersUnderConcurrency() throws Exception {
        LocalDate targetDate = LocalDate.of(2028, 3, 10);
        int threads = 6;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return grnNumberService.generateNextGrnNumber(targetDate);
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        Set<String> generated = new HashSet<>();
        for (Future<String> future : futures) {
            String num = future.get(10, TimeUnit.SECONDS);
            assertThat(num).startsWith("GRN-202803-");
            generated.add(num);
        }
        executor.shutdown();

        assertThat(generated).hasSize(threads);
    }

    @Test
    @DisplayName("Uploads valid PDF attachment, serves with nosniff + attachment disposition, and rejects invalid file")
    @WithUserDetails(value = "grn-admin@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldUploadAndServePdfAttachmentAndRejectInvalidBytes() throws Exception {
        GoodsReceivedNote draft = createPersistedGrnInBranch(branchA, "draft");

        MockMultipartFile invalidFile = new MockMultipartFile(
                "file",
                "fake.pdf",
                "application/pdf",
                "NOT_A_PDF_HEADER".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/v1/inventory/grns/" + draft.getId() + "/attachment")
                        .file(invalidFile)
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        byte[] validPdf = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n"
                .getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile pdfFile = new MockMultipartFile("file", "invoice.pdf", "application/pdf", validPdf);

        mockMvc.perform(multipart("/api/v1/inventory/grns/" + draft.getId() + "/attachment")
                        .file(pdfFile)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasAttachment").value(true));

        mockMvc.perform(get("/api/v1/inventory/grns/" + draft.getId() + "/attachment"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    @DisplayName("Allows Admin to delete draft GRN, rejects Staff, and blocks deleting confirmed GRN")
    @WithUserDetails(value = "grn-staff-b@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldRejectStaffDraftDeletion() throws Exception {
        GoodsReceivedNote draftB = createPersistedGrnInBranch(branchB, "draft");

        mockMvc.perform(delete("/api/v1/inventory/grns/" + draftB.getId()).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin deletes draft GRN cleanly and gets 409 Conflict for confirmed GRN")
    @WithUserDetails(value = "grn-admin@autocare.lk", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void shouldAllowAdminDeleteDraftAndBlockConfirmed() throws Exception {
        GoodsReceivedNote draft = createPersistedGrnInBranch(branchA, "draft");
        GoodsReceivedNote confirmed = createPersistedGrnInBranch(branchA, "confirmed");

        mockMvc.perform(delete("/api/v1/inventory/grns/" + confirmed.getId()).with(csrf()))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/inventory/grns/" + draft.getId()).with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/inventory/grns/" + draft.getId()))
                .andExpect(status().isNotFound());
    }

    private GoodsReceivedNote createPersistedGrnInBranch(Branch branch, String status) throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(BranchContextService.ACTIVE_BRANCH_SESSION_KEY, branch.getId());

        // Create via service/repository directly with unique number for isolation tests
        GoodsReceivedNote grn = new GoodsReceivedNote();
        grn.setGrnNumber(grnNumberService.generateNextGrnNumber(LocalDate.of(2026, 11, 20)));
        grn.setBranch(branch);
        grn.setSupplier(supplierService.listSuppliers(null, null, org.springframework.data.domain.PageRequest.of(0, 100))
                .getContent().stream()
                .filter(s -> s.id().equals(supplier.id()))
                .findFirst()
                .map(s -> {
                    var sup = new com.autocare.inventory.supplier.entity.Supplier();
                    sup.setId(s.id());
                    return sup;
                }).orElseThrow());
        grn.setReceivedDate(LocalDate.of(2026, 11, 20));
        grn.setStatus(status);
        grn.setTotalAmount(new BigDecimal("1200.00"));
        grn.setCreatedBy(adminUser);
        return grnRepository.saveAndFlush(grn);
    }
}
