package com.kinplatform.common.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kinplatform.test.PostgresTestSupport;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Regression test (C7): {@code PricingPlan.features} es una columna JSON
 * (jsonb en PostgreSQL, json en H2) mapeada con
 * {@code @JdbcTypeCode(SqlTypes.JSON)} sobre un String JSON. Verifica el
 * round-trip real del JSON contra PostgreSQL 18 (Testcontainers, con Flyway
 * V1..V11) y que DataInitializer siembra los planes sin el error "column
 * features is of type jsonb but expression is of type character varying".
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@ActiveProfiles("test")
class PricingPlanFeaturesJpaTest extends PostgresTestSupport {

    @Autowired
    private PricingPlanRepository repository;

    @Autowired
    private EntityManager entityManager;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void dataInitializer_siembraPlanesConFeaturesComoJson() throws Exception {
        var initializer = new DataInitializer(repository, new ObjectMapper());
        initializer.run();

        assertEquals(
                3,
                repository
                        .findByVerticalAndIsActiveTrueOrderByPriceAsc(ProductVertical.EMPRESAS)
                        .size());

        var free = repository
                .findByCodeAndVertical("FREE", ProductVertical.EMPRESAS)
                .orElseThrow();
        var freeFeatures = MAPPER.readValue(free.getFeatures(), new TypeReference<List<String>>() {});
        assertEquals(4, freeFeatures.size());
        assertTrue(freeFeatures.contains("Scoring de viabilidad"));
        assertEquals(new BigDecimal("0.00"), free.getPrice());
        assertEquals(new BigDecimal("0.00"), free.getPriceCop());

        var standard = repository
                .findByCodeAndVertical("STANDARD", ProductVertical.EMPRESAS)
                .orElseThrow();
        assertEquals(new BigDecimal("15.00"), standard.getPrice());
        assertEquals(new BigDecimal("60000.00"), standard.getPriceCop());
        assertEquals(5, standard.getMaxProjects());
        assertTrue(standard.getAdvancedAI());

        var premium = repository
                .findByCodeAndVertical("PREMIUM", ProductVertical.EMPRESAS)
                .orElseThrow();
        assertEquals(new BigDecimal("22.00"), premium.getPrice());
        assertEquals(new BigDecimal("88000.00"), premium.getPriceCop());
        assertEquals(null, premium.getMaxProjects());
        var premiumFeatures = MAPPER.readValue(premium.getFeatures(), new TypeReference<List<String>>() {});
        assertTrue(premiumFeatures.contains("Proyectos ilimitados"));
    }

    @Test
    void dataInitializer_adoptaPlanLegacySinCodeEnLugarDeDuplicarlo() throws Exception {
        // PostgresTestSupport preserva pricing_plans (datos sembrados por Flyway),
        // así que aquí se eliminan los planes EMPRESAS dentro de la transacción
        // del test para reproducir el escenario real de adopción legacy: no debe
        // existir ya un plan con code FREE.
        repository.findAll().stream()
                .filter(plan -> plan.getVertical() == ProductVertical.EMPRESAS)
                .forEach(repository::delete);
        repository.flush();

        var legacy = PricingPlan.builder()
                .name("GRATIS")
                .vertical(ProductVertical.EMPRESAS)
                .description("Plan legacy")
                .price(BigDecimal.ZERO)
                .features("[]")
                .isActive(false)
                .advancedAI(false)
                .pdfExport(false)
                .supportLevel(SupportLevel.BASIC)
                .viabilityScoringDetail(ViabilityScoringDetail.BASIC)
                .build();
        repository.saveAndFlush(legacy);

        new DataInitializer(repository, new ObjectMapper()).run();

        var adopted = repository
                .findByCodeAndVertical("FREE", ProductVertical.EMPRESAS)
                .orElseThrow();
        assertEquals(legacy.getId(), adopted.getId());
        assertEquals("FREE", adopted.getCode());
        assertEquals(new BigDecimal("0.00"), adopted.getPriceCop());
        assertTrue(adopted.getIsActive());
        assertTrue(repository.findByVerticalAndIsActiveTrueOrderByPriceAsc(ProductVertical.EMPRESAS).stream()
                .noneMatch(plan -> plan.getCode() == null));
    }

    @Test
    void planesTienenBillingPeriodValido() throws Exception {
        var initializer = new DataInitializer(repository, new ObjectMapper());
        initializer.run();

        List<String> billingPeriods = entityManager
                .createNativeQuery(
                        "SELECT DISTINCT billing_period FROM pricing_plans WHERE code IN ('FREE','STANDARD','PREMIUM')")
                .getResultList();

        assertFalse(billingPeriods.isEmpty());
        for (Object bp : billingPeriods) {
            assertEquals("monthly", bp);
        }
    }

    @Test
    void features_json_roundTripComoStringJson() throws Exception {
        var features = "[\"Hasta 3 proyectos\",\"Exportación a PDF\"]";
        var plan = PricingPlan.builder()
                .name("Plan Prueba")
                .description("Descripción de prueba")
                .price(new BigDecimal("5.00"))
                .features(features)
                .maxProjects(3)
                .messagesPerMonth(10)
                .advancedAI(false)
                .pdfExport(false)
                .supportLevel(SupportLevel.BASIC)
                .viabilityScoringDetail(ViabilityScoringDetail.BASIC)
                .isActive(true)
                .build();

        repository.saveAndFlush(plan);
        entityManager.clear();

        var restored = repository.findByName("Plan Prueba").orElseThrow();
        var restoredFeatures = MAPPER.readValue(restored.getFeatures(), new TypeReference<List<String>>() {});
        assertEquals(List.of("Hasta 3 proyectos", "Exportación a PDF"), restoredFeatures);
    }
}
