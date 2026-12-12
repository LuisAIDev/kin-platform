package com.kinplatform.common.medicaladmin;

import com.kinplatform.common.security.PatientAccess;
import com.kinplatform.common.security.PhysicianAccess;
import com.kinplatform.common.user.User;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Persona de la vertical médica expuesta en el panel de administración.
 *
 * <p>Incluye el rol "persona" y las CAPACIDADES derivadas (paciente/médico),
 * porque una misma cuenta puede tener ambas (ADR-039/040).</p>
 */
public record MedicalUserResponse(
        UUID id,
        String email,
        String fullName,
        String role,
        String licenseNumber,
        String specialty,
        String country,
        String verificationStatus,
        boolean emailVerified,
        boolean active,
        boolean patientCapability,
        boolean physicianCapability,
        OffsetDateTime createdAt) {

    public static MedicalUserResponse from(User user) {
        return new MedicalUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole() == null ? null : user.getRole().name(),
                user.getLicenseNumber(),
                user.getSpecialty(),
                user.getCountry(),
                user.getPhysicianVerificationStatus() == null
                        ? null
                        : user.getPhysicianVerificationStatus().name(),
                Boolean.TRUE.equals(user.getEmailVerified()),
                Boolean.TRUE.equals(user.getIsActive()),
                PatientAccess.isPatient(user),
                PhysicianAccess.isPhysician(user),
                user.getCreatedAt());
    }
}
