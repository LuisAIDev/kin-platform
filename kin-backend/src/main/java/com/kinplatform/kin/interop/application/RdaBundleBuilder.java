package com.kinplatform.kin.interop.application;

import com.kinplatform.kin.interop.adapter.mapper.EncounterFhirMapper;
import com.kinplatform.kin.interop.adapter.mapper.ObservationFhirMapper;
import com.kinplatform.kin.interop.adapter.mapper.PatientFhirMapper;
import com.kinplatform.kin.interop.domain.snapshot.ClinicalRecordSnapshot;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotEncounter;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotObservation;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotPatient;
import java.time.OffsetDateTime;
import java.util.Date;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Resource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Construye el Bundle FHIR R4 (RDA) a partir de una instantánea clínica.
 *
 * <p>Reutiliza los mappers puros del módulo y produce un Bundle de tipo
 * {@code collection} con el {@code Patient}, su último {@code Encounter} (si
 * existe) y las {@code Observation} disponibles. El id del Bundle se deriva del
 * paciente para que un reintento del mismo caso sea trazable; la marca de tiempo
 * se toma del dato clínico más reciente, nunca de la hora del sistema.</p>
 */
@Component
@ConditionalOnProperty(prefix = "kin.interop", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RdaBundleBuilder {

    private static final String URN_UUID_PREFIX = "urn:uuid:";
    private static final String BUNDLE_ID_PREFIX = "rda-";

    private final PatientFhirMapper patientMapper;
    private final EncounterFhirMapper encounterMapper;
    private final ObservationFhirMapper observationMapper;

    public RdaBundleBuilder(
            PatientFhirMapper patientMapper,
            EncounterFhirMapper encounterMapper,
            ObservationFhirMapper observationMapper) {
        this.patientMapper = patientMapper;
        this.encounterMapper = encounterMapper;
        this.observationMapper = observationMapper;
    }

    /**
     * Construye el Bundle RDA.
     *
     * @param snapshot instantánea clínica de entrada; debe incluir paciente
     * @return Bundle FHIR R4 listo para validar y radicar
     */
    public Bundle build(ClinicalRecordSnapshot snapshot) {
        if (snapshot == null || snapshot.patient() == null) {
            throw new IllegalArgumentException("La instantánea clínica debe incluir un paciente");
        }

        SnapshotPatient patient = snapshot.patient();
        Bundle bundle = new Bundle();
        if (patient.id() != null) {
            bundle.setId(BUNDLE_ID_PREFIX + patient.id());
        }
        bundle.setType(Bundle.BundleType.COLLECTION);

        Date timestamp = latestTimestamp(snapshot);
        if (timestamp != null) {
            bundle.setTimestamp(timestamp);
        }

        addEntry(bundle, patientMapper.toFhir(patient));

        SnapshotEncounter encounter = snapshot.encounter();
        if (encounter != null) {
            addEntry(bundle, encounterMapper.toFhir(encounter));
        }

        for (SnapshotObservation observation : snapshot.observations()) {
            if (observation != null) {
                addEntry(bundle, observationMapper.toFhir(observation));
            }
        }

        return bundle;
    }

    private static void addEntry(Bundle bundle, Resource resource) {
        if (resource == null) {
            return;
        }
        Bundle.BundleEntryComponent entry = bundle.addEntry().setResource(resource);
        if (resource.getIdElement().hasIdPart()) {
            entry.setFullUrl(URN_UUID_PREFIX + resource.getIdElement().getIdPart());
        }
    }

    private static Date latestTimestamp(ClinicalRecordSnapshot snapshot) {
        OffsetDateTime latest = null;
        SnapshotEncounter encounter = snapshot.encounter();
        if (encounter != null && encounter.periodStart() != null) {
            latest = encounter.periodStart();
        }
        for (SnapshotObservation observation : snapshot.observations()) {
            if (observation == null || observation.effectiveAt() == null) {
                continue;
            }
            if (latest == null || observation.effectiveAt().isAfter(latest)) {
                latest = observation.effectiveAt();
            }
        }
        return latest == null ? null : Date.from(latest.toInstant());
    }
}
