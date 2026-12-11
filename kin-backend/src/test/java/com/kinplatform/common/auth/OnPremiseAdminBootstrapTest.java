package com.kinplatform.common.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.common.user.UserRole;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

class OnPremiseAdminBootstrapTest {

    private static final String EMAIL = "admin@hospital.test";
    private static final String PASSWORD = "Hospital-Admin-2026!";
    private static final String PLATFORM = "MEDICAL";

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-password");
    }

    @Test
    void doesNothingWhenAnAdminAlreadyExists() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(true);

        OnPremiseAdminBootstrap bootstrap = bootstrap(EMAIL, PASSWORD);

        assertThatCode(() -> bootstrap.run(null)).doesNotThrowAnyException();
        verify(userRepository, never()).save(any());
    }

    @Test
    void createsTheFirstAdminWhenNoneExists() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        bootstrap(EMAIL, PASSWORD).run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User created = captor.getValue();
        assertThat(created.getEmail()).isEqualTo(EMAIL);
        assertThat(created.getPasswordHash()).isEqualTo("encoded-password");
        assertThat(created.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(created.getPlatform()).isEqualTo(PLATFORM);
        assertThat(created.getIsActive()).isTrue();
        assertThat(created.getEmailVerified()).isTrue();
    }

    @Test
    void usesTheConfiguredAdminPlatform() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        bootstrap(EMAIL, PASSWORD, "salud_profesional").run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPlatform()).isEqualTo("SALUD_PROFESIONAL");
    }

    @Test
    void defaultsToMedicalWhenPlatformIsBlank() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        bootstrap(EMAIL, PASSWORD, "  ").run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPlatform()).isEqualTo("MEDICAL");
    }

    @Test
    void normalizesTheConfiguredEmail() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        bootstrap("  Admin@Hospital.TEST  ", PASSWORD).run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo(EMAIL);
    }

    @Test
    void failsWhenNoAdminExistsAndCredentialsAreMissing() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);

        assertThatThrownBy(() -> bootstrap("", "").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_ADMIN_EMAIL")
                .hasMessageContaining("KIN_ADMIN_INITIAL_PASSWORD");
    }

    @Test
    void failsWhenTheConfiguredPasswordIsTooShort() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);

        assertThatThrownBy(() -> bootstrap(EMAIL, "short").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_ADMIN_INITIAL_PASSWORD");
    }

    @Test
    void refusesToEscalateAnExistingNonAdminAccount() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(new User()));

        assertThatThrownBy(() -> bootstrap(EMAIL, PASSWORD).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_ADMIN_EMAIL");
        verify(userRepository, never()).save(any());
    }

    private OnPremiseAdminBootstrap bootstrap(String email, String password) {
        return bootstrap(email, password, PLATFORM);
    }

    private OnPremiseAdminBootstrap bootstrap(String email, String password, String platform) {
        return new OnPremiseAdminBootstrap(userRepository, passwordEncoder, email, password, platform);
    }
}
