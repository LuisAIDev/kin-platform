package com.kinplatform.common.medicaladmin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import com.kinplatform.common.dto.PageResponse;
import com.kinplatform.common.user.PhysicianVerificationStatus;
import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.common.user.UserRole;
import com.kinplatform.kin.health.telemedicine.port.AppointmentRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class MedicalAdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    private MedicalAdminService service;

    @BeforeEach
    void setUp() {
        service = new MedicalAdminService(userRepository, appointmentRepository);
    }

    @Test
    void summary_deberiaAgregarMetricasDeLaVerticalMedica() {
        when(userRepository.countMedicalPatients(UserRole.PATIENT)).thenReturn(120L);
        when(userRepository.countMedicalPhysicians(
                        PhysicianVerificationStatus.APPROVED, UserRole.PHYSICIAN))
                .thenReturn(15L);
        when(appointmentRepository.countActive()).thenReturn(42L);
        when(userRepository.countByPhysicianVerificationStatus(PhysicianVerificationStatus.PENDING))
                .thenReturn(3L);

        MedicalMetricsResponse result = service.summary();

        assertEquals(120L, result.totalPatients());
        assertEquals(15L, result.totalPhysicians());
        assertEquals(42L, result.activeAppointments());
        assertEquals(3L, result.pendingVerifications());
    }

    @Test
    void users_deberiaPaginarYResolverCapacidades() {
        var user = User.builder()
                .id(UUID.randomUUID())
                .email("medico@kin.local")
                .fullName("Dr. House")
                .role(UserRole.FREE)
                .healthDataConsent(true)
                .physicianVerificationStatus(PhysicianVerificationStatus.APPROVED)
                .build();
        var pageRequest = PageRequest.of(0, 20);
        when(userRepository.searchMedicalUsers(
                        eq(UserRole.PATIENT),
                        eq(UserRole.PHYSICIAN),
                        eq(PhysicianVerificationStatus.APPROVED),
                        eq(UserRole.FREE),
                        eq(PhysicianVerificationStatus.APPROVED),
                        eq("PHYSICIAN"),
                        eq("%house%"),
                        any()))
                .thenReturn(new PageImpl<>(List.of(user), pageRequest, 1));

        PageResponse<MedicalUserResponse> result =
                service.users(UserRole.FREE, PhysicianVerificationStatus.APPROVED, "physician", " House ", pageRequest);

        assertEquals(1, result.getContent().size());
        var dto = result.getContent().get(0);
        assertEquals("medico@kin.local", dto.email());
        assertTrue(dto.patientCapability());
        assertTrue(dto.physicianCapability());
    }

    @Test
    void users_sinFiltros_deberiaPasarNulosYQueryNormalizada() {
        when(userRepository.searchMedicalUsers(
                        eq(UserRole.PATIENT),
                        eq(UserRole.PHYSICIAN),
                        eq(PhysicianVerificationStatus.APPROVED),
                        isNull(),
                        isNull(),
                        isNull(),
                        isNull(),
                        any()))
                .thenReturn(new PageImpl<>(List.of()));
        var pageRequest = PageRequest.of(0, 20);

        PageResponse<MedicalUserResponse> result = service.users(null, null, null, "   ", pageRequest);

        assertTrue(result.getContent().isEmpty());
        assertFalse(result.getContent().stream().findAny().isPresent());
    }

    @Test
    void users_capacidadInvalida_deberiaFallar() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.users(null, null, "ADMIN", null, PageRequest.of(0, 20)));
    }
}
