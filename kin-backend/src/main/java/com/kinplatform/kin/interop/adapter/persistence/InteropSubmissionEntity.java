package com.kinplatform.kin.interop.adapter.persistence;

import com.kinplatform.kin.interop.domain.SubmissionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Registro auditable de una radicación al IHCE (tabla
 * {@code interop_submissions}).
 *
 * <p>Guarda el desenlace de negocio (VIDA o rechazo) y los metadatos de
 * trazabilidad. Nunca persiste el Bundle ni tokens: solo el resultado y el
 * mensaje saneado del rechazo.</p>
 */
@Entity
@Table(
        name = "interop_submissions",
        indexes = {
            @Index(name = "idx_interop_submissions_patient", columnList = "patient_id, created_at"),
            @Index(name = "idx_interop_submissions_correlation", columnList = "correlation_id"),
            @Index(name = "idx_interop_submissions_status", columnList = "status")
        })
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InteropSubmissionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "correlation_id", nullable = false, length = 100)
    private String correlationId;

    @Column(name = "patient_id")
    private UUID patientId;

    @Column(name = "encounter_id")
    private UUID encounterId;

    @Column(name = "event_type", length = 50)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SubmissionStatus status;

    @Column(name = "numero_vida", length = 64)
    private String numeroVida;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "message", length = 500)
    private String message;

    @Column(name = "observation_count", nullable = false)
    private int observationCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}
