package com.kinplatform.common.security;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Puerta de seguridad para instalaciones on-premise.
 *
 * <p>Un hospital no puede arrancar con secretos de desarrollo, contraseñas
 * débiles o sin licencia. Este bean se activa únicamente con el perfil
 * {@code onprem} y valida, durante la inicialización del contexto, que la
 * configuración mínima de seguridad esté presente y sea fuerte.</p>
 *
 * <p>Los errores se agrupan en una sola excepción para que el administrador
 * corrija todo de una vez. Los mensajes nombran las variables afectadas pero
 * <strong>nunca</strong> imprimen sus valores reales.</p>
 */
@Component
@Profile("onprem")
public class OnPremiseSecurityValidator implements InitializingBean {

    static final int MIN_JWT_BYTES = 32;
    static final int MIN_DATABASE_PASSWORD_LENGTH = 16;
    static final int MIN_CRYPTO_SECRET_LENGTH = 32;

    private static final Set<String> FORBIDDEN_PROFILES = Set.of("dev", "test");

    /**
     * Valores de prueba o placeholders conocidos que jamás deben usarse en una
     * instalación de hospital.
     */
    private static final Set<String> WEAK_SECRETS = Set.of(
            "test_pass_123",
            "kin-telemedicine-dev-key",
            "kin-test-telemedicine-crypto-secret-0123456789",
            "test-crypto-secret-test-crypto-secret-test-crypto-secret-test-crypto-secret",
            "cambiar_esta_password",
            "cambiar_este_secreto_base64",
            "changeme",
            "change-me",
            "password",
            "postgres",
            "admin",
            "secret",
            "123456",
            "test",
            "kin-platform-secure-jwt-secret-for-production-certification-2026-0123456789abcdef",
            "a2luLXBsYXRmb3JtLXNlY3VyZS1qd3Qtc2VjcmV0LWZvci1wcm9kdWN0aW9uLWNlcnRpZmljYXRpb24tMjAyNi0wMTIzNDU2Nzg5YWJjZGVm");

    private final Environment environment;

    public OnPremiseSecurityValidator(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        List<String> errors = new ArrayList<>();

        validateProfiles(errors);
        String jwtSecret = validateJwtSecret(errors);
        String databasePassword = validateDatabasePassword(errors);
        String cryptoSecret = validateCryptoSecret(errors);
        validateLicensePath(errors);
        validateAdminSettings(errors);
        validateNoSecretReuse(errors, jwtSecret, databasePassword, cryptoSecret);

        if (!errors.isEmpty()) {
            throw new IllegalStateException(
                    "Configuracion ON-PREMISE insegura o incompleta. Corrige lo siguiente antes de arrancar:\n - "
                            + String.join("\n - ", errors));
        }
    }

    private void validateProfiles(List<String> errors) {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        for (String forbidden : FORBIDDEN_PROFILES) {
            if (activeProfiles.contains(forbidden)) {
                errors.add("El perfil 'onprem' no puede combinarse con el perfil '" + forbidden
                        + "'. Usa SPRING_PROFILES_ACTIVE=onprem.");
            }
        }
        if (!activeProfiles.contains("onprem")) {
            errors.add("El perfil activo debe ser 'onprem' (SPRING_PROFILES_ACTIVE=onprem).");
        }
        if (!activeProfiles.contains("prod")) {
            errors.add("El perfil 'onprem' debe activar 'prod' mediante el grupo de perfiles definido"
                    + " en application.yml (evita los clientes stub de facturacion/MIPRES).");
        }
    }

    private String validateJwtSecret(List<String> errors) {
        String secret = firstNonBlank("jwt.secret", "JWT_SECRET");
        if (isBlank(secret)) {
            errors.add("JWT_SECRET no esta configurado. Genera uno con: openssl rand -base64 64");
            return null;
        }
        if (isWeak(secret)) {
            errors.add(
                    "JWT_SECRET usa un valor de prueba o placeholder. Genera uno unico con: openssl rand -base64 64");
            return null;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(secret);
            if (decoded.length < MIN_JWT_BYTES) {
                errors.add("JWT_SECRET debe decodificar a al menos " + MIN_JWT_BYTES
                        + " bytes (HS256). Genera uno con: openssl rand -base64 64");
            }
        } catch (IllegalArgumentException ex) {
            errors.add("JWT_SECRET debe ser Base64 valido. Genera uno con: openssl rand -base64 64");
        }
        return secret;
    }

