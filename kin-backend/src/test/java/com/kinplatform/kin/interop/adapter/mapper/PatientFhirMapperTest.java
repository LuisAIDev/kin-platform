package com.kinplatform.kin.interop.adapter.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.IParser;
import com.kinplatform.kin.interop.domain.snapshot.AdministrativeGender;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotPatient;
import java.time.LocalDate;
import java.util.UUID;
import org.hl7.fhir.r4.model.ContactPoint;
import org.hl7.fhir.r4.model.Enumerations;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.StringType;
import org.junit.jupiter.api.Test;

class PatientFhirMapperTest {

    private static final UUID PATIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final FhirContext FHIR_CONTEXT = FhirContext.forR4();
    private static final IParser JSON_PARSER = FHIR_CONTEXT.newJsonParser();

    private final PatientFhirMapper mapper = new PatientFhirMapper();

    @Test
    void mapsCoreDemographics() {
        Patient patient = mapper.toFhir(fullPatient());

        assertThat(patient.getId()).isEqualTo(PATIENT_ID.toString());
        assertThat(patient.getIdentifier()).hasSize(1);
        assertThat(patient.getIdentifierFirstRep().getSystem()).isEqualTo("urn:co:cc");
        assertThat(patient.getIdentifierFirstRep().getValue()).isEqualTo("1020304050");
        assertThat(patient.getNameFirstRep().getFamily()).isEqualTo("Pérez");
        assertThat(patient.getNameFirstRep().getGiven())
                .extracting(StringType::getValue)
                .containsExactly("Ana");
        assertThat(patient.getGender()).isEqualTo(Enumerations.AdministrativeGender.FEMALE);
        assertThat(patient.getTelecomFirstRep().getSystem()).isEqualTo(ContactPoint.ContactPointSystem.PHONE);
        assertThat(patient.getTelecomFirstRep().getValue()).isEqualTo("+573001112233");
        assertThat(patient.getAddressFirstRep().getCity()).isEqualTo("Bogotá");
        assertThat(patient.getAddressFirstRep().getLine())
                .extracting(StringType::getValue)
                .containsExactly("Calle 123 #45-67");
    }

    @Test
    void serializesBirthDateAsIsoDate() {
        Patient patient = mapper.toFhir(fullPatient());

        assertThat(JSON_PARSER.encodeResourceToString(patient)).contains("\"birthDate\":\"1990-05-17\"");
    }

    @Test
    void omitsAbsentOptionalFields() {
        SnapshotPatient minimal =
                new SnapshotPatient(PATIENT_ID, null, null, "Pérez", null, null, null, null, null, null, null);

        Patient patient = mapper.toFhir(minimal);

        assertThat(patient.hasIdentifier()).isFalse();
        assertThat(patient.hasTelecom()).isFalse();
        assertThat(patient.hasAddress()).isFalse();
        assertThat(patient.hasGender()).isFalse();
        assertThat(patient.hasBirthDate()).isFalse();
    }

    @Test
    void isDeterministic() {
        String first = JSON_PARSER.encodeResourceToString(mapper.toFhir(fullPatient()));
        String second = JSON_PARSER.encodeResourceToString(mapper.toFhir(fullPatient()));

        assertThat(first).isEqualTo(second);
    }

    private static SnapshotPatient fullPatient() {
        return new SnapshotPatient(
                PATIENT_ID,
                "1020304050",
                "urn:co:cc",
                "Pérez",
                "Ana",
                LocalDate.of(1990, 5, 17),
                AdministrativeGender.FEMALE,
                "+573001112233",
                "Calle 123 #45-67",
                "Bogotá",
                "CO");
    }
}
