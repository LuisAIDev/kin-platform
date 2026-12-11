package com.kinplatform.kin.interop.adapter.mapper;

import com.kinplatform.kin.interop.domain.snapshot.ObservationStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotObservation;
import com.kinplatform.kin.interop.port.FhirMapper;
import java.time.OffsetDateTime;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.DateTimeType;
import org.hl7.fhir.r4.model.Observation;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.StringType;
import org.springframework.stereotype.Component;

/**
 * Mapea {@link SnapshotObservation} a un {@link Observation} FHIR R4.
 *
 * <p>Valor como {@link Quantity} cuando hay cantidad y unidad; como texto cuando
 * solo hay descripción. Puro y determinista.</p>
 */
@Component
public class ObservationFhirMapper implements FhirMapper<SnapshotObservation, Observation> {

    @Override
    public Observation toFhir(SnapshotObservation source) {
        Observation observation = new Observation();
        if (source.id() != null) {
            observation.setId(source.id().toString());
        }

        if (source.status() != null) {
            observation.setStatus(toFhirStatus(source.status()));
        }

        observation.setCode(toCode(source));

        if (source.patientId() != null) {
            observation.setSubject(new Reference("Patient/" + source.patientId()));
        }

        if (source.encounterId() != null) {
            observation.setEncounter(new Reference("Encounter/" + source.encounterId()));
        }

        if (source.effectiveAt() != null) {
            observation.setEffective(toDateTime(source.effectiveAt()));
        }

        if (source.value() != null) {
            observation.setValue(toQuantity(source));
        } else if (hasText(source.valueText())) {
            observation.setValue(new StringType(source.valueText()));
        }

        return observation;
    }

    private static CodeableConcept toCode(SnapshotObservation source) {
        CodeableConcept concept = new CodeableConcept();
        if (hasText(source.code()) || hasText(source.codeSystem()) || hasText(source.codeDisplay())) {
            Coding coding = new Coding();
            if (hasText(source.codeSystem())) {
                coding.setSystem(source.codeSystem());
            }
            if (hasText(source.code())) {
                coding.setCode(source.code());
            }
            if (hasText(source.codeDisplay())) {
                coding.setDisplay(source.codeDisplay());
            }
            concept.addCoding(coding);
        }
        if (hasText(source.codeDisplay())) {
            concept.setText(source.codeDisplay());
        }
        return concept;
    }

    private static Quantity toQuantity(SnapshotObservation source) {
        Quantity quantity = new Quantity().setValue(source.value());
        if (hasText(source.unit())) {
            quantity.setUnit(source.unit());
            quantity.setCode(source.unit());
        }
        return quantity;
    }

    private static DateTimeType toDateTime(OffsetDateTime value) {
        return new DateTimeType(value.toInstant().toString());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static Observation.ObservationStatus toFhirStatus(ObservationStatusCode status) {
        return switch (status) {
            case REGISTERED -> Observation.ObservationStatus.REGISTERED;
            case PRELIMINARY -> Observation.ObservationStatus.PRELIMINARY;
            case FINAL -> Observation.ObservationStatus.FINAL;
            case AMENDED -> Observation.ObservationStatus.AMENDED;
            case CORRECTED -> Observation.ObservationStatus.CORRECTED;
            case CANCELLED -> Observation.ObservationStatus.CANCELLED;
            case ENTERED_IN_ERROR -> Observation.ObservationStatus.ENTEREDINERROR;
            case UNKNOWN -> Observation.ObservationStatus.UNKNOWN;
        };
    }
}
