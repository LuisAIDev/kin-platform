package com.kinplatform.kin.health.common.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kinplatform.common.GlobalExceptionHandler;
import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.common.user.UserRole;
import com.kinplatform.kin.health.common.dto.CreateUserConsentRequest;
import com.kinplatform.kin.health.common.entity.UserConsent;
import com.kinplatform.kin.health.common.repository.UserConsentRepository;
import com.kinplatform.kin.health.common.service.ConsentService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ConsentController.class)
@ContextConfiguration(classes = {
        ConsentController.class,
        ConsentService.class,
        ConsentControllerEmailPrincipalTest.TestSecurityConfig.class
})
@Import(GlobalExceptionHandler.class)
class ConsentControllerEmailPrincipalTest {

    private static final String EMAIL = "patient@kin.test";
    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Configuration
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestSecurityConfig {}

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private UserConsentRepository userConsentRepository;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        EMAIL, null, List.of(new SimpleGrantedAuthority("ROLE_PATIENT"))));

        User user = User.builder()
                .id(USER_ID)
                .email(EMAIL)
                .role(UserRole.PATIENT)
                .build();

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    }

    @Test
    void getMyConsents_withEmailPrincipal_returns200() throws Exception {
        when(userConsentRepository.findByUserId(USER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/health/consents/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void createConsent_withEmailPrincipal_returns201() throws Exception {
        when(userConsentRepository.findByUserIdAndConsentType(USER_ID, UserConsent.ConsentType.HEALTH_DATA))
                .thenReturn(List.of());
        when(userConsentRepository.findByUserIdAndConsentTypeAndVersion(
                        USER_ID, UserConsent.ConsentType.HEALTH_DATA, "1.0"))
                .thenReturn(Optional.empty());
        when(userConsentRepository.saveAndFlush(any(UserConsent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreateUserConsentRequest request = CreateUserConsentRequest.builder()
                .userId(USER_ID)
                .consentType("HEALTH_DATA")
                .version("1.0")
                .accepted(true)
                .build();

        mockMvc.perform(post("/health/consents")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.consentType").value("HEALTH_DATA"))
                .andExpect(jsonPath("$.accepted").value(true));
    }
}
