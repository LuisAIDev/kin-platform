package com.kinplatform.kin.interop.domain.snapshot;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Vista inmutable de un encuentro clínico para interoperabilidad.
 *
 * <p>{@code classCode} usa códigos de contexto de atención (p. ej. {@code AMB},
 * {@code EMER}, {@code IMP}) sin acoplar el dominio al CodeSystem FHIR.</p>
 */
public record SnapshotEncounter(
        UUID id,
        UUID patientId,
        EncounterStatusCode status,
        String classCode,
        OffsetDateTime periodStart,
        OffsetDateTime periodEnd,
        String reasonCode,
        String reasonDisplay) {}
