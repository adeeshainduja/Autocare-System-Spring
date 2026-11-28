package com.autocare.masterdata.carpetcategory;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.masterdata.carpetcategory.dto.CarpetCategoryDto;
import com.autocare.masterdata.carpetcategory.dto.CreateCarpetCategoryRequest;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;
import com.autocare.masterdata.carpetcategory.repository.CarpetCategoryRepository;
import com.autocare.masterdata.carpetcategory.service.CarpetCategoryService;
import com.autocare.masterdata.vehicletype.dto.CreateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.UpdateVehicleTypeCarpetSettingsRequest;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeCarpetSettingsDto;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeDto;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.service.VehicleTypeService;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CarpetCategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CarpetCategoryService carpetCategoryService;

    @Autowired
    private CarpetCategoryRepository carpetCategoryRepository;

    @Autowired
    private VehicleTypeService vehicleTypeService;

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
                        new Branch("BR-CC-TEST", "Carpet Test Branch", "Colombo", "111", "cc@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_cc@autocare.local")
                .orElseGet(() -> {
                    User u = new User("CC Admin", "admin_cc@autocare.local", passwordEncoder.encode("Admin123!"), UserRole.ADMIN, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        userRepository.findByEmail("staff_cc@autocare.local")
                .orElseGet(() -> {
                    User u = new User("CC Staff", "staff_cc@autocare.local", passwordEncoder.encode("Staff123!"), UserRole.STAFF, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });
    }

    private String uniqueName(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Test
    @DisplayName("Default carpet categories are seeded by V8 and admin CRUD + validation + status toggle work")
    @WithUserDetails(value = "admin_cc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void defaultSeedAndAdminCrud() throws Exception {
        // Default categories seeded
        mockMvc.perform(get("/api/v1/master-data/carpet-categories").param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name", hasItems("Front Carpet", "Rear Carpet", "Boot Carpet")));

        // Admin creates category
        String name = uniqueName("ThirdRow");
        String createdJson = mockMvc.perform(post("/api/v1/master-data/carpet-categories")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCarpetCategoryRequest(name, CarpetCategoryStatus.ACTIVE))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value(name))
                .andReturn().getResponse().getContentAsString();
        Long catId = objectMapper.readTree(createdJson).path("data").path("id").asLong();

        // Duplicate (case-insensitive) -> 409 Conflict
        mockMvc.perform(post("/api/v1/master-data/carpet-categories")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCarpetCategoryRequest(name.toLowerCase(), CarpetCategoryStatus.ACTIVE))))
                .andExpect(status().isConflict());

        // Blank & oversized -> 400
        mockMvc.perform(post("/api/v1/master-data/carpet-categories")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "   "))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/master-data/carpet-categories")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "C".repeat(101)))))
                .andExpect(status().isBadRequest());

        // Deactivate -> excluded from activeOnly=true
        mockMvc.perform(patch("/api/v1/master-data/carpet-categories/{id}/status", catId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "inactive"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("inactive"));

        mockMvc.perform(get("/api/v1/master-data/carpet-categories").param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name", not(hasItems(name))));

        // Hard delete blocked -> 409
        mockMvc.perform(delete("/api/v1/master-data/carpet-categories/{id}", catId).with(csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Staff gets 403 on category/settings writes; anonymous gets 401; missing CSRF gets 403")
    @WithUserDetails(value = "staff_cc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staffCannotModifyCategoriesOrSettings() throws Exception {
        mockMvc.perform(get("/api/v1/master-data/carpet-categories")).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/master-data/carpet-categories")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", uniqueName("StaffCat")))))
                .andExpect(status().isForbidden());

        VehicleTypeDto vt = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(uniqueName("VTStaff"), null, false, VehicleTypeStatus.ACTIVE),
                new CustomUserDetails(adminUser), null
        );
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}/carpet-settings", vt.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enableCarpets", true, "carpetCategoryIds", List.of()))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Anonymous and missing CSRF requests are rejected")
    void anonymousAndCsrfRejected() throws Exception {
        mockMvc.perform(post("/api/v1/master-data/carpet-categories")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", uniqueName("AnonCat")))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/master-data/carpet-categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", uniqueName("NoCsrf")))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Concurrent duplicate category creation allows exactly 1 success and 1 conflict")
    void concurrentDuplicateCategoryCreation() throws Exception {
        String sharedName = uniqueName("RaceCat");
        CustomUserDetails actor = new CustomUserDetails(adminUser);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    return carpetCategoryService.createCarpetCategory(
                            new CreateCarpetCategoryRequest(sharedName, CarpetCategoryStatus.ACTIVE),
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
            if (res instanceof CarpetCategoryDto) successes++;
            else if (res instanceof ApiException ex && ex.getStatus() == HttpStatus.CONFLICT) conflicts++;
        }
        pool.shutdownNow();

        assertThat(successes).isEqualTo(1);
        assertThat(conflicts).isEqualTo(1);
    }

    @Test
    @DisplayName("Vehicle Type carpet configuration syncs atomically, rolls back on invalid ID, isolates disabling, and powers Job Card lookup")
    @WithUserDetails(value = "admin_cc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void vehicleTypeCarpetAssociationAndRollback() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(adminUser);
        CarpetCategoryDto cat1 = carpetCategoryService.createCarpetCategory(
                new CreateCarpetCategoryRequest(uniqueName("CatOne"), CarpetCategoryStatus.ACTIVE), actor, null
        );
        CarpetCategoryDto cat2 = carpetCategoryService.createCarpetCategory(
                new CreateCarpetCategoryRequest(uniqueName("CatTwo"), CarpetCategoryStatus.ACTIVE), actor, null
        );

        String vt1Name = uniqueName("VT1");
        VehicleTypeDto vt1 = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(vt1Name, null, false, VehicleTypeStatus.ACTIVE), actor, null
        );
        VehicleTypeDto vt2 = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(uniqueName("VT2"), null, false, VehicleTypeStatus.ACTIVE), actor, null
        );

        // Assign duplicate IDs [cat1, cat2, cat1] -> deduplicated cleanly to 2
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}/carpet-settings", vt1.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateVehicleTypeCarpetSettingsRequest(
                                true, List.of(cat1.id(), cat2.id(), cat1.id())
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enableCarpets").value(true))
                .andExpect(jsonPath("$.data.categories.length()").value(2));

        // Also assign cat1 to vt2
        vehicleTypeService.updateCarpetSettings(
                vt2.id(), new UpdateVehicleTypeCarpetSettingsRequest(true, List.of(cat1.id())), actor, null
        );

        // Verify batch carpetCategoryCount in /manage
        mockMvc.perform(get("/api/v1/master-data/vehicle-types/manage").param("search", vt1Name))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].carpetCategoryCount").value(2));

        // Invalid category ID -> 400 & full rollback (vt1 still has 2 categories)
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}/carpet-settings", vt1.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateVehicleTypeCarpetSettingsRequest(
                                true, List.of(cat1.id(), 999999999L)
                        ))))
                .andExpect(status().isBadRequest());
        assertThat(vehicleTypeService.getCarpetSettings(vt1.id()).categories()).hasSize(2);

        // Future Job Card lookup returns 2 active categories for vt1
        mockMvc.perform(get("/api/v1/master-data/vehicle-types/{id}/carpet-categories", vt1.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enableCarpets").value(true))
                .andExpect(jsonPath("$.data.categories.length()").value(2));

        // Disabling carpets on vt1 clears vt1 only, preserves shared categories & vt2
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}/carpet-settings", vt1.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateVehicleTypeCarpetSettingsRequest(
                                false, List.of()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enableCarpets").value(false))
                .andExpect(jsonPath("$.data.categories.length()").value(0));

        assertThat(carpetCategoryRepository.findById(cat1.id())).isPresent();
        assertThat(vehicleTypeService.getCarpetCategoriesForJobCard(vt2.id()).categories()).hasSize(1);
        assertThat(vehicleTypeService.getCarpetCategoriesForJobCard(vt1.id()).categories()).isEmpty();
    }

    @Test
    @DisplayName("Concurrent Vehicle Type carpet settings updates serialize cleanly")
    void concurrentCarpetSettingsUpdates() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(adminUser);
        CarpetCategoryDto catA = carpetCategoryService.createCarpetCategory(
                new CreateCarpetCategoryRequest(uniqueName("RaceA"), CarpetCategoryStatus.ACTIVE), actor, null
        );
        CarpetCategoryDto catB = carpetCategoryService.createCarpetCategory(
                new CreateCarpetCategoryRequest(uniqueName("RaceB"), CarpetCategoryStatus.ACTIVE), actor, null
        );
        VehicleTypeDto vt = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(uniqueName("VTRace"), null, false, VehicleTypeStatus.ACTIVE), actor, null
        );

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<VehicleTypeCarpetSettingsDto>> futures = new ArrayList<>();

        for (Long catId : List.of(catA.id(), catB.id())) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return vehicleTypeService.updateCarpetSettings(
                        vt.id(), new UpdateVehicleTypeCarpetSettingsRequest(true, List.of(catId)), actor, null
                );
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<VehicleTypeCarpetSettingsDto> f : futures) {
            assertThat(f.get(10, TimeUnit.SECONDS).enableCarpets()).isTrue();
        }
        pool.shutdownNow();

        assertThat(vehicleTypeService.getCarpetSettings(vt.id()).categories()).hasSize(1);
    }

    @Test
    @DisplayName("Stale expectedVersion on carpet settings or vehicle type update returns 409 without overwriting")
    @WithUserDetails(value = "admin_cc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staleFormUpdateReturns409Conflict() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(adminUser);
        CarpetCategoryDto cat1 = carpetCategoryService.createCarpetCategory(
                new CreateCarpetCategoryRequest(uniqueName("StaleCat"), CarpetCategoryStatus.ACTIVE), actor, null
        );
        VehicleTypeDto vt = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(uniqueName("VTStale"), null, true, VehicleTypeStatus.ACTIVE), actor, null
        );

        Long initialVersion = vt.version();

        // Admin A saves first
        VehicleTypeCarpetSettingsDto afterA = vehicleTypeService.updateCarpetSettings(
                vt.id(),
                new UpdateVehicleTypeCarpetSettingsRequest(true, List.of(cat1.id()), initialVersion),
                actor,
                null
        );
        assertThat(afterA.version()).isGreaterThan(initialVersion);

        // Admin B submits stale expectedVersion = initialVersion -> 409 Conflict
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}/carpet-settings", vt.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateVehicleTypeCarpetSettingsRequest(
                                true, List.of(), initialVersion
                        ))))
                .andExpect(status().isConflict());

        // Admin B submits stale expectedVersion on general PUT -> 409 Conflict
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}", vt.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", vt.name(),
                                "enableCarpets", false,
                                "status", "active",
                                "expectedVersion", initialVersion
                        ))))
                .andExpect(status().isConflict());

        // Admin A's configuration remains intact
        assertThat(vehicleTypeService.getCarpetSettings(vt.id()).categories()).hasSize(1);
    }

    @Test
    @DisplayName("Retains already-assigned inactive category on edit while blocking new assignment and excluding from Job Card lookup")
    @WithUserDetails(value = "admin_cc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void inactiveCategoryLifecyclePolicy() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(adminUser);
        CarpetCategoryDto activeCat = carpetCategoryService.createCarpetCategory(
                new CreateCarpetCategoryRequest(uniqueName("KeepActive"), CarpetCategoryStatus.ACTIVE), actor, null
        );
        CarpetCategoryDto willDeactivate = carpetCategoryService.createCarpetCategory(
                new CreateCarpetCategoryRequest(uniqueName("WillDeact"), CarpetCategoryStatus.ACTIVE), actor, null
        );

        VehicleTypeDto vt1 = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(uniqueName("VTKeep"), null, true, VehicleTypeStatus.ACTIVE), actor, null
        );
        VehicleTypeDto vt2 = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(uniqueName("VTNew"), null, true, VehicleTypeStatus.ACTIVE), actor, null
        );

        vehicleTypeService.updateCarpetSettings(
                vt1.id(),
                new UpdateVehicleTypeCarpetSettingsRequest(true, List.of(activeCat.id(), willDeactivate.id())),
                actor, null
        );

        // Deactivate second category
        carpetCategoryService.updateCarpetCategoryStatus(willDeactivate.id(), CarpetCategoryStatus.INACTIVE, actor, null);

        // Re-saving vt1 retaining both succeeds (historical association preserved)
        VehicleTypeCarpetSettingsDto retained = vehicleTypeService.updateCarpetSettings(
                vt1.id(),
                new UpdateVehicleTypeCarpetSettingsRequest(true, List.of(activeCat.id(), willDeactivate.id())),
                actor, null
        );
        assertThat(retained.categories()).hasSize(2);

        // Future Job Card lookup returns ONLY active categories (1)
        assertThat(vehicleTypeService.getCarpetCategoriesForJobCard(vt1.id()).categories()).hasSize(1);

        // Newly assigning inactive category to vt2 fails with 400
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}/carpet-settings", vt2.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateVehicleTypeCarpetSettingsRequest(
                                true, List.of(willDeactivate.id())
                        ))))
                .andExpect(status().isBadRequest());
    }
}
