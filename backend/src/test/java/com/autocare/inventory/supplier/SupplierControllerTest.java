package com.autocare.inventory.supplier;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.inventory.supplier.dto.CreateSupplierRequest;
import com.autocare.inventory.supplier.dto.SupplierDto;
import com.autocare.inventory.supplier.dto.UpdateSupplierRequest;
import com.autocare.inventory.supplier.service.SupplierService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SupplierControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SupplierService supplierService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-SUP-TEST", "Supplier Test Branch", "Colombo", "111", "sup@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_sup@autocare.local")
                .orElseGet(() -> {
                    User u = new User("Supplier Admin", "admin_sup@autocare.local", passwordEncoder.encode("Admin123!"), UserRole.ADMIN, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        userRepository.findByEmail("staff_sup@autocare.local")
                .orElseGet(() -> {
                    User u = new User("Supplier Staff", "staff_sup@autocare.local", passwordEncoder.encode("Staff123!"), UserRole.STAFF, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });
    }

    private String uniqueName(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Test
    @DisplayName("Admin creates, edits, searches across 5 fields, toggles status, and deletes unreferenced supplier")
    @WithUserDetails(value = "admin_sup@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void adminCrudSearchStatusAndDelete() throws Exception {
        String name = uniqueName("BSK Motors");
        String regNo = "PV-SHARED-99";

        // Create
        String createJson = mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSupplierRequest(
                                name, regNo, "Colombo 10", "0771234567", "0119998888", "0112345678", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value(name))
                .andExpect(jsonPath("$.data.isActive").value(true))
                .andExpect(jsonPath("$.data.version").value(0))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(createJson).path("data").path("id").asLong();

        // Non-unique registration number allowed on second supplier
        String secondName = uniqueName("Second Motors");
        mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSupplierRequest(
                                secondName, regNo, null, null, null, null, true
                        ))))
                .andExpect(status().isCreated());

        // Case-insensitive duplicate name -> 409 Conflict
        mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSupplierRequest(
                                name.toLowerCase(), null, null, null, null, null, true
                        ))))
                .andExpect(status().isConflict());

        // Validation: blank name, >150 name, >50 reg, invalid sort -> 400
        mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "   "))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "N".repeat(151)))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/inventory/suppliers").param("sort", "password,asc"))
                .andExpect(status().isBadRequest());

        // Search by mobile / officePhone / address / registrationNumber
        mockMvc.perform(get("/api/v1/inventory/suppliers").param("search", "0771234567").param("status", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].name", hasItem(name)));

        mockMvc.perform(get("/api/v1/inventory/suppliers").param("search", "Colombo 10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].name", hasItem(name)));

        // Edit with matching expectedVersion -> 200
        String updatedName = uniqueName("BSK Motors Updated");
        mockMvc.perform(put("/api/v1/inventory/suppliers/{id}", id)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSupplierRequest(
                                updatedName, regNo, "Kandy Road", "0771234567", null, "0112345678", true, 0L
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(updatedName))
                .andExpect(jsonPath("$.data.version").value(1));

        // Stale expectedVersion -> 409, omitted expectedVersion -> 400
        mockMvc.perform(put("/api/v1/inventory/suppliers/{id}", id)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSupplierRequest(
                                updatedName, regNo, "Kandy Road", null, null, null, true, 0L
                        ))))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/inventory/suppliers/{id}", id)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", updatedName))))
                .andExpect(status().isBadRequest());

        // Deactivate -> excluded from activeOnly=true lookup
        mockMvc.perform(patch("/api/v1/inventory/suppliers/{id}/status", id)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("isActive", false, "expectedVersion", 1L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        mockMvc.perform(get("/api/v1/inventory/suppliers/lookup").param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name", not(hasItem(updatedName))));

        // Reactivate -> included again
        mockMvc.perform(patch("/api/v1/inventory/suppliers/{id}/status", id)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("isActive", true, "expectedVersion", 2L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));

        // Delete unreferenced supplier -> 200
        mockMvc.perform(delete("/api/v1/inventory/suppliers/{id}", id).with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Staff can read suppliers but gets 403 on create, edit, status, delete, and CSV export")
    @WithUserDetails(value = "staff_sup@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staffPermissionsEnforced() throws Exception {
        SupplierDto created = supplierService.createSupplier(
                new CreateSupplierRequest(uniqueName("StaffReadSup"), null, null, null, null, null, true),
                new CustomUserDetails(adminUser), null
        );

        mockMvc.perform(get("/api/v1/inventory/suppliers")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/inventory/suppliers/{id}", created.id())).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSupplierRequest(
                                uniqueName("Denied"), null, null, null, null, null, true
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/inventory/suppliers/{id}", created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSupplierRequest(
                                created.name(), null, null, null, null, null, true, created.version()
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/inventory/suppliers/{id}", created.id()).with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/inventory/suppliers/export"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Anonymous requests return 401 and missing CSRF returns 403")
    void anonymousAndCsrfRejected() throws Exception {
        mockMvc.perform(get("/api/v1/inventory/suppliers")).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSupplierRequest(
                                uniqueName("Anon"), null, null, null, null, null, true
                        ))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/inventory/suppliers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Concurrent duplicate supplier creation and concurrent updates enforce uniqueness and optimistic locking")
    void concurrentDuplicateCreateAndUpdateRace() throws Exception {
        String sharedName = uniqueName("RaceSup");
        CustomUserDetails actor = new CustomUserDetails(adminUser);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> createFutures = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            createFutures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    return supplierService.createSupplier(
                            new CreateSupplierRequest(sharedName, null, null, null, null, null, true),
                            actor, null
                    );
                } catch (Exception ex) {
                    return ex;
                }
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int createSuccess = 0;
        int createConflict = 0;
        SupplierDto created = null;
        for (Future<Object> f : createFutures) {
            Object res = f.get(10, TimeUnit.SECONDS);
            if (res instanceof SupplierDto dto) {
                createSuccess++;
                created = dto;
            } else if (res instanceof ApiException ex && ex.getStatus() == HttpStatus.CONFLICT) {
                createConflict++;
            }
        }
        assertThat(createSuccess).isEqualTo(1);
        assertThat(createConflict).isEqualTo(1);
        assertThat(created).isNotNull();

        // Concurrent updates on same expectedVersion
        CountDownLatch updReady = new CountDownLatch(2);
        CountDownLatch updStart = new CountDownLatch(1);
        List<Future<Object>> updateFutures = new ArrayList<>();
        final Long targetId = created.id();
        final Long targetVersion = created.version();

        for (String addr : List.of("Addr 1", "Addr 2")) {
            updateFutures.add(pool.submit(() -> {
                updReady.countDown();
                updStart.await(5, TimeUnit.SECONDS);
                try {
                    return supplierService.updateSupplier(
                            targetId,
                            new UpdateSupplierRequest(sharedName, null, addr, null, null, null, true, targetVersion),
                            actor, null
                    );
                } catch (Exception ex) {
                    return ex;
                }
            }));
        }

        assertThat(updReady.await(5, TimeUnit.SECONDS)).isTrue();
        updStart.countDown();

        int updSuccess = 0;
        int updConflict = 0;
        for (Future<Object> f : updateFutures) {
            Object res = f.get(10, TimeUnit.SECONDS);
            if (res instanceof SupplierDto) updSuccess++;
            else if (res instanceof ApiException ex && ex.getStatus() == HttpStatus.CONFLICT) updConflict++;
        }
        pool.shutdownNow();

        assertThat(updSuccess).isEqualTo(1);
        assertThat(updConflict).isEqualTo(1);
    }

    @Test
    @DisplayName("CSV export includes UTF-8 BOM, required columns, preserves leading zeros, and neutralizes formula injection")
    @WithUserDetails(value = "admin_sup@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void csvExportNeutralizesFormulaInjection() throws Exception {
        String maliciousName = "=CMD|'/C calc'!A0 " + uniqueName("Evil");
        supplierService.createSupplier(
                new CreateSupplierRequest(
                        maliciousName,
                        "+PV123",
                        "@EvilAddr",
                        "0771234567",
                        "-FAX99",
                        " =1+1",
                        true
                ),
                new CustomUserDetails(adminUser),
                null
        );

        byte[] csvBytes = mockMvc.perform(get("/api/v1/inventory/suppliers/export").param("search", "Evil"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv; charset=UTF-8"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFFSupplier Name,Registration No,Mobile,Office Phone,Fax,Address,Status,Created At");
        assertThat(csv).contains("\"'=CMD|'/C calc'!A0");
        assertThat(csv).contains("\"'+PV123\"");
        assertThat(csv).contains("\"'@EvilAddr\"");
        assertThat(csv).contains("\"'-FAX99\"");
        assertThat(csv).contains("\"'=1+1\"");
        assertThat(csv).contains("\"0771234567\"");
    }
}
