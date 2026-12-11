package com.kinplatform.kin.interop.domain.snapshot;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Vista inmutable de una observación clínica (signos vitales, resultados, triaje).
 *
 * <p>El valor puede expresarse como cantidad ({@code value} + {@code unit}) o
 * como texto ({@code valueText}); los mappers eligen la representación FHIR
 * adecuada.</p>
 */
public record SnapshotObservation(
        UUID id,
        UUID patientId,
        UUID encounterId,
        ObservationStatusCode status,
        String code,
        String codeSystem,
        String codeDisplay,
        BigDecimal value,
        String unit,
        String valueText,
        OffsetDateTime effectiveAt) {}
