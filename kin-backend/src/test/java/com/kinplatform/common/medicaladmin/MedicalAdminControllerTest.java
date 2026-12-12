package com.kinplatform.common.medicaladmin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kinplatform.common.GlobalExceptionHandler;
import com.kinplatform.common.dto.PageResponse;
import com.kinplatform.common.user.AdminUserService;
import com.kinplatform.common.user.PendingPhysicianResponse;
import com.kinplatform.common.user.PhysicianVerificationStatus;
import com.kinplatform.test.MockMvcSupport;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(MockitoExtension.class)
class MedicalAdminControllerTest {

    @Mock
    private MedicalAdminService medicalAdminService;

    @Mock
    private AdminUserService adminUserService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcSupport.standalone(new MedicalAdminController(medicalAdminService, adminUserService))
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void summary_deberiaDevolverMetricas() throws Exception {
        when(medicalAdminService.summary()).thenReturn(new MedicalMetricsResponse(120, 15, 42, 3));

        mockMvc.perform(get("/medical-admin/metrics/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPatients").value(120))
                .andExpect(jsonPath("$.totalPhysicians").value(15))
                .andExpect(jsonPath("$.activeAppointments").value(42))
                .andExpect(jsonPath("$.pendingVerifications").value(3));
    }

    @Test
    void users_deberiaDevolverPaginaDeLaVerticalMedica() throws Exception {
        var id = UUID.randomUUID();
        var dto = new MedicalUserResponse(
                id, "medico@kin.local", "Dr. House", "PHYSICIAN", "CED-1", "Diagnóstico",
                "México", "APPROVED", true, true, true, true, OffsetDateTime.now());
        var page = PageResponse.<MedicalUserResponse>builder()
                .content(List.of(dto))
                .totalElements(1)
                .totalPages(1)
                .currentPage(0)
                .size(20)
                .build();
        when(medicalAdminService.users(any(), any(), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/medical-admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("medico@kin.local"))
                .andExpect(jsonPath("$.content[0].physicianCapability").value(true))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void pendingPhysicians_deberiaDevolverSolicitudes() throws Exception {
        var id = UUID.randomUUID();
        when(adminUserService.pendingPhysicians())
                .thenReturn(List.of(PendingPhysicianResponse.builder()
                        .id(id)
                        .email("medico@kin.local")
                        .fullName("Dr. House")
                        .role("PHYSICIAN")
                        .licenseNumber("CED-1")
                        .specialty("Diagnóstico")
                        .country("México")
                        .createdAt(OffsetDateTime.now())
                        .build()));

        mockMvc.perform(get("/medical-admin/physicians/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("medico@kin.local"));
    }

    @Test
    void approvePhysician_deberiaLlamarAlServicio() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(post("/medical-admin/physicians/{userId}/approve", id))
                .andExpect(status().isOk());

        verify(adminUserService).setVerificationStatus(id, PhysicianVerificationStatus.APPROVED);
    }

    @Test
    void rejectPhysician_conMotivo_deberiaLlamarAlServicio() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(post("/medical-admin/physicians/{userId}/reject", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cédula ilegible\"}"))
                .andExpect(status().isOk());

        verify(adminUserService)
                .setVerificationStatus(id, PhysicianVerificationStatus.REJECTED, "Cédula ilegible");
    }
}
