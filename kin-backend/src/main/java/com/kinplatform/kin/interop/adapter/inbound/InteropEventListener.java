package com.kinplatform.kin.interop.adapter.inbound;

import com.kinplatform.common.event.DomainEventBus;
import com.kinplatform.kin.health.scheduling.event.AppointmentConfirmedEvent;
import com.kinplatform.kin.health.triage.event.TriagePerformedEvent;
import com.kinplatform.kin.interop.application.RdaSubmissionService;
import com.kinplatform.kin.interop.domain.snapshot.ClinicalRecordSnapshot;
import com.kinplatform.kin.interop.port.ClinicalSnapshotPort;
import jakarta.annotation.PostConstruct;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

/**
 * Escucha eventos clínicos y dispara la radicación automática al IHCE de forma
 * asíncrona.
 *
 * <p>Se suscribe al {@link DomainEventBus} para {@link TriagePerformedEvent} y
 * {@link AppointmentConfirmedEvent}. Los eventos ya llegan de forma asíncrona
 * respecto a la API (publicados en el outbox transaccional y entregados por el
 * {@code OutboxRelay}); este listener además los procesa en un executor
 * dedicado para no bloquear el hilo del relé mientras se llama al IHCE.</p>
 *
 * <p>Solo se activa cuando el transporte IHCE está habilitado
 * ({@code kin.interop.ihce.enabled=true}), de modo que en tests y entornos
 * locales sin credenciales no se realizan envíos ni escrituras derivadas.</p>
 */
@Component
@ConditionalOnProperty(prefix = "kin.interop.ihce", name = "enabled", havingValue = "true")
public class InteropEventListener {

    private static final Logger log = LoggerFactory.getLogger(InteropEventListener.class);

    private static final String TRIAGE_EVENT_TYPE = "triage_performed";
    private static final String APPOINTMENT_EVENT_TYPE = "appointment_confirmed";

    private final DomainEventBus eventBus;
    private final ClinicalSnapshotPort snapshotPort;
    private final RdaSubmissionService submissionService;
    private final TaskExecutor taskExecutor;

    public InteropEventListener(
            DomainEventBus eventBus,
            ClinicalSnapshotPort snapshotPort,
            RdaSubmissionService submissionService,
            @Qualifier("interopTaskExecutor") TaskExecutor taskExecutor) {
        this.eventBus = eventBus;
        this.snapshotPort = snapshotPort;
        this.submissionService = submissionService;
        this.taskExecutor = taskExecutor;
    }

    @PostConstruct
    public void register() {
        eventBus.subscribe(TriagePerformedEvent.class, this::onTriagePerformed);
        eventBus.subscribe(AppointmentConfirmedEvent.class, this::onAppointmentConfirmed);
        log.info("InteropEventListener registrado en el bus de eventos");
    }

    void onTriagePerformed(TriagePerformedEvent event) {
        if (event == null || event.userId() == null) {
            return;
        }
        submitAsync(event.userId(), TRIAGE_EVENT_TYPE, "triage:" + event.projectId() + ":" + event.userId());
    }

    void onAppointmentConfirmed(AppointmentConfirmedEvent event) {
        if (event == null || event.patientId() == null) {
            return;
        }
        submitAsync(event.patientId(), APPOINTMENT_EVENT_TYPE, "appointment:" + event.appointmentId());
    }

    private void submitAsync(UUID patientId, String eventType, String correlationId) {
        try {
            taskExecutor.execute(() -> process(patientId, eventType, correlationId));
        } catch (RuntimeException e) {
            log.error(
                    "InteropEventListener: no se pudo encolar la radicación correlationId={} tipo={}",
                    correlationId,
                    eventType);
        }
    }

    private void process(UUID patientId, String eventType, String correlationId) {
        try {
            Optional<ClinicalRecordSnapshot> snapshot = snapshotPort.loadByPatient(patientId);
            if (snapshot.isEmpty()) {
                log.debug(
                        "InteropEventListener: sin instantánea clínica correlationId={} tipo={}",
                        correlationId,
                        eventType);
                return;
            }
            submissionService.submit(snapshot.get(), correlationId, eventType);
        } catch (RuntimeException e) {
            log.error(
                    "InteropEventListener: fallo al radicar correlationId={} tipo={} error={}",
                    correlationId,
                    eventType,
                    e.getClass().getSimpleName());
        }
    }
}
