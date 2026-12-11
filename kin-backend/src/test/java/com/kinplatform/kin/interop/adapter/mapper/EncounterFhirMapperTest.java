package com.kinplatform.kin.interop.adapter.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.IParser;
import com.kinplatform.kin.interop.domain.snapshot.EncounterStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotEncounter;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.hl7.fhir.r4.model.Encounter;
import org.junit.jupiter.api.Test;

class EncounterFhirMapperTest {

    private static final UUID ENCOUNTER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID PATIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final FhirContext FHIR_CONTEXT = FhirContext.forR4();
    private static final IParser JSON_PARSER = FHIR_CONTEXT.newJsonParser();

    private final EncounterFhirMapper mapper = new EncounterFhirMapper();

    @Test
    void mapsStatusClassSubjectAndReason() {
        Encounter encounter = mapper.toFhir(fullEncounter());

        assertThat(encounter.getId()).isEqualTo(ENCOUNTER_ID.toString());
        assertThat(encounter.getStatus()).isEqualTo(Encounter.EncounterStatus.FINISHED);
        assertThat(encounter.getClass_().getSystem()).isEqualTo("http://terminology.hl7.org/CodeSystem/v3-ActCode");
        assertThat(encounter.getClass_().getCode()).isEqualTo("AMB");
        assertThat(encounter.getSubject().getReference()).isEqualTo("Patient/" + PATIENT_ID);
        assertThat(encounter.getReasonCode().get(0).getText()).isEqualTo("Control de hipertensión");
    }

    @Test
    void serializesPeriodInstantsAsIsoUtc() {
        Encounter encounter = mapper.toFhir(fullEncounter());

        assertThat(JSON_PARSER.encodeResourceToString(encounter))
                .contains("\"start\":\"2025-01-01T10:00:00Z\"")
                .contains("\"end\":\"2025-01-01T10:30:00Z\"");
    }

    @Test
    void omitsPeriodWhenNotInformed() {
        SnapshotEncounter source = new SnapshotEncounter(
                ENCOUNTER_ID, PATIENT_ID, EncounterStatusCode.PLANNED, "AMB", null, null, null, null);

        Encounter encounter = mapper.toFhir(source);

        assertThat(encounter.hasPeriod()).isFalse();
        assertThat(encounter.getReasonCode()).isEmpty();
    }

    @Test
    void isDeterministic() {
        String first = JSON_PARSER.encodeResourceToString(mapper.toFhir(fullEncounter()));
        String second = JSON_PARSER.encodeResourceToString(mapper.toFhir(fullEncounter()));

        assertThat(first).isEqualTo(second);
    }

    private static SnapshotEncounter fullEncounter() {
        return new SnapshotEncounter(
                ENCOUNTER_ID,
                PATIENT_ID,
                EncounterStatusCode.FINISHED,
                "AMB",
                OffsetDateTime.of(2025, 1, 1, 10, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2025, 1, 1, 10, 30, 0, 0, ZoneOffset.UTC),
                "I10",
                "Control de hipertensión");
    }
}
