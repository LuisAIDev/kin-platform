package com.kinplatform.common.medicaladmin;

/**
 * Métricas agregadas de la vertical médica para el panel de administración.
 *
 * @param totalPatients         personas con capacidad de paciente (role PATIENT o consentimiento de salud).
 * @param totalPhysicians       personas con capacidad de médico aprobada (PhysicianAccess).
 * @param activeAppointments    citas en estado PENDIENTE o CONFIRMADA.
 * @param pendingVerifications  solicitudes profesionales pendientes de revisión.
 */
public record MedicalMetricsResponse(
        long totalPatients,
        long totalPhysicians,
        long activeAppointments,
        long pendingVerifications) {}
