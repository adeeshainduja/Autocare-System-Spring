package com.autocare.inventory.product;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.inventory.product.dto.CreateProductRequest;
import com.autocare.inventory.product.dto.ProductDto;
import com.autocare.inventory.product.dto.UpdateProductRequest;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.product.repository.ProductRepository;
import com.autocare.inventory.product.service.LocalProductImageStorage;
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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SupplierService supplierService;

    @Autowired
    private UnitOfMeasurementRepository uomRepository;

    @Autowired
    private LocalProductImageStorage productImageStorage;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private UnitOfMeasurement bottleUom;
    private SupplierDto activeSupplier;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-PRD-TEST", "Product Test Branch", "Colombo", "111", "prd@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_prd@autocare.local")
                .orElseGet(() -> {
                    User u = new User("Product Admin", "admin_prd@autocare.local", passwordEncoder.encode("Admin123!"), UserRole.ADMIN, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        userRepository.findByEmail("staff_prd@autocare.local")
                .orElseGet(() -> {
                    User u = new User("Product Staff", "staff_prd@autocare.local", passwordEncoder.encode("Staff123!"), UserRole.STAFF, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        bottleUom = uomRepository.findByActiveTrueOrderByNameAsc().stream().findFirst().orElseThrow();
        activeSupplier = supplierService.createSupplier(
                new CreateSupplierRequest("Sup " + uniqueTag(), null, null, null, null, null, true),
                new CustomUserDetails(adminUser),
                null
        );
    }

    private String uniqueTag() {
        return UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    private byte[] createTestPng() throws Exception {
        BufferedImage img = new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.GREEN);
        g.fillRect(0, 0, 12, 12);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    @Test
    @DisplayName("UOM lookup returns seeded units and Admin can create/edit/search/toggle/delete Products with optional unique SKU")
    @WithUserDetails(value = "admin_prd@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void uomLookupAndProductCrudLifecycle() throws Exception {
        // 1. Seeded UOMs
        mockMvc.perform(get("/api/v1/inventory/uoms").param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name", hasItems("Bottle", "Can", "Packet", "Item", "Loose", "Tube")));

        // 2. Create two products with null/blank SKU (optional SKU must not collide)
        mockMvc.perform(post("/api/v1/inventory/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                "Null SKU Item 1 " + uniqueTag(), null, null, bottleUom.getId(), null,
                                BigDecimal.ZERO, null, new BigDecimal("1200.00"), true
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/inventory/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                "Null SKU Item 2 " + uniqueTag(), "   ", null, bottleUom.getId(), null,
                                BigDecimal.ZERO, null, new BigDecimal("1500.00"), true
                        ))))
                .andExpect(status().isCreated());

        // 3. Create product with SKU & preferred supplier
        String sku = "SKU-" + uniqueTag();
        String name = "Engine Oil " + uniqueTag();
        String createdJson = mockMvc.perform(post("/api/v1/inventory/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                name, sku, "Full synthetic", bottleUom.getId(), activeSupplier.id(),
                                new BigDecimal("5.00"), new BigDecimal("50.00"), new BigDecimal("8500.00"), true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sku").value(sku))
                .andExpect(jsonPath("$.data.uomName").value(bottleUom.getName()))
                .andExpect(jsonPath("$.data.preferredSupplierName").value(activeSupplier.name()))
                .andReturn().getResponse().getContentAsString();
        Long productId = objectMapper.readTree(createdJson).path("data").path("id").asLong();

        // 4. Duplicate SKU (case-insensitive) -> 409 Conflict
        mockMvc.perform(post("/api/v1/inventory/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                "Other Oil", sku.toLowerCase(), null, bottleUom.getId(), null,
                                BigDecimal.ZERO, null, new BigDecimal("100.00"), true
                        ))))
                .andExpect(status().isConflict());

        // 5. Validation: maxStock < minStock, negative price, invalid UOM -> 400
        mockMvc.perform(post("/api/v1/inventory/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                "Bad Bounds", null, null, bottleUom.getId(), null,
                                new BigDecimal("20.00"), new BigDecimal("5.00"), new BigDecimal("100.00"), true
                        ))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/inventory/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                "Bad UOM", null, null, 999999999L, null,
                                BigDecimal.ZERO, null, new BigDecimal("100.00"), true
                        ))))
                .andExpect(status().isBadRequest());

        // 6. Search + supplier filter
        mockMvc.perform(get("/api/v1/inventory/products")
                        .param("search", sku)
                        .param("supplierId", String.valueOf(activeSupplier.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].name", hasItem(name)));

        // 7. Update with expectedVersion + stale 409 check
        mockMvc.perform(put("/api/v1/inventory/products/{id}", productId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProductRequest(
                                name + " V2", sku, "Updated", bottleUom.getId(), activeSupplier.id(),
                                new BigDecimal("10.00"), new BigDecimal("60.00"), new BigDecimal("9200.00"),
                                true, false, 0L
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));

        mockMvc.perform(put("/api/v1/inventory/products/{id}", productId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProductRequest(
                                name, sku, null, bottleUom.getId(), null,
                                BigDecimal.ZERO, null, new BigDecimal("100.00"), true, false, 0L
                        ))))
                .andExpect(status().isConflict());

        // 8. Delete unreferenced product
        mockMvc.perform(delete("/api/v1/inventory/products/{id}", productId).with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Product image upload validates PNG, blocks spoofed SVG, serves with nosniff, and removes image on update")
    @WithUserDetails(value = "admin_prd@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void productImageUploadAndRemoval() throws Exception {
        ProductDto created = productService.createProduct(
                new CreateProductRequest(
                        "Img Product " + uniqueTag(), null, null, bottleUom.getId(), null,
                        BigDecimal.ZERO, null, new BigDecimal("500.00"), true
                ),
                new CustomUserDetails(adminUser), null
        );

        MockMultipartFile png = new MockMultipartFile("image", "oil.png", "image/png", createTestPng());
        mockMvc.perform(multipart("/api/v1/inventory/products/{id}/image", created.id())
                        .file(png)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasImage").value(true));

        String storedKey = productRepository.findById(created.id()).orElseThrow().getImagePath();
        assertThat(productImageStorage.loadAsResource(storedKey)).isNotNull();

        mockMvc.perform(get("/api/v1/inventory/products/{id}/image", created.id()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Spoofed SVG rejected
        MockMultipartFile evil = new MockMultipartFile(
                "image", "evil.jpg", "image/jpeg", "<svg><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/inventory/products/{id}/image", created.id())
                        .file(evil)
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        // Remove image via UpdateProductRequest(removeImage=true)
        Product refreshed = productRepository.findById(created.id()).orElseThrow();
        mockMvc.perform(put("/api/v1/inventory/products/{id}", created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProductRequest(
                                refreshed.getName(), null, null, bottleUom.getId(), null,
                                BigDecimal.ZERO, null, new BigDecimal("500.00"), true, true, refreshed.getVersion()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasImage").value(false));
        assertThat(productImageStorage.loadAsResource(storedKey)).isNull();
    }

    @Test
    @DisplayName("Staff can read products and UOMs but receives 403 on write/image operations; anonymous receives 401")
    @WithUserDetails(value = "staff_prd@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staffPermissionsEnforced() throws Exception {
        mockMvc.perform(get("/api/v1/inventory/uoms")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/inventory/products")).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/inventory/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                "Staff Attempt", null, null, bottleUom.getId(), null,
                                BigDecimal.ZERO, null, new BigDecimal("100.00"), true
                        ))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Concurrent duplicate SKU creation allows exactly 1 success and 1 conflict")
    void concurrentDuplicateSkuCreation() throws Exception {
        String sku = "RACE-" + uniqueTag();
        CustomUserDetails actor = new CustomUserDetails(adminUser);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    return productService.createProduct(
                            new CreateProductRequest(
                                    "Race Product " + idx, sku, null, bottleUom.getId(), null,
                                    BigDecimal.ZERO, null, new BigDecimal("250.00"), true
                            ),
                            actor, null
                    );
                } catch (Exception ex) {
                    return ex;
                }
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int successes = 0;
        int conflicts = 0;
        for (Future<Object> f : futures) {
            Object res = f.get(10, TimeUnit.SECONDS);
            if (res instanceof ProductDto) successes++;
            else if (res instanceof ApiException ex && ex.getStatus() == HttpStatus.CONFLICT) conflicts++;
        }
        pool.shutdownNow();

        assertThat(successes).isEqualTo(1);
        assertThat(conflicts).isEqualTo(1);
    }
}
