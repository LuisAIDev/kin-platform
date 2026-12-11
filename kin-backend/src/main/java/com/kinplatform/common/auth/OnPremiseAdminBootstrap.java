package com.kinplatform.common.auth;

import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.common.user.UserRole;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crea el primer usuario ADMIN de una instalación on-premise.
 *
 * <p>Un hospital nuevo no tiene forma de entrar al panel de administración si
 * la base arranca vacía. Este runner, activo solo con el perfil {@code onprem},
 * garantiza que exista al menos un ADMIN:</p>
 *
 * <ul>
 *   <li>Si ya existe un ADMIN, no hace nada (idempotente entre reinicios).</li>
 *   <li>Si no existe, lo crea con {@code KIN_ADMIN_EMAIL} y
 *       {@code KIN_ADMIN_INITIAL_PASSWORD}.</li>
 *   <li>Si el correo ya pertenece a otro usuario, se niega a escalarlo
 *       silenciosamente y falla con un mensaje claro.</li>
 * </ul>
 */
@Slf4j
@Component
@Profile("onprem")
public class OnPremiseAdminBootstrap implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 12;

    private static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminInitialPassword;
    private final String adminPlatform;

    public OnPremiseAdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${kin.onprem.admin.email:}") String adminEmail,
            @Value("${kin.onprem.admin.initial-password:}") String adminInitialPassword,
            @Value("${kin.onprem.admin.platform:MEDICAL}") String adminPlatform) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminInitialPassword = adminInitialPassword;
        this.adminPlatform = adminPlatform;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(UserRole.ADMIN)) {
            log.info("OnPremiseAdminBootstrap: ya existe un usuario ADMIN; no se crea ninguno.");
            return;
        }

        String email = normalize(adminEmail);
        String password = adminInitialPassword == null ? "" : adminInitialPassword;
        String platform = normalizePlatform(adminPlatform);

        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException(
                    "No existe ningun usuario ADMIN y faltan KIN_ADMIN_EMAIL / KIN_ADMIN_INITIAL_PASSWORD."
                            + " Define ambas variables para crear el administrador inicial del hospital.");
        }
        if (!email.matches(EMAIL_PATTERN)) {
            throw new IllegalStateException("KIN_ADMIN_EMAIL no tiene un formato de correo valido.");
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "KIN_ADMIN_INITIAL_PASSWORD debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres.");
        }
        if (userRepository.findByEmail(email).isPresent()) {
            throw new IllegalStateException(
                    "Ya existe un usuario con el correo configurado en KIN_ADMIN_EMAIL pero no es ADMIN."
                            + " Usa otro correo para el administrador inicial o promueve la cuenta manualmente.");
        }

        User admin = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .fullName("Administrador KIN")
                .role(UserRole.ADMIN)
                .platform(platform)
                .isActive(true)
                .emailVerified(true)
                .healthDataConsent(true)
                .build();
        userRepository.save(admin);

        log.info(
                "OnPremiseAdminBootstrap: usuario ADMIN inicial creado ({}). Cambia la contrasena tras el"
                        + " primer inicio de sesion.",
                email);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).trim();
    }

    /**
     * Normaliza la vertical del administrador inicial. {@code KIN_ADMIN_PLATFORM}
     * permite que el ADMIN del hospital aterrice en la interfaz de salud; el
     * valor por defecto ({@code MEDICAL}) se define en {@code application-onprem.yml}.
     */
    private static String normalizePlatform(String value) {
        if (value == null || value.isBlank()) {
            return "MEDICAL";
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
