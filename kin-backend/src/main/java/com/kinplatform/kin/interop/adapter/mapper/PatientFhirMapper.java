package com.kinplatform.kin.interop.adapter.mapper;

import com.kinplatform.kin.interop.domain.snapshot.AdministrativeGender;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotPatient;
import com.kinplatform.kin.interop.port.FhirMapper;
import org.hl7.fhir.r4.model.Address;
import org.hl7.fhir.r4.model.ContactPoint;
import org.hl7.fhir.r4.model.DateType;
import org.hl7.fhir.r4.model.Enumerations;
import org.hl7.fhir.r4.model.HumanName;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Patient;
import org.springframework.stereotype.Component;

/**
 * Mapea {@link SnapshotPatient} a un {@link Patient} FHIR R4.
 *
 * <p>Puro y determinista: no usa la hora del sistema y omite los campos
 * opcionales ausentes en lugar de emitir valores vacíos.</p>
 */
@Component
public class PatientFhirMapper implements FhirMapper<SnapshotPatient, Patient> {

    @Override
    public Patient toFhir(SnapshotPatient source) {
        Patient patient = new Patient();
        if (source.id() != null) {
            patient.setId(source.id().toString());
        }

        addIdentifier(patient, source);
        addName(patient, source);

        if (source.gender() != null) {
            patient.setGender(toFhirGender(source.gender()));
        }

        if (source.birthDate() != null) {
            patient.setBirthDateElement(new DateType(source.birthDate().toString()));
        }

        if (hasText(source.phone())) {
            patient.addTelecom(new ContactPoint()
                    .setSystem(ContactPoint.ContactPointSystem.PHONE)
                    .setValue(source.phone()));
        }

        if (hasAddress(source)) {
            patient.addAddress(toAddress(source));
        }

        return patient;
    }

    private static void addIdentifier(Patient patient, SnapshotPatient source) {
        if (!hasText(source.identifierValue())) {
            return;
        }
        Identifier identifier = new Identifier().setValue(source.identifierValue());
        if (hasText(source.identifierSystem())) {
            identifier.setSystem(source.identifierSystem());
        }
        patient.addIdentifier(identifier);
    }

    private static void addName(Patient patient, SnapshotPatient source) {
        if (!hasText(source.familyName()) && !hasText(source.givenName())) {
            return;
        }
        HumanName name = new HumanName();
        if (hasText(source.familyName())) {
            name.setFamily(source.familyName());
        }
        if (hasText(source.givenName())) {
            name.addGiven(source.givenName());
        }
        patient.addName(name);
    }

    private static Address toAddress(SnapshotPatient source) {
        Address address = new Address();
        if (hasText(source.addressLine())) {
            address.addLine(source.addressLine());
        }
        if (hasText(source.city())) {
            address.setCity(source.city());
        }
        if (hasText(source.country())) {
            address.setCountry(source.country());
        }
        return address;
    }

    private static boolean hasAddress(SnapshotPatient source) {
        return hasText(source.addressLine()) || hasText(source.city()) || hasText(source.country());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static Enumerations.AdministrativeGender toFhirGender(AdministrativeGender gender) {
        return switch (gender) {
            case MALE -> Enumerations.AdministrativeGender.MALE;
            case FEMALE -> Enumerations.AdministrativeGender.FEMALE;
            case OTHER -> Enumerations.AdministrativeGender.OTHER;
            case UNKNOWN -> Enumerations.AdministrativeGender.UNKNOWN;
        };
    }
}
