package com.kinplatform.common.medicaladmin;

import com.kinplatform.common.dto.PageResponse;
import com.kinplatform.common.user.PhysicianVerificationStatus;
import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.common.user.UserRole;
import com.kinplatform.kin.health.telemedicine.port.AppointmentRepository;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lógica del panel de administración de la vertical médica (Medical Platform
 * Admin). Todas las consultas se limitan a personas con capacidad de salud,
 * evitando mezclar datos con la vertical Empresas (ADR-042).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MedicalAdminService {

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;

    /** Tarjetas de resumen del dashboard. */
    public MedicalMetricsResponse summary() {
        long totalPatients = userRepository.countMedicalPatients(UserRole.PATIENT);
        long totalPhysicians = userRepository.countMedicalPhysicians(
                PhysicianVerificationStatus.APPROVED, UserRole.PHYSICIAN);
        long activeAppointments = appointmentRepository.countActive();
        long pendingVerifications = userRepository.countByPhysicianVerificationStatus(
                PhysicianVerificationStatus.PENDING);
        return new MedicalMetricsResponse(
                totalPatients, totalPhysicians, activeAppointments, pendingVerifications);
    }

    /**
     * Lista paginada de personas de la vertical médica.
     *
     * @param role               filtro opcional por rol persona.
     * @param verificationStatus filtro opcional por estado de verificación profesional.
     * @param capability         filtro opcional por capacidad: {@code PATIENT} o {@code PHYSICIAN}.
     * @param q                  texto libre (nombre o email).
     */
    public PageResponse<MedicalUserResponse> users(
            UserRole role,
            PhysicianVerificationStatus verificationStatus,
            String capability,
            String q,
            Pageable pageable) {
        String normalizedCapability = normalizeCapability(capability);
        String normalizedQuery = normalizeQuery(q);
        Page<User> page = userRepository.searchMedicalUsers(
                UserRole.PATIENT,
                UserRole.PHYSICIAN,
                PhysicianVerificationStatus.APPROVED,
                role,
                verificationStatus,
                normalizedCapability,
                normalizedQuery,
                pageable);
        return PageResponse.from(page.map(MedicalUserResponse::from));
    }

    private String normalizeCapability(String capability) {
        if (capability == null || capability.isBlank()) {
            return null;
        }
        String value = capability.trim().toUpperCase(Locale.ROOT);
        if (!value.equals("PATIENT") && !value.equals("PHYSICIAN")) {
            throw new IllegalArgumentException("Capacidad inválida: usa PATIENT o PHYSICIAN");
        }
        return value;
    }

    private String normalizeQuery(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        return "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
    }
}
