package com.kinplatform.kin.interop.adapter.inbound;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.kin.health.hce.entity.Encounter;
import com.kinplatform.kin.health.hce.entity.Encounter.EncounterStatus;
import com.kinplatform.kin.health.hce.entity.Encounter.EncounterType;
import com.kinplatform.kin.health.hce.entity.PatientIdentification;
import com.kinplatform.kin.health.hce.repository.EncounterRepository;
import com.kinplatform.kin.health.hce.repository.PatientIdentificationRepository;
import com.kinplatform.kin.health.triage.adapter.TriageConsultationEntity;
import com.kinplatform.kin.health.triage.adapter.TriageConsultationJpaRepository;
import com.kinplatform.kin.health.triage.domain.TriageConditionResult;
import com.kinplatform.kin.interop.domain.snapshot.AdministrativeGender;
import com.kinplatform.kin.interop.domain.snapshot.ClinicalRecordSnapshot;
import com.kinplatform.kin.interop.domain.snapshot.EncounterStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.ObservationStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotEncounter;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotObservation;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotPatient;
import com.kinplatform.kin.interop.port.ClinicalSnapshotPort;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptador de entrada (ACL) que proyecta datos de {@code kin.health} a la
 * instantánea clínica agnóstica {@link ClinicalRecordSnapshot}.
 *
 * <p>Resuelve el usuario/paciente, su identificación colombiana, el último
 * encuentro y el último triaje persistido. El triaje se traduce a
 * observaciones FHIR-agnósticas (una por condición detectada, con probabilidad
 * y recomendación). No expone entidades JPA al núcleo de interoperabilidad y
 * nunca registra datos clínicos en logs.</p>
 */
@Component
@ConditionalOnProperty(prefix = "kin.interop", name = "enabled", havingValue = "true", matchIfMissing = true)
public class HealthClinicalSnapshotAdapter implements ClinicalSnapshotPort {

    private static final Logger log = LoggerFactory.getLogger(HealthClinicalSnapshotAdapter.class);

    private static final String DOCUMENT_IDENTIFIER_SYSTEM = "https://www.minsalud.gov.co/Identificacion";
    private static final String LOCAL_PATIENT_IDENTIFIER_SYSTEM = "urn:kin:patient:id";
    private static final String TRIAGE_CODE_SYSTEM = "urn:kin:triage:condition";
    private static final String TRIAGE_CODE = "TRIAGE";
    private static final String PROBABILITY_UNIT = "probability";

    private static final TypeReference<List<TriageConditionResult>> TRIAGE_RESULTS_TYPE = new TypeReference<>() {};

    private final UserRepository userRepository;
    private final PatientIdentificationRepository patientIdentificationRepository;
    private final EncounterRepository encounterRepository;
    private final TriageConsultationJpaRepository triageConsultationRepository;
    private final ObjectMapper objectMapper;

    public HealthClinicalSnapshotAdapter(
            UserRepository userRepository,
            PatientIdentificationRepository patientIdentificationRepository,
            EncounterRepository encounterRepository,
            TriageConsultationJpaRepository triageConsultationRepository,
            ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.patientIdentificationRepository = patientIdentificationRepository;
        this.encounterRepository = encounterRepository;
        this.triageConsultationRepository = triageConsultationRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ClinicalRecordSnapshot> loadByPatient(UUID patientId) {
        if (patientId == null) {
            return Optional.empty();
        }
        Optional<User> user = userRepository.findById(patientId);
        if (user.isEmpty()) {
            return Optional.empty();
        }

        PatientIdentification identification =
                patientIdentificationRepository.findByUserId(patientId).orElse(null);
        Encounter encounter = latestEncounter(patientId);
        List<SnapshotObservation> observations = latestTriageObservations(patientId, encounter);

        SnapshotPatient patient = toSnapshotPatient(user.get(), identification);
        SnapshotEncounter snapshotEncounter = toSnapshotEncounter(encounter);
        return Optional.of(new ClinicalRecordSnapshot(patient, snapshotEncounter, observations));
    }

    private Encounter latestEncounter(UUID patientId) {
        return encounterRepository.findByPatientIdOrderByStartedAtDesc(patientId, PageRequest.of(0, 1)).stream()
                .findFirst()
                .orElse(null);
    }

    private List<SnapshotObservation> latestTriageObservations(UUID patientId, Encounter encounter) {
        Optional<TriageConsultationEntity> latest =
                triageConsultationRepository.findFirstByUserIdOrderByCreatedAtDesc(patientId);
        if (latest.isEmpty()) {
            return List.of();
        }

        TriageConsultationEntity consultation = latest.get();
        List<TriageConditionResult> results = parseResults(consultation.getResults());
        if (results.isEmpty()) {
            return List.of();
        }

        UUID encounterId = encounter == null ? null : encounter.getId();
        List<SnapshotObservation> observations = new ArrayList<>(results.size());
        for (TriageConditionResult result : results) {
            observations.add(new SnapshotObservation(
                    result.conditionId(),
                    patientId,
                    encounterId,
                    ObservationStatusCode.FINAL,
                    result.conditionId() == null
                            ? TRIAGE_CODE
                            : result.conditionId().toString(),
                    TRIAGE_CODE_SYSTEM,
                    result.name(),
                    BigDecimal.valueOf(result.probability()),
                    PROBABILITY_UNIT,
                    result.recommendation(),
                    consultation.getCreatedAt()));
        }
        return observations;
    }

    private List<TriageConditionResult> parseResults(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<TriageConditionResult> results = objectMapper.readValue(json, TRIAGE_RESULTS_TYPE);
            return results == null ? List.of() : results;
        } catch (JsonProcessingException e) {
            log.warn("HealthClinicalSnapshotAdapter: no se pudo deserializar el resultado de triaje");
            return List.of();
        }
    }

