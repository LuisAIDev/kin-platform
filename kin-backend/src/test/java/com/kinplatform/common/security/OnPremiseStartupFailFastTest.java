package com.kinplatform.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Verifica la puerta de arranque on-premise: el contexto no debe levantarse si
 * falta un secreto obligatorio y sí debe hacerlo cuando la configuración es
 * segura.
 */
class OnPremiseStartupFailFastTest {

    private static final String STRONG_DATABASE_PASSWORD = "S3cure-Postgres-Passw0rd-2026";
    private static final String STRONG_CRYPTO_SECRET = "onprem-crypto-secret-0123456789abcdef";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(OnPremiseSecurityValidator.class)
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("onprem", "prod"));

    @TempDir
    private Path tempDir;

    private String licensePath;

    @BeforeEach
    void setUp() throws Exception {
        Path licenseFile = tempDir.resolve("license.key");
        Files.writeString(licenseFile, "license-payload");
        licensePath = licenseFile.toString();
    }

    @Test
    void contextDoesNotStartWhenJwtSecretIsMissing() {
        runner.withPropertyValues(
                        "spring.datasource.password=" + STRONG_DATABASE_PASSWORD,
                        "kin.health.telemedicine.crypto-secret=" + STRONG_CRYPTO_SECRET,
                        "kin.license.file-path=" + licensePath)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("JWT_SECRET");
                });
    }

    @Test
    void contextDoesNotStartWhenLicenseIsMissing() {
        runner.withPropertyValues(
                        "jwt.secret=" + strongJwt(),
                        "spring.datasource.password=" + STRONG_DATABASE_PASSWORD,
                        "kin.health.telemedicine.crypto-secret=" + STRONG_CRYPTO_SECRET,
                        "kin.license.file-path=" + tempDir.resolve("missing.key"))
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("KIN_LICENSE_PATH");
                });
    }

    @Test
    void contextStartsWithACompleteSecureConfiguration() {
        runner.withPropertyValues(
                        "jwt.secret=" + strongJwt(),
                        "spring.datasource.password=" + STRONG_DATABASE_PASSWORD,
                        "kin.health.telemedicine.crypto-secret=" + STRONG_CRYPTO_SECRET,
                        "kin.license.file-path=" + licensePath)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(OnPremiseSecurityValidator.class);
                });
    }

    private static String strongJwt() {
        return Base64.getEncoder()
                .encodeToString("onprem-jwt-secret-0123456789abcdef-0123456789abcdef".getBytes(StandardCharsets.UTF_8));
    }
}
