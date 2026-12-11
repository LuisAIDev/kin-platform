package com.kinplatform.kin.interop.domain.snapshot;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Vista inmutable de un paciente para interoperabilidad.
 *
 * <p>Agnóstica del estándar (sin tipos FHIR) y estable frente a cambios internos
 * de {@code kin.health.*}: es el contrato de entrada de los mappers.</p>
 */
public record SnapshotPatient(
        UUID id,
        String identifierValue,
        String identifierSystem,
        String familyName,
        String givenName,
        LocalDate birthDate,
        AdministrativeGender gender,
        String phone,
        String addressLine,
        String city,
        String country) {}
