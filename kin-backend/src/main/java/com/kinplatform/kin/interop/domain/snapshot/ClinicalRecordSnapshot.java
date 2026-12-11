package com.kinplatform.kin.interop.domain.snapshot;

import java.util.List;

/**
 * Instantánea clínica agnóstica del estándar: la entrada del módulo de
 * interoperabilidad.
 *
 * <p>Contiene el paciente, el encuentro y las observaciones asociadas. Por
 * diseño no referencia entidades internas de {@code kin.health.*}, de modo que
 * el mapeo a FHIR no se acopla a su modelo de persistencia.</p>
 */
public record ClinicalRecordSnapshot(
        SnapshotPatient patient, SnapshotEncounter encounter, List<SnapshotObservation> observations) {

    public ClinicalRecordSnapshot {
        observations = observations == null ? List.of() : List.copyOf(observations);
    }
}
