package com.kinplatform.test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Soporte base para tests que requieren PostgreSQL 18 real proporcionado por
 * Testcontainers (paridad con Neon, AD-8). El contenedor es {@code static} y
 * compartido por todas las clases que extienden esta base: se arranca una sola
 * vez por JVM y cada contexto de Spring ejecuta Flyway V1..V15 sobre él. La
 * suite crea y destruye su propia base temporal; nunca apunta a Neon.
 *
 * <p>Los valores del datasource se inyectan con {@code @DynamicPropertySource}
 * (precedencia máxima), de modo que ni {@code application-test.yml} ni el
 * {@code .env} interfieran.</p>
 *
 * <p><b>Aislamiento entre clases:</b> como el contenedor es compartido, antes
 * de cada clase se truncan únicamente las tablas con datos generados por los
 * tests (p. ej. {@code users}, citas, mensajes, recordatorios, alertas o
 * consultas de triaje). Las tablas de referencia sembradas por Flyway
 * (catálogos médicos, planes, tarifarios, etc.) se preservan intactas mediante
 * {@link #REFERENCE_TABLES}, de modo que el esquema determinista no se pierde
 * entre clases ni se arrastran datos residuales de una clase a otra.</p>
 */
public abstract class PostgresTestSupport {

    /**
     * Tablas de referencia sembradas por Flyway que NUNCA deben truncarse.
     * Mantener esta lista sincronizada con los {@code INSERT} de
     * {@code db/migration}: si una migración nueva siembra datos de catálogo,
     * debe añadirse aquí para no perderlos.
     */
    private static final Set<String> REFERENCE_TABLES = Set.of(
            "symptoms",
            "conditions",
            "symptom_condition_relations",
            "risk_factors",
            "recommended_tests",
            "pricing_plans",
            "categories",
            "cups_catalog",
            "invima_catalog",
            "tariffs_cups",
            "eps_contracts",
            "copay_rules",
            "sispro_modalidad_pago",
            "sispro_cobertura_plan",
            "sispro_concepto_recaudo",
            "sispro_tipo_id");

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:18-alpine")
            .withDatabaseName("kin_test")
            .withUsername("kin_test")
            .withPassword("kin_test");

    static {
        POSTGRES.start();
    }

    @BeforeAll
    static void cleanDatabaseBeforeClass() {
        try (Connection conn = DriverManager.getConnection(
                        POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                Statement stmt = conn.createStatement()) {
            List<String> tablesToTruncate = new ArrayList<>();
            try (ResultSet rs = stmt.executeQuery("SELECT tablename FROM pg_tables WHERE schemaname = 'public'")) {
                while (rs.next()) {
                    String table = rs.getString("tablename");
                    if (!"flyway_schema_history".equals(table) && !REFERENCE_TABLES.contains(table)) {
                        tablesToTruncate.add(table);
                    }
                }
            }
            if (tablesToTruncate.isEmpty()) {
                return;
            }
            String tableList = tablesToTruncate.stream()
                    .map(PostgresTestSupport::quoteIdentifier)
                    .collect(Collectors.joining(", "));
            stmt.execute("TRUNCATE TABLE " + tableList + " RESTART IDENTITY CASCADE");
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "No se pudo limpiar la base de tests antes de la clase (Testcontainers)", e);
        }
    }

    private static String quoteIdentifier(String identifier) {
        return "public.\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }
}
