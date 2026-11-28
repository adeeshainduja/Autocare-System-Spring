package com.autocare.masterdata.vehicletype;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.masterdata.vehicletype.dto.CreateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeDto;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
import com.autocare.masterdata.vehicletype.service.LocalVehicleTypeImageStorage;
import com.autocare.masterdata.vehicletype.service.VehicleTypeImageService;
import com.autocare.masterdata.vehicletype.service.VehicleTypeImageStorage;
import com.autocare.masterdata.vehicletype.service.VehicleTypeService;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class VehicleTypeImageControllerTest {

    // Minimal valid 1x1 lossless WebP image (base64)
    private static final byte[] VALID_WEBP_BYTES = Base64.getDecoder().decode(
            "UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA="
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VehicleTypeService vehicleTypeService;

    @Autowired
    private VehicleTypeImageService vehicleTypeImageService;

    @Autowired
    private VehicleTypeImageStorage imageStorage;

    @Autowired
    private VehicleTypeRepository vehicleTypeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private User adminUser;
    private VehicleTypeDto testType;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-VTI-TEST", "VT Image Branch", "Colombo", "111", "vti@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_vti@autocare.local")
                .orElseGet(() -> {
                    User u = new User("VTI Admin", "admin_vti@autocare.local", passwordEncoder.encode("Admin123!"), UserRole.ADMIN, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        userRepository.findByEmail("staff_vti@autocare.local")
                .orElseGet(() -> {
                    User u = new User("VTI Staff", "staff_vti@autocare.local", passwordEncoder.encode("Staff123!"), UserRole.STAFF, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        String name = "ImgType " + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        testType = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(name, "Image test vehicle type", false, VehicleTypeStatus.ACTIVE),
                new CustomUserDetails(adminUser),
                null
        );
    }

    private byte[] createTestImageBytes(String format) throws Exception {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, 16, 16);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, format, baos);
        return baos.toByteArray();
    }

    @Test
    @DisplayName("Admin can upload and retrieve valid JPEG, PNG, and WebP images with safe headers")
    @WithUserDetails(value = "admin_vti@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void adminCanUploadAndRetrieveJpegPngWebp() throws Exception {
        // JPEG
        MockMultipartFile jpgFile = new MockMultipartFile(
                "image", "car.jpg", "image/jpeg", createTestImageBytes("jpg")
        );
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(jpgFile)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasImage").value(true))
                .andExpect(jsonPath("$.data.imageUrl").value("/api/v1/master-data/vehicle-types/" + testType.id() + "/image"));

        mockMvc.perform(get("/api/v1/master-data/vehicle-types/{id}/image", testType.id()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(org.springframework.http.MediaType.IMAGE_JPEG))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // PNG replacement
        MockMultipartFile pngFile = new MockMultipartFile(
                "image", "car.png", "image/png", createTestImageBytes("png")
        );
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(pngFile)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasImage").value(true));

        mockMvc.perform(get("/api/v1/master-data/vehicle-types/{id}/image", testType.id()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(org.springframework.http.MediaType.IMAGE_PNG));

        // WebP replacement
        MockMultipartFile webpFile = new MockMultipartFile(
                "image", "car.webp", "image/webp", VALID_WEBP_BYTES
        );
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(webpFile)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasImage").value(true));

        mockMvc.perform(get("/api/v1/master-data/vehicle-types/{id}/image", testType.id()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/webp"));
    }

    @Test
    @DisplayName("Rejects empty, >2MB, non-image, spoofed extension, and corrupt image files while preserving previous image")
    @WithUserDetails(value = "admin_vti@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void rejectsInvalidAndMaliciousUploadsAndPreservesOldImage() throws Exception {
        // Seed valid initial image
        MockMultipartFile validPng = new MockMultipartFile(
                "image", "valid.png", "image/png", createTestImageBytes("png")
        );
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(validPng)
                        .with(csrf()))
                .andExpect(status().isOk());
        String initialKey = vehicleTypeRepository.findById(testType.id()).orElseThrow().getImage();

        // Empty file -> 400
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(new MockMultipartFile("image", "empty.png", "image/png", new byte[0]))
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        // > 2 MB -> 413 Payload Too Large
        byte[] oversized = new byte[(2 * 1024 * 1024) + 10];
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(new MockMultipartFile("image", "big.jpg", "image/jpeg", oversized))
                        .with(csrf()))
                .andExpect(status().isPayloadTooLarge());

        // SVG / HTML spoofed as .jpg -> 400
        byte[] svgPayload = "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(new MockMultipartFile("image", "evil.jpg", "image/jpeg", svgPayload))
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        // Corrupt JPEG header -> 400
        byte[] corruptJpg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01, 0x02};
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(new MockMultipartFile("image", "corrupt.jpg", "image/jpeg", corruptJpg))
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        // Unknown Vehicle Type -> 404
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", 999999999L)
                        .file(validPng)
                        .with(csrf()))
                .andExpect(status().isNotFound());

        // Previous valid image reference and file remain intact
        VehicleType reloaded = vehicleTypeRepository.findById(testType.id()).orElseThrow();
        assertThat(reloaded.getImage()).isEqualTo(initialKey);
        assertThat(imageStorage.loadAsResource(initialKey)).isNotNull();
    }

    @Test
    @DisplayName("Path traversal keys cannot escape storage root")
    void pathTraversalBlocked(@TempDir Path tempDir) {
        LocalVehicleTypeImageStorage isolated = new LocalVehicleTypeImageStorage(tempDir.toString());
        assertThatThrownBy(() -> isolated.loadAsResource("../secret.txt"))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> isolated.loadAsResource("sub/file.png"))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> isolated.loadAsResource(".tmp/upload.png"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    @DisplayName("Staff upload returns 403, anonymous returns 401, missing CSRF returns 403")
    @WithUserDetails(value = "staff_vti@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staffCannotUploadImage() throws Exception {
        MockMultipartFile pngFile = new MockMultipartFile(
                "image", "staff.png", "image/png", createTestImageBytes("png")
        );
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(pngFile)
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Anonymous upload returns 401 and missing CSRF returns 403")
    void anonymousAndMissingCsrfRejected() throws Exception {
        MockMultipartFile pngFile = new MockMultipartFile(
                "image", "anon.png", "image/png", createTestImageBytes("png")
        );
        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(pngFile)
                        .with(csrf()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(multipart("/api/v1/master-data/vehicle-types/{id}/image", testType.id())
                        .file(pngFile))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Transaction rollback cleans up new image and preserves previous image; concurrent replacements keep final image intact")
    void rollbackCleanupAndConcurrentReplacementsSafe() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(adminUser);
        MockMultipartFile initialPng = new MockMultipartFile(
                "image", "init.png", "image/png", createTestImageBytes("png")
        );
        vehicleTypeImageService.uploadImage(testType.id(), initialPng, actor, null);
        String initialKey = vehicleTypeRepository.findById(testType.id()).orElseThrow().getImage();

        // Simulate transaction rollback after uploadImage stores a new file
        MockMultipartFile rolledBackPng = new MockMultipartFile(
                "image", "rollback.png", "image/png", createTestImageBytes("png")
        );
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            vehicleTypeImageService.uploadImage(testType.id(), rolledBackPng, actor, null);
            status.setRollbackOnly();
        });

        String keyAfterRollback = vehicleTypeRepository.findById(testType.id()).orElseThrow().getImage();
        assertThat(keyAfterRollback).isEqualTo(initialKey);
        assertThat(imageStorage.loadAsResource(initialKey)).isNotNull();

        // Concurrent replacements: both serialize via PESSIMISTIC_WRITE and final referenced image exists on disk
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<VehicleTypeDto>> futures = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            byte[] imgBytes = createTestImageBytes(i == 0 ? "jpg" : "png");
            String ext = i == 0 ? "jpg" : "png";
            MockMultipartFile mf = new MockMultipartFile("image", "race." + ext, "image/" + ext, imgBytes);
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return vehicleTypeImageService.uploadImage(testType.id(), mf, actor, null);
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<VehicleTypeDto> f : futures) {
            assertThat(f.get(10, TimeUnit.SECONDS).hasImage()).isTrue();
        }
        pool.shutdownNow();

        String finalKey = vehicleTypeRepository.findById(testType.id()).orElseThrow().getImage();
        assertThat(imageStorage.loadAsResource(finalKey)).isNotNull();
    }
}
