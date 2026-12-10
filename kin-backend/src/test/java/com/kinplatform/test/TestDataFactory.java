package com.kinplatform.test;

import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.common.user.UserRole;
import java.util.UUID;

/**
 * Fábrica de datos persistidos para los tests de integración JPA.
 *
 * <p>Crea usuarios reales en {@code users} con {@code saveAndFlush} para
 * satisfacer las FK de las tablas de dominio antes de que el test guarde sus
 * entidades. Usa emails únicos (UUID) para no chocar con la restricción
 * {@code uq_users_email} entre tests o entre clases con contexto cacheado.</p>
 */
public final class TestDataFactory {

    private static final String PASSWORD_HASH = "test-hash";

    private final UserRepository userRepository;

    public TestDataFactory(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User patient() {
        return create(UserRole.PATIENT, "patient");
    }

    public User physician() {
        return create(UserRole.PHYSICIAN, "physician");
    }

    public User freeUser() {
        return create(UserRole.FREE, "free");
    }

    public User create(UserRole role, String prefix) {
        return userRepository.saveAndFlush(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@kin.test")
                .passwordHash(PASSWORD_HASH)
                .fullName(prefix)
                .role(role)
                .build());
    }
}
