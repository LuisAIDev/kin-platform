package com.kinplatform.kin.interop.application;

import com.kinplatform.kin.interop.adapter.persistence.InteropSubmissionEntity;
import com.kinplatform.kin.interop.adapter.persistence.InteropSubmissionRepository;
import com.kinplatform.kin.interop.domain.IhceSubmissionResult;
import com.kinplatform.kin.interop.domain.SubmissionStatus;
import com.kinplatform.kin.interop.domain.ValidationResult;
import com.kinplatform.kin.interop.domain.snapshot.ClinicalRecordSnapshot;
import com.kinplatform.kin.interop.port.FhirValidator;
import com.kinplatform.kin.interop.port.IhceClient;
import com.kinplatform.kin.interop.port.IhceTransportException;
import java.util.UUID;
import org.hl7.fhir.r4.model.Bundle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Orquestador de radicación RDA al IHCE.
 *
 * <p>Encadena la construcción del Bundle, la validación local, el envío por el
 * puerto {@link IhceClient} y la persistencia del desenlace en
 * {@code interop_submissions}. Un rechazo de negocio y un fallo de transporte se
 * registran como estados distintos ({@link SubmissionStatus#REJECTED} y
 * {@link SubmissionStatus#FAILED}) para permitir su seguimiento.</p>
 *
 * <p>Los logs solo incluyen el id de correlación, el estado y el código HTTP.
 * Nunca se registran el Bundle, las observaciones ni los tokens.</p>
 */
@Service
@ConditionalOnProperty(prefix = "kin.interop", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RdaSubmissionService {

    private static final Logger log = LoggerFactory.getLogger(RdaSubmissionService.class);

    private static final int MAX_MESSAGE_LENGTH = 500;

    private final RdaBundleBuilder bundleBuilder;
    private final FhirValidator fhirValidator;
    private final IhceClient ihceClient;
    private final InteropSubmissionRepository submissionRepository;

    public RdaSubmissionService(
            RdaBundleBuilder bundleBuilder,
            FhirValidator fhirValidator,
            IhceClient ihceClient,
            InteropSubmissionRepository submissionRepository) {
        this.bundleBuilder = bundleBuilder;
        this.fhirValidator = fhirValidator;
        this.ihceClient = ihceClient;
        this.submissionRepository = submissionRepository;
    }

    /**
     * Radica una instantánea clínica en el IHCE y persiste el resultado.
     *
     * @param snapshot      instantánea clínica a radicar
     * @param correlationId identificador de correlación; si falta se genera uno
     * @param eventType     evento de origen (p. ej. {@code triage_performed})
     * @return registro persistido con el desenlace de la radicación
     */
    public InteropSubmissionEntity submit(ClinicalRecordSnapshot snapshot, String correlationId, String eventType) {
        if (snapshot == null || snapshot.patient() == null) {
            throw new IllegalArgumentException("La instantánea clínica debe incluir un paciente");
        }

        String correlation = correlationId == null || correlationId.isBlank()
                ? UUID.randomUUID().toString()
                : correlationId.trim();
        UUID patientId = snapshot.patient().id();
        UUID encounterId =
                snapshot.encounter() == null ? null : snapshot.encounter().id();
        int observationCount = snapshot.observations().size();

        Bundle bundle = bundleBuilder.build(snapshot);
        ValidationResult validation = fhirValidator.validate(bundle);
        if (!validation.valid()) {
            log.warn(
                    "RDA: Bundle no válido, se omite el envío correlationId={} issues={}",
                    correlation,
                    validation.issues().size());
            return persist(
                    correlation,
                    patientId,
                    encounterId,
                    eventType,
                    SubmissionStatus.VALIDATION_FAILED,
                    null,
                    null,
                    String.join("; ", validation.issues()),
                    observationCount);
        }

        try {
            IhceSubmissionResult result = ihceClient.submit(bundle, correlation);
            if (result == null) {
                return persist(
                        correlation,
                        patientId,
                        encounterId,
                        eventType,
                        SubmissionStatus.FAILED,
                        null,
                        null,
                        "El cliente IHCE no devolvió resultado",
                        observationCount);
            }

            SubmissionStatus status = result.isAccepted() ? SubmissionStatus.ACCEPTED : SubmissionStatus.REJECTED;
            log.info(
                    "RDA: radicación completada correlationId={} status={} http={}",
                    correlation,
                    status,
                    result.httpStatus());
            return persist(
                    correlation,
                    patientId,
                    encounterId,
                    eventType,
                    status,
                    result.numeroVida(),
                    result.httpStatus(),
                    result.isAccepted() ? null : result.message(),
                    observationCount);
        } catch (IhceTransportException e) {
            log.warn(
                    "RDA: envío fallido correlationId={} tipo={}",
                    correlation,
                    e.getClass().getSimpleName());
            return persist(
                    correlation,
                    patientId,
                    encounterId,
                    eventType,
                    SubmissionStatus.FAILED,
                    null,
                    null,
                    e.getMessage(),
                    observationCount);
        }
    }

    private InteropSubmissionEntity persist(
            String correlationId,
            UUID patientId,
            UUID encounterId,
            String eventType,
            SubmissionStatus status,
            String numeroVida,
            Integer httpStatus,
            String message,
            int observationCount) {
        InteropSubmissionEntity entity = InteropSubmissionEntity.builder()
                .correlationId(correlationId)
                .patientId(patientId)
                .encounterId(encounterId)
                .eventType(eventType)
                .status(status)
                .numeroVida(numeroVida)
                .httpStatus(httpStatus)
                .message(truncate(message))
                .observationCount(observationCount)
                .build();
        return submissionRepository.save(entity);
    }

    private static String truncate(String message) {
        if (message == null) {
            return null;
        }
        String trimmed = message.trim();
        return trimmed.length() <= MAX_MESSAGE_LENGTH ? trimmed : trimmed.substring(0, MAX_MESSAGE_LENGTH);
    }
}
