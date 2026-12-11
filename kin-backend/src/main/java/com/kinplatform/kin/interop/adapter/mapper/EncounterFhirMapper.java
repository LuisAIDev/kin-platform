package com.kinplatform.kin.interop.adapter.mapper;

import com.kinplatform.kin.interop.domain.snapshot.EncounterStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotEncounter;
import com.kinplatform.kin.interop.port.FhirMapper;
import java.time.OffsetDateTime;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.DateTimeType;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.Period;
import org.hl7.fhir.r4.model.Reference;
import org.springframework.stereotype.Component;

/**
 * Mapea {@link SnapshotEncounter} a un {@link Encounter} FHIR R4.
 *
 * <p>Puro y determinista: las marcas de tiempo se derivan de los valores de
 * entrada, nunca de la hora del sistema.</p>
 */
@Component
public class EncounterFhirMapper implements FhirMapper<SnapshotEncounter, Encounter> {

    private static final String ACT_CODE_SYSTEM = "http://terminology.hl7.org/CodeSystem/v3-ActCode";

    @Override
    public Encounter toFhir(SnapshotEncounter source) {
        Encounter encounter = new Encounter();
        if (source.id() != null) {
            encounter.setId(source.id().toString());
        }

        if (source.status() != null) {
            encounter.setStatus(toFhirStatus(source.status()));
        }

        if (hasText(source.classCode())) {
            encounter.setClass_(new Coding().setSystem(ACT_CODE_SYSTEM).setCode(source.classCode()));
        }

        if (source.patientId() != null) {
            encounter.setSubject(new Reference("Patient/" + source.patientId()));
        }

        Period period = toPeriod(source.periodStart(), source.periodEnd());
        if (!period.isEmpty()) {
            encounter.setPeriod(period);
        }

        if (hasText(source.reasonCode()) || hasText(source.reasonDisplay())) {
            encounter.addReasonCode(toReason(source));
        }

        return encounter;
    }

    private static Period toPeriod(OffsetDateTime start, OffsetDateTime end) {
        Period period = new Period();
        if (start != null) {
            period.setStartElement(toDateTime(start));
        }
        if (end != null) {
            period.setEndElement(toDateTime(end));
        }
        return period;
    }

    private static CodeableConcept toReason(SnapshotEncounter source) {
        CodeableConcept reason = new CodeableConcept();
        if (hasText(source.reasonCode())) {
            reason.addCoding(new Coding().setCode(source.reasonCode()));
        }
        if (hasText(source.reasonDisplay())) {
            reason.setText(source.reasonDisplay());
        }
        return reason;
    }

    private static DateTimeType toDateTime(OffsetDateTime value) {
        return new DateTimeType(value.toInstant().toString());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static Encounter.EncounterStatus toFhirStatus(EncounterStatusCode status) {
        return switch (status) {
            case PLANNED -> Encounter.EncounterStatus.PLANNED;
            case ARRIVED -> Encounter.EncounterStatus.ARRIVED;
            case TRIAGED -> Encounter.EncounterStatus.TRIAGED;
            case IN_PROGRESS -> Encounter.EncounterStatus.INPROGRESS;
            case ONLEAVE -> Encounter.EncounterStatus.ONLEAVE;
            case FINISHED -> Encounter.EncounterStatus.FINISHED;
            case CANCELLED -> Encounter.EncounterStatus.CANCELLED;
            case ENTERED_IN_ERROR -> Encounter.EncounterStatus.ENTEREDINERROR;
            case UNKNOWN -> Encounter.EncounterStatus.UNKNOWN;
        };
    }
}
