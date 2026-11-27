package com.autocare.masterdata.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.service.dto.CreateServiceRequest;
import com.autocare.masterdata.service.dto.ServiceDto;
import com.autocare.masterdata.service.dto.UpdateServiceRequest;
import com.autocare.masterdata.service.dto.UpdateServiceStatusRequest;
import com.autocare.masterdata.service.entity.ServiceStatus;
import com.autocare.masterdata.service.entity.WorkshopService;
import com.autocare.masterdata.service.mapper.ServiceMapper;
import com.autocare.masterdata.service.repository.ServiceRepository;
import com.autocare.masterdata.service.service.ServiceCatalogService;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceCatalogServiceTest {

    @Mock
    private ServiceRepository serviceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private HttpServletRequest httpRequest;

    private ServiceMapper serviceMapper;
    private ServiceCatalogService serviceCatalogService;
    private User adminUser;
    private CustomUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        serviceMapper = new ServiceMapper();
        serviceCatalogService = new ServiceCatalogService(
                serviceRepository,
                serviceMapper,
                userRepository,
                auditService
        );

        adminUser = new User("Admin", "admin@autocare.local", "encoded", UserRole.ADMIN, UserStatus.ACTIVE);
        adminUser.setId(1L);
        adminDetails = new CustomUserDetails(adminUser);
    }

    @Test
    @DisplayName("createService trims fields, saves entity, and writes audit log")
    void createService_shouldPersistAndAudit() {
        CreateServiceRequest request = new CreateServiceRequest(
                "  SRV-001  ",
                "  Full Synthetic Oil Change  ",
                "  Includes oil filter replacement  ",
                ServiceStatus.ACTIVE
        );

        when(serviceRepository.existsByCodeIgnoreCase("SRV-001")).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(adminUser));
        when(serviceRepository.save(any(WorkshopService.class))).thenAnswer(invocation -> {
            WorkshopService saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        ServiceDto result = serviceCatalogService.createService(request, adminDetails, httpRequest);

        assertThat(result.id()).isEqualTo(10L);
        assertThat(result.code()).isEqualTo("SRV-001");
        assertThat(result.name()).isEqualTo("Full Synthetic Oil Change");
        assertThat(result.description()).isEqualTo("Includes oil filter replacement");
        assertThat(result.status()).isEqualTo(ServiceStatus.ACTIVE);

        verify(auditService).log(
                eq(adminUser),
                eq("SERVICE_CREATED"),
                eq("Services"),
                contains("SRV-001"),
                eq(httpRequest)
        );
    }

    @Test
    @DisplayName("createService rejects duplicate service code with HTTP 409 Conflict")
    void createService_duplicateCode_shouldThrowConflict() {
        CreateServiceRequest request = new CreateServiceRequest("SRV-DUP", "Duplicate", null, ServiceStatus.ACTIVE);
        when(serviceRepository.existsByCodeIgnoreCase("SRV-DUP")).thenReturn(true);

        assertThatThrownBy(() -> serviceCatalogService.createService(request, adminDetails, httpRequest))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        verify(serviceRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    @DisplayName("updateService rejects code collision with a different service")
    void updateService_collidingCode_shouldThrowConflict() {
        WorkshopService existing = new WorkshopService("SRV-100", "Alignment", null, ServiceStatus.ACTIVE);
        existing.setId(5L);

        UpdateServiceRequest request = new UpdateServiceRequest("SRV-200", "Alignment", null, ServiceStatus.ACTIVE);

        when(serviceRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(serviceRepository.existsByCodeIgnoreCaseAndIdNot("SRV-200", 5L)).thenReturn(true);

        assertThatThrownBy(() -> serviceCatalogService.updateService(5L, request, adminDetails, httpRequest))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        verify(serviceRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateServiceStatus toggles status when no explicit body is given and records audit log")
    void updateServiceStatus_toggle_shouldSwitchAndAudit() {
        WorkshopService existing = new WorkshopService("SRV-050", "Wheel Balancing", null, ServiceStatus.ACTIVE);
        existing.setId(7L);

        when(serviceRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(userRepository.findById(1L)).thenReturn(Optional.of(adminUser));
        when(serviceRepository.save(any(WorkshopService.class))).thenAnswer(i -> i.getArgument(0));

        ServiceDto toggled = serviceCatalogService.updateServiceStatus(7L, null, adminDetails, httpRequest);
        assertThat(toggled.status()).isEqualTo(ServiceStatus.INACTIVE);

        ServiceDto explicit = serviceCatalogService.updateServiceStatus(
                7L,
                new UpdateServiceStatusRequest(ServiceStatus.ACTIVE),
                adminDetails,
                httpRequest
        );
        assertThat(explicit.status()).isEqualTo(ServiceStatus.ACTIVE);

        verify(auditService, times(2)).log(
                eq(adminUser),
                eq("SERVICE_STATUS_CHANGED"),
                eq("Services"),
                anyString(),
                eq(httpRequest)
        );
    }

    @Test
    @DisplayName("suggestNextCode skips already existing codes")
    void suggestNextCode_shouldSkipCollisions() {
        when(serviceRepository.count()).thenReturn(2L);
        when(serviceRepository.existsByCodeIgnoreCase("SRV-003")).thenReturn(true);
        when(serviceRepository.existsByCodeIgnoreCase("SRV-004")).thenReturn(false);

        String suggested = serviceCatalogService.suggestNextCode();
        assertThat(suggested).isEqualTo("SRV-004");
    }

    @Test
    @DisplayName("deleteService throws 404 when missing and 409 Conflict when present to preserve historical records")
    void deleteService_shouldPreserveIntegrity() {
        when(serviceRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> serviceCatalogService.deleteService(999L))
                .isInstanceOf(ResourceNotFoundException.class);

        WorkshopService existing = new WorkshopService("SRV-KEEP", "Protected Service", null, ServiceStatus.ACTIVE);
        existing.setId(12L);
        when(serviceRepository.findById(12L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> serviceCatalogService.deleteService(12L))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