    private String validateDatabasePassword(List<String> errors) {
        String password = firstNonBlank("spring.datasource.password", "DATABASE_PASSWORD", "POSTGRES_PASSWORD");
        if (isBlank(password)) {
            errors.add("POSTGRES_PASSWORD (o DATABASE_PASSWORD) no esta configurado. Define una contrasena"
                    + " unica de al menos " + MIN_DATABASE_PASSWORD_LENGTH + " caracteres.");
            return null;
        }
        if (isWeak(password) || password.length() < MIN_DATABASE_PASSWORD_LENGTH) {
            errors.add("POSTGRES_PASSWORD es debil. Usa una contrasena unica de al menos "
                    + MIN_DATABASE_PASSWORD_LENGTH + " caracteres (no reutilices valores de prueba).");
            return null;
        }
        return password;
    }

    private String validateCryptoSecret(List<String> errors) {
        String secret = firstNonBlank("kin.health.telemedicine.crypto-secret", "KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET");
        if (isBlank(secret)) {
            errors.add("KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET no esta configurado. Es obligatorio para"
                    + " proteger los mensajes medicos en reposo.");
            return null;
        }
        if (isWeak(secret)) {
            errors.add("KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET usa un valor de prueba o de desarrollo."
                    + " Genera un secreto unico de al menos " + MIN_CRYPTO_SECRET_LENGTH + " caracteres.");
            return null;
        }
        if (secret.length() < MIN_CRYPTO_SECRET_LENGTH) {
            errors.add("KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET debe tener al menos " + MIN_CRYPTO_SECRET_LENGTH
                    + " caracteres.");
            return null;
        }
        return secret;
    }

    private void validateLicensePath(List<String> errors) {
        String configuredPath = firstNonBlank("kin.license.file-path", "KIN_LICENSE_PATH");
        if (isBlank(configuredPath)) {
            errors.add("KIN_LICENSE_PATH no esta configurado. Monta la licencia del hospital y define"
                    + " la ruta del archivo (p. ej. /opt/kin/config/license.key).");
            return;
        }
        Path path;
        try {
            path = Path.of(configuredPath);
        } catch (RuntimeException ex) {
            errors.add("KIN_LICENSE_PATH no es una ruta valida.");
            return;
        }
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            errors.add("KIN_LICENSE_PATH no apunta a un archivo de licencia legible: " + configuredPath);
        }
    }

    private void validateAdminSettings(List<String> errors) {
        String email = firstNonBlank("kin.onprem.admin.email", "KIN_ADMIN_EMAIL");
        String password = firstNonBlank("kin.onprem.admin.initial-password", "KIN_ADMIN_INITIAL_PASSWORD");
        boolean emailConfigured = !isBlank(email);
        boolean passwordConfigured = !isBlank(password);
        if (!emailConfigured && !passwordConfigured) {
            return;
        }
        if (!emailConfigured || !passwordConfigured) {
            errors.add("KIN_ADMIN_EMAIL y KIN_ADMIN_INITIAL_PASSWORD deben configurarse juntos"
                    + " (o ambos omitirse si ya existe un administrador).");
            return;
        }
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            errors.add("KIN_ADMIN_EMAIL no tiene un formato de correo valido.");
        }
        if (isWeak(password) || password.length() < 12) {
            errors.add("KIN_ADMIN_INITIAL_PASSWORD es debil. Usa al menos 12 caracteres y no reutilices"
                    + " valores de prueba.");
        }
    }

    private void validateNoSecretReuse(
            List<String> errors, String jwtSecret, String databasePassword, String cryptoSecret) {
        if (jwtSecret != null && jwtSecret.equals(databasePassword)) {
            errors.add("JWT_SECRET y POSTGRES_PASSWORD no deben reutilizarse entre si.");
        }
        if (jwtSecret != null && jwtSecret.equals(cryptoSecret)) {
            errors.add("JWT_SECRET y KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET no deben reutilizarse entre si.");
        }
        if (databasePassword != null && databasePassword.equals(cryptoSecret)) {
            errors.add("POSTGRES_PASSWORD y KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET no deben reutilizarse entre si.");
        }
    }

    private String firstNonBlank(String... keys) {
        for (String key : keys) {
            String value;
            try {
                value = environment.getProperty(key);
            } catch (IllegalArgumentException ex) {
                // Placeholder sin resolver (p. ej. ${JWT_SECRET} sin valor):
                // se ignora y se prueban las claves alternativas.
                continue;
            }
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static boolean isWeak(String value) {
        String normalized = value.trim();
        return WEAK_SECRETS.contains(normalized) || WEAK_SECRETS.contains(normalized.toLowerCase(Locale.ROOT));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
