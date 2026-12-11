package com.kinplatform.kin.interop.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kinplatform.kin.interop.adapter.persistence.InteropSubmissionEntity;
import com.kinplatform.kin.interop.adapter.persistence.InteropSubmissionRepository;
import com.kinplatform.kin.interop.domain.IhceSubmissionResult;
import com.kinplatform.kin.interop.domain.SubmissionStatus;
import com.kinplatform.kin.interop.domain.ValidationResult;
import com.kinplatform.kin.interop.domain.snapshot.AdministrativeGender;
import com.kinplatform.kin.interop.domain.snapshot.ClinicalRecordSnapshot;
import com.kinplatform.kin.interop.domain.snapshot.EncounterStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.ObservationStatusCode;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotEncounter;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotObservation;
import com.kinplatform.kin.interop.domain.snapshot.SnapshotPatient;
import com.kinplatform.kin.interop.port.FhirValidator;
import com.kinplatform.kin.interop.port.IhceClient;
import com.kinplatform.kin.interop.port.IhceTransportException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.hl7.fhir.r4.model.Bundle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Tests del orquestador de radicación: verifican que el desenlace (acuse,
 * rechazo, fallo de transporte o rechazo de validación) se registre con el
 * estado correcto en la persistencia.
 */
@ExtendWith(MockitoExtension.class)
class RdaSubmissionServiceTest {

    private static final UUID PATIENT_ID = UUID.randomUUID();
    private static final UUID ENCOUNTER_ID = UUID.randomUUID();
    private static final OffsetDateTime EFFECTIVE_AT = OffsetDateTime.of(2026, 1, 1, 10, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private RdaBundleBuilder bundleBuilder;

    @Mock
    private FhirValidator fhirValidator;

    @Mock
    private IhceClient ihceClient;

    @Mock
    private InteropSubmissionRepository submissionRepository;

    private RdaSubmissionService service;
    private Bundle bundle;
    private ClinicalRecordSnapshot snapshot;

    @BeforeEach
    void setUp() {
        service = new RdaSubmissionService(bundleBuilder, fhirValidator, ihceClient, submissionRepository);
        bundle = new Bundle();
        snapshot = snapshot();
    }

    @Test
    void envioExitoso_guardaEstadoAcceptedConNumeroVida() {
        when(bundleBuilder.build(snapshot)).thenReturn(bundle);
        when(fhirValidator.validate(bundle)).thenReturn(ValidationResult.ok());
        when(ihceClient.submit(bundle, "corr-1")).thenReturn(IhceSubmissionResult.accepted("VIDA-123", 201, "corr-1"));
        when(submissionRepository.save(any(InteropSubmissionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InteropSubmissionEntity result = service.submit(snapshot, "corr-1", "triage_performed");

        assertThat(result.getStatus()).isEqualTo(SubmissionStatus.ACCEPTED);
        assertThat(result.getNumeroVida()).isEqualTo("VIDA-123");
        assertThat(result.getHttpStatus()).isEqualTo(201);
        assertThat(result.getPatientId()).isEqualTo(PATIENT_ID);
        assertThat(result.getEncounterId()).isEqualTo(ENCOUNTER_ID);
        assertThat(result.getEventType()).isEqualTo("triage_performed");
        assertThat(result.getObservationCount()).isEqualTo(1);

        ArgumentCaptor<InteropSubmissionEntity> captor = ArgumentCaptor.forClass(InteropSubmissionEntity.class);
        verify(submissionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(SubmissionStatus.ACCEPTED);
        assertThat(captor.getValue().getNumeroVida()).isEqualTo("VIDA-123");
    }

    @Test
    void rechazoDeNegocio_guardaEstadoRejectedConMensaje() {
        when(bundleBuilder.build(snapshot)).thenReturn(bundle);
        when(fhirValidator.validate(bundle)).thenReturn(ValidationResult.ok());
        when(ihceClient.submit(bundle, "corr-2"))
                .thenReturn(IhceSubmissionResult.rejected(422, "corr-2", "Paciente sin afiliación"));
        when(submissionRepository.save(any(InteropSubmissionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InteropSubmissionEntity result = service.submit(snapshot, "corr-2", "appointment_confirmed");

        assertThat(result.getStatus()).isEqualTo(SubmissionStatus.REJECTED);
        assertThat(result.getNumeroVida()).isNull();
        assertThat(result.getHttpStatus()).isEqualTo(422);
        assertThat(result.getMessage()).isEqualTo("Paciente sin afiliación");
    }

    @Test
    void falloDeTransporte_guardaEstadoFailedSinNumeroVida() {
        when(bundleBuilder.build(snapshot)).thenReturn(bundle);
        when(fhirValidator.validate(bundle)).thenReturn(ValidationResult.ok());
        when(ihceClient.submit(bundle, "corr-3")).thenThrow(new IhceTransportException("IHCE no disponible"));
        when(submissionRepository.save(any(InteropSubmissionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InteropSubmissionEntity result = service.submit(snapshot, "corr-3", "triage_performed");

        assertThat(result.getStatus()).isEqualTo(SubmissionStatus.FAILED);
        assertThat(result.getNumeroVida()).isNull();
        assertThat(result.getHttpStatus()).isNull();
        assertThat(result.getMessage()).isEqualTo("IHCE no disponible");

        ArgumentCaptor<InteropSubmissionEntity> captor = ArgumentCaptor.forClass(InteropSubmissionEntity.class);
        verify(submissionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(SubmissionStatus.FAILED);
    }

    @Test
    void validacionFallida_noEnviaYGuardaEstadoValidationFailed() {
        when(bundleBuilder.build(snapshot)).thenReturn(bundle);
        when(fhirValidator.validate(bundle)).thenReturn(ValidationResult.failed("El Bundle debe incluir Patient"));
        when(submissionRepository.save(any(InteropSubmissionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InteropSubmissionEntity result = service.submit(snapshot, "corr-4", "triage_performed");

        assertThat(result.getStatus()).isEqualTo(SubmissionStatus.VALIDATION_FAILED);
        assertThat(result.getNumeroVida()).isNull();
        assertThat(result.getMessage()).isEqualTo("El Bundle debe incluir Patient");
        verify(ihceClient, never()).submit(any(), any());
    }

    private static ClinicalRecordSnapshot snapshot() {
        SnapshotPatient patient = new SnapshotPatient(
                PATIENT_ID,
                "1020304050",
                "https://www.minsalud.gov.co/Identificacion",
                "Pérez",
                "Ana",
                LocalDate.of(1990, 5, 20),
                AdministrativeGender.FEMALE,
                "3001234567",
                "Calle 1 # 2-3",
                "11001",
                "CO");
        SnapshotEncounter encounter = new SnapshotEncounter(
                ENCOUNTER_ID,
                PATIENT_ID,
                EncounterStatusCode.FINISHED,
                "AMB",
                EFFECTIVE_AT.minusHours(1),
                EFFECTIVE_AT,
                null,
                "Control de seguimiento");
        SnapshotObservation observation = new SnapshotObservation(
                UUID.randomUUID(),
                PATIENT_ID,
                ENCOUNTER_ID,
                ObservationStatusCode.FINAL,
                "TRIAGE-1",
                "urn:kin:triage:condition",
                "Cefalea",
                new BigDecimal("0.82"),
                "probability",
                "Hidratación y analgesia",
                EFFECTIVE_AT);
        return new ClinicalRecordSnapshot(patient, encounter, List.of(observation));
    }
}