    private static SnapshotPatient toSnapshotPatient(User user, PatientIdentification identification) {
        String identifierValue = identification == null || identification.getDocumentNumber() == null
                ? user.getId().toString()
                : identification.getDocumentNumber();
        String identifierSystem = identification == null ? LOCAL_PATIENT_IDENTIFIER_SYSTEM : DOCUMENT_IDENTIFIER_SYSTEM;

        String fullName = trimToNull(user.getFullName());
        String givenName = fullName;
        String familyName = null;
        if (fullName != null) {
            int separator = fullName.indexOf(' ');
            if (separator > 0) {
                givenName = fullName.substring(0, separator);
                familyName = trimToNull(fullName.substring(separator + 1));
            }
        }

        return new SnapshotPatient(
                user.getId(),
                identifierValue,
                identifierSystem,
                familyName,
                givenName,
                user.getDateOfBirth(),
                toGender(user.getSex()),
                user.getPhone(),
                identification == null ? null : identification.getAddress(),
                identification == null ? null : identification.getCityCode(),
                user.getCountry());
    }

    private static SnapshotEncounter toSnapshotEncounter(Encounter encounter) {
        if (encounter == null) {
            return null;
        }
        return new SnapshotEncounter(
                encounter.getId(),
                encounter.getPatientId(),
                toEncounterStatus(encounter.getStatus()),
                toClassCode(encounter.getEncounterType()),
                toOffsetDateTime(encounter.getStartedAt()),
                toOffsetDateTime(encounter.getClosedAt()),
                null,
                encounter.getChiefComplaint());
    }

    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    private static AdministrativeGender toGender(String sex) {
        if (sex == null || sex.isBlank()) {
            return AdministrativeGender.UNKNOWN;
        }
        String normalized = sex.trim().toUpperCase(Locale.ROOT);
        if (normalized.contains("MUJER") || normalized.contains("FEMEN") || normalized.startsWith("F")) {
            return AdministrativeGender.FEMALE;
        }
        if (normalized.contains("MASCUL") || normalized.contains("HOMBRE") || normalized.startsWith("M")) {
            return AdministrativeGender.MALE;
        }
        if (normalized.contains("OTRO") || normalized.startsWith("O")) {
            return AdministrativeGender.OTHER;
        }
        return AdministrativeGender.UNKNOWN;
    }

    private static EncounterStatusCode toEncounterStatus(EncounterStatus status) {
        if (status == null) {
            return EncounterStatusCode.UNKNOWN;
        }
        return switch (status) {
            case SCHEDULED -> EncounterStatusCode.PLANNED;
            case IN_PROGRESS -> EncounterStatusCode.IN_PROGRESS;
            case ON_HOLD -> EncounterStatusCode.ONLEAVE;
            case COMPLETED -> EncounterStatusCode.FINISHED;
            case CANCELLED -> EncounterStatusCode.CANCELLED;
            case NO_SHOW -> EncounterStatusCode.UNKNOWN;
        };
    }

    private static String toClassCode(EncounterType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case OUTPATIENT -> "AMB";
            case INPATIENT -> "IMP";
            case EMERGENCY -> "EMER";
            case TELEMEDICINE -> "VR";
            case HOME_CARE -> "HH";
            case DAY_SURGERY -> "AMB";
        };
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
