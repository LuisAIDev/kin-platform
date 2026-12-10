package com.kinplatform.common.legal;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kinplatform.common.security.JwtAuthenticationFilter;
import com.kinplatform.common.security.RateLimitingFilter;
import com.kinplatform.common.security.SubscriptionAccessFilter;
import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.common.user.UserRole;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = PrivacyPolicyController.class)
@Import(com.kinplatform.common.config.SecurityConfig.class)
class PrivacyPolicyControllerTest {

    private static final String PATIENT_EMAIL = "patient@kin.test";
    private static final String ADMIN_EMAIL = "admin@kin.test";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PrivacyPolicyService service;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private RateLimitingFilter rateLimitingFilter;

    @MockBean
    private SubscriptionAccessFilter subscriptionAccessFilter;

    @Autowired
    private ObjectMapper objectMapper;

    private final UUID versionId = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private final UUID adminId = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @BeforeEach
    void setUp() throws Exception {
        lenient()
                .when(userRepository.findByEmail(ADMIN_EMAIL))
                .thenReturn(Optional.of(User.builder()
                        .id(adminId)
                        .email(ADMIN_EMAIL)
                        .role(UserRole.ADMIN)
                        .build()));
        passThrough(jwtAuthenticationFilter);
        passThrough(rateLimitingFilter);
        passThrough(subscriptionAccessFilter);
    }

    private void passThrough(jakarta.servlet.Filter filter) throws Exception {
        doAnswer(invocation -> {
                    FilterChain chain = invocation.getArgument(2, FilterChain.class);
                    chain.doFilter(
                            invocation.getArgument(0, ServletRequest.class),
                            invocation.getArgument(1, ServletResponse.class));
                    return null;
                })
                .when(filter)
                .doFilter(any(), any(), any());
    }

    @Test
    void getActivePolicy_noAuth_returns200() throws Exception {
        com.kinplatform.common.legal.PrivacyPolicyVersion active =
                com.kinplatform.common.legal.PrivacyPolicyVersion.builder()
                        .id(UUID.randomUUID())
                        .version("1.0")
                        .title("Política de Privacidad v1.0")
                        .contentMd("# Política v1.0\nContenido...")
                        .active(true)
                        .build();
        when(service.getActivePolicy()).thenReturn(Optional.of(active));

        // Regresion context-path: el mapping NO lleva /api/v1 (lo aporta
        // server.servlet.context-path). Ver ContextPathRegressionTest.
        mockMvc.perform(get("/public/privacy-policy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("1.0"))
                .andExpect(jsonPath("$.title").value("Política de Privacidad v1.0"));
    }

    @Test
    void getActivePolicy_noActive_returns404() throws Exception {
        when(service.getActivePolicy()).thenReturn(Optional.empty());

        mockMvc.perform(get("/public/privacy-policy")).andExpect(status().isNotFound());
    }

    @Test
    void getAllVersions_noAuth_returns200() throws Exception {
        com.kinplatform.common.legal.PrivacyPolicyVersion v1 =
                com.kinplatform.common.legal.PrivacyPolicyVersion.builder()
                        .id(UUID.randomUUID())
                        .version("1.0")
                        .title("v1.0")
                        .active(true)
                        .build();
        com.kinplatform.common.legal.PrivacyPolicyVersion v2 =
                com.kinplatform.common.legal.PrivacyPolicyVersion.builder()
                        .id(UUID.randomUUID())
                        .version("2.0")
                        .title("v2.0")
                        .active(true)
                        .build();
        when(service.listAllVersions()).thenReturn(List.of(v1, v2));

        mockMvc.perform(get("/public/privacy-policy/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].version").value("1.0"))
                .andExpect(jsonPath("$[1].version").value("2.0"));
    }

    @Test
    void getPolicyByVersion_exists_returns200() throws Exception {
        com.kinplatform.common.legal.PrivacyPolicyVersion version =
                com.kinplatform.common.legal.PrivacyPolicyVersion.builder()
                        .id(UUID.randomUUID())
                        .version("1.0")
                        .title("Política v1.0")
                        .active(true)
                        .build();
        when(service.getPolicyByVersion("1.0")).thenReturn(Optional.of(version));

        mockMvc.perform(get("/public/privacy-policy/1.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("1.0"));
    }

    @Test
    void getPolicyByVersion_notFound_returns404() throws Exception {
        when(service.getPolicyByVersion("99.0")).thenReturn(Optional.empty());

        mockMvc.perform(get("/public/privacy-policy/99.0")).andExpect(status().isNotFound());
    }

    @Test
    void publishNewVersion_noAuth_returns403() throws Exception {
        // CSRF filter blocks unauthenticated POST with 403 (Access Denied)
        mockMvc.perform(
                        post("/admin/privacy-policy")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"version\":\"2.0\",\"title\":\"v2.0\",\"contentMd\":\"# v2.0\",\"effectiveDate\":\"2025-01-01\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = PATIENT_EMAIL, roles = "PATIENT")
    void publishNewVersion_patientRole_returns403() throws Exception {
        mockMvc.perform(
                        post("/admin/privacy-policy")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"version\":\"2.0\",\"title\":\"v2.0\",\"contentMd\":\"# v2.0\",\"effectiveDate\":\"2025-01-01\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = ADMIN_EMAIL, roles = "ADMIN")
    void publishNewVersion_admin_returns201() throws Exception {
        com.kinplatform.common.legal.PrivacyPolicyVersion newVersion =
                com.kinplatform.common.legal.PrivacyPolicyVersion.builder()
                        .id(UUID.randomUUID())
                        .version("2.0")
                        .title("Política v2.0")
                        .contentMd("# v2.0")
                        .effectiveDate(java.time.LocalDate.now())
                        .active(true)
                        .build();
        when(service.publishNewVersion(eq("2.0"), eq("Política v2.0"), eq("# v2.0"), any(), any()))
                .thenReturn(newVersion);

        mockMvc.perform(
                        post("/admin/privacy-policy")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"version\":\"2.0\",\"title\":\"Política v2.0\",\"contentMd\":\"# v2.0\",\"effectiveDate\":\"2025-01-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value("2.0"));
    }
}
