package com.kinplatform.test;

import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Base para los tests de integración de repositorios JPA.
 *
 * <p>Extiende {@link PostgresTestSupport} (PostgreSQL real con Testcontainers) y
 * siembra en {@code @BeforeEach} un paciente, un médico y un usuario FREE para
 * satisfacer las FK a {@code users} de las tablas de dominio. Los IDs quedan
 * expuestos como {@link #patientId}/{@link #physicianId} para que cada test
 * guarde sus entidades sin inventar UUIDs huérfanos.</p>
 */
public abstract class AbstractJpaIntegrationTest extends PostgresTestSupport {

    @Autowired
    protected UserRepository userRepository;

    protected TestDataFactory dataFactory;

    protected User patient;
    protected User physician;
    protected User freeUser;

    protected UUID patientId;
    protected UUID physicianId;

    @BeforeEach
    void seedBaseUsers() {
        dataFactory = new TestDataFactory(userRepository);
        patient = dataFactory.patient();
        physician = dataFactory.physician();
        freeUser = dataFactory.freeUser();
        patientId = patient.getId();
        physicianId = physician.getId();
    }
}
