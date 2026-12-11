package com.kinplatform.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

class OnPremiseSecurityValidatorTest {

    private static final String STRONG_DATABASE_PASSWORD = "S3cure-Postgres-Passw0rd-2026";
    private static final String STRONG_CRYPTO_SECRET = "onprem-crypto-secret-0123456789abcdef";

    @TempDir
    private Path tempDir;

    private Path licenseFile;
    private MockEnvironment environment;

    @BeforeEach
    void setUp() throws Exception {
        licenseFile = tempDir.resolve("license.key");
        Files.writeString(licenseFile, "license-payload");

        environment = new MockEnvironment();
        environment.setActiveProfiles("onprem", "prod");
        environment.setProperty("jwt.secret", strongJwt());
        environment.setProperty("spring.datasource.password", STRONG_DATABASE_PASSWORD);
        environment.setProperty("kin.health.telemedicine.crypto-secret", STRONG_CRYPTO_SECRET);
        environment.setProperty("kin.license.file-path", licenseFile.toString());
    }

    @Test
    void acceptsCompleteSecureConfiguration() {
        assertThatCode(this::validate).doesNotThrowAnyException();
    }

    @Test
    void failsWhenJwtSecretIsMissing() {
        environment.setProperty("jwt.secret", "");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void failsWhenJwtSecretIsTheTestValue() {
        environment.setProperty(
                "jwt.secret",
                "a2luLXBsYXRmb3JtLXNlY3VyZS1qd3Qtc2VjcmV0LWZvci1wcm9kdWN0aW9uLWNlcnRpZmljYXRpb24tMjAyNi0wMTIzNDU2Nzg5YWJjZGVm");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void failsWhenJwtSecretIsTooShort() {
        environment.setProperty(
                "jwt.secret", Base64.getEncoder().encodeToString("short".getBytes(StandardCharsets.UTF_8)));
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void failsWhenJwtSecretIsNotBase64() {
        environment.setProperty("jwt.secret", "not-a-base64-value");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void failsWhenDatabasePasswordIsMissing() {
        environment.setProperty("spring.datasource.password", "");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POSTGRES_PASSWORD");
    }

    @Test
    void failsWhenDatabasePasswordIsTheTestValue() {
        environment.setProperty("spring.datasource.password", "test_pass_123");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POSTGRES_PASSWORD");
    }

    @Test
    void failsWhenCryptoSecretIsTheDevelopmentKey() {
        environment.setProperty("kin.health.telemedicine.crypto-secret", "kin-telemedicine-dev-key");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET");
    }

    @Test
    void failsWhenCryptoSecretIsTheTestKey() {
        environment.setProperty(
                "kin.health.telemedicine.crypto-secret", "kin-test-telemedicine-crypto-secret-0123456789");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET");
    }

    @Test
    void failsWhenCryptoSecretIsTooShort() {
        environment.setProperty("kin.health.telemedicine.crypto-secret", "too-short");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET");
    }

    @Test
    void failsWhenLicensePathIsMissing() {
        environment.setProperty("kin.license.file-path", "");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_LICENSE_PATH");
    }

    @Test
    void failsWhenLicenseFileDoesNotExist() {
        environment.setProperty(
                "kin.license.file-path", tempDir.resolve("missing.key").toString());
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("KIN_LICENSE_PATH");
    }

    @Test
    void failsWhenDevelopmentProfileIsAlsoActive() {
        environment.setActiveProfiles("onprem", "prod", "dev");
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("dev");
    }

    @Test
    void failsWhenSecretsAreReused() {
        environment.setProperty("spring.datasource.password", STRONG_CRYPTO_SECRET);
        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("reutiliz");
    }

    @Test
    void aggregatesAllMissingVariablesInASingleException() {
        environment.setProperty("jwt.secret", "");
        environment.setProperty("spring.datasource.password", "");
        environment.setProperty("kin.health.telemedicine.crypto-secret", "");
        environment.setProperty("kin.license.file-path", "");

        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET")
                .hasMessageContaining("POSTGRES_PASSWORD")
                .hasMessageContaining("KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET")
                .hasMessageContaining("KIN_LICENSE_PATH");
    }

    @Test
    void neverLeaksSecretValuesInTheErrorMessage() {
        String leakedCandidate = "my-ultra-secret-value-123";
        environment.setProperty("jwt.secret", leakedCandidate);

        assertThatThrownBy(this::validate)
                .isInstanceOf(IllegalStateException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain(leakedCandidate));
    }

    private void validate() {
        new OnPremiseSecurityValidator(environment).afterPropertiesSet();
    }

    private static String strongJwt() {
        return Base64.getEncoder()
                .encodeToString("onprem-jwt-secret-0123456789abcdef-0123456789abcdef".getBytes(StandardCharsets.UTF_8));
    }
}
