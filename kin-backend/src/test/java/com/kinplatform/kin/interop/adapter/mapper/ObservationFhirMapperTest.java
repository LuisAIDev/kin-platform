package com.kinplatform.kin.interop.adapter.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.IParser;
import com.kinplatform.kin.interop.domain.snapshot.ObservationStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotObservation;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.hl7.fhir.r4.model.Observation;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.StringType;
import org.junit.jupiter.api.Test;

class ObservationFhirMapperTest {

    private static final UUID OBSERVATION_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID PATIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ENCOUNTER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final FhirContext FHIR_CONTEXT = FhirContext.forR4();
    private static final IParser JSON_PARSER = FHIR_CONTEXT.newJsonParser();

    private final ObservationFhirMapper mapper = new ObservationFhirMapper();

    @Test
    void mapsQuantityValueWithUnit() {
        Observation observation = mapper.toFhir(quantityObservation());

        assertThat(observation.getId()).isEqualTo(OBSERVATION_ID.toString());
        assertThat(observation.getStatus()).isEqualTo(Observation.ObservationStatus.FINAL);
        assertThat(observation.getCode().getCoding().get(0).getSystem()).isEqualTo("http://loinc.org");
        assertThat(observation.getCode().getCoding().get(0).getCode()).isEqualTo("8867-4");
        assertThat(observation.getCode().getText()).isEqualTo("Frecuencia cardiaca");
        assertThat(observation.getSubject().getReference()).isEqualTo("Patient/" + PATIENT_ID);
        assertThat(observation.getEncounter().getReference()).isEqualTo("Encounter/" + ENCOUNTER_ID);
        Quantity quantity = (Quantity) observation.getValue();
        assertThat(quantity.getValue()).isEqualByComparingTo(new BigDecimal("78"));
        assertThat(quantity.getUnit()).isEqualTo("beats/min");
    }

    @Test
    void serializesEffectiveInstantAsIsoUtc() {
        Observation observation = mapper.toFhir(quantityObservation());

        assertThat(JSON_PARSER.encodeResourceToString(observation))
                .contains("\"effectiveDateTime\":\"2025-01-01T09:55:00Z\"");
    }

    @Test
    void mapsTextValueWhenQuantityIsAbsent() {
        SnapshotObservation source = new SnapshotObservation(
                OBSERVATION_ID,
                PATIENT_ID,
                null,
                ObservationStatusCode.PRELIMINARY,
                "CASE",
                "urn:co:notas",
                "Nota clínica",
                null,
                null,
                "Paciente refiere mejoría",
                OffsetDateTime.of(2025, 1, 1, 9, 55, 0, 0, ZoneOffset.UTC));

        Observation observation = mapper.toFhir(source);

        assertThat(observation.hasEncounter()).isFalse();
        assertThat(((StringType) observation.getValue()).getValue()).isEqualTo("Paciente refiere mejoría");
        assertThat(observation.hasValueQuantity()).isFalse();
    }

    @Test
    void isDeterministic() {
        String first = JSON_PARSER.encodeResourceToString(mapper.toFhir(quantityObservation()));
        String second = JSON_PARSER.encodeResourceToString(mapper.toFhir(quantityObservation()));

        assertThat(first).isEqualTo(second);
    }

    private static SnapshotObservation quantityObservation() {
        return new SnapshotObservation(
                OBSERVATION_ID,
                PATIENT_ID,
                ENCOUNTER_ID,
                ObservationStatusCode.FINAL,
                "8867-4",
                "http://loinc.org",
                "Frecuencia cardiaca",
                new BigDecimal("78"),
                "beats/min",
                null,
                OffsetDateTime.of(2025, 1, 1, 9, 55, 0, 0, ZoneOffset.UTC));
    }
}
