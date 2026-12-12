package com.kinplatform.common.user;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Indica si ya existe al menos un usuario con el rol indicado (bootstrap on-premise). */
    boolean existsByRole(UserRole role);

    /** Médicos con un estado de verificación concreto (p. ej. PENDING para el panel de ADMIN). */
    List<User> findByRoleAndPhysicianVerificationStatus(UserRole role, PhysicianVerificationStatus verificationStatus);

    /**
     * Usuarios con una solicitud profesional en el estado indicado,
     * INDEPENDIENTEMENTE de su persona/rol ({@code users.role}). Permite al
     * panel de ADMIN revisar solicitudes de capacidad PHYSICIAN presentadas
     * por cuentas existentes (FREE/PREMIUM/PATIENT/…) sin exigir
     * {@code role=PHYSICIAN} (Alternativa B: la capacidad se desacopla del rol).
     */
    List<User> findByPhysicianVerificationStatus(PhysicianVerificationStatus verificationStatus);

    /**
     * Solicitudes profesionales en el estado indicado que pertenecen a la
     * vertical médica. Se considera "vertical médica" a cualquier persona con
     * capacidad de paciente o médico (role PATIENT/PHYSICIAN, consentimiento de
     * datos de salud o un estado de verificación profesional no nulo). Esto
     * incluye a usuarios FREE/PREMIUM que solicitaron capacidad profesional
     * (ADR-039) y excluye a personas puramente empresariales.
     */
    @Query(
            "SELECT u FROM User u WHERE u.physicianVerificationStatus = :status "
                    + "AND (u.role = :patientRole OR u.role = :physicianRole "
                    + "OR u.healthDataConsent = true OR u.physicianVerificationStatus IS NOT NULL) "
                    + "ORDER BY u.createdAt ASC")
    List<User> findMedicalByPhysicianVerificationStatus(
            @Param("status") PhysicianVerificationStatus status,
            @Param("patientRole") UserRole patientRole,
            @Param("physicianRole") UserRole physicianRole);

    /** Pacientes de la vertical médica (PatientAccess: role PATIENT o consentimiento de salud). */
    @Query("SELECT count(u) FROM User u WHERE u.role = :patientRole OR u.healthDataConsent = true")
    long countMedicalPatients(@Param("patientRole") UserRole patientRole);

    /**
     * Médicos de la vertical médica (PhysicianAccess): APPROVED para cualquier
     * persona, o rol PHYSICIAN legacy con estado nulo (provisionado/aprobado).
     */
    @Query(
            "SELECT count(u) FROM User u WHERE u.physicianVerificationStatus = :approved "
                    + "OR (u.role = :physicianRole AND u.physicianVerificationStatus IS NULL)")
    long countMedicalPhysicians(
            @Param("approved") PhysicianVerificationStatus approved,
            @Param("physicianRole") UserRole physicianRole);

    /** Conteo de solicitudes en un estado de verificación (p. ej. PENDING). */
    long countByPhysicianVerificationStatus(PhysicianVerificationStatus verificationStatus);

    /**
     * Búsqueda paginada de personas de la vertical médica con filtros opcionales
     * por rol, estado de verificación, capacidad y texto (nombre/email).
     */
    @Query(
            value =
                    "SELECT u FROM User u WHERE "
                            + "(u.role = :patientRole OR u.role = :physicianRole "
                            + "OR u.healthDataConsent = true OR u.physicianVerificationStatus IS NOT NULL) "
                            + "AND (:role IS NULL OR u.role = :role) "
                            + "AND (:verificationStatus IS NULL OR u.physicianVerificationStatus = :verificationStatus) "
                            + "AND (:capability IS NULL "
                            + "     OR (:capability = 'PATIENT' AND (u.role = :patientRole OR u.healthDataConsent = true)) "
                            + "     OR (:capability = 'PHYSICIAN' AND (u.physicianVerificationStatus = :approved "
                            + "          OR (u.role = :physicianRole AND u.physicianVerificationStatus IS NULL)))) "
                            + "AND (:q IS NULL OR LOWER(u.fullName) LIKE :q OR LOWER(u.email) LIKE :q) "
                            + "ORDER BY u.createdAt DESC",
            countQuery =
                    "SELECT count(u) FROM User u WHERE "
                            + "(u.role = :patientRole OR u.role = :physicianRole "
                            + "OR u.healthDataConsent = true OR u.physicianVerificationStatus IS NOT NULL) "
                            + "AND (:role IS NULL OR u.role = :role) "
                            + "AND (:verificationStatus IS NULL OR u.physicianVerificationStatus = :verificationStatus) "
                            + "AND (:capability IS NULL "
                            + "     OR (:capability = 'PATIENT' AND (u.role = :patientRole OR u.healthDataConsent = true)) "
                            + "     OR (:capability = 'PHYSICIAN' AND (u.physicianVerificationStatus = :approved "
                            + "          OR (u.role = :physicianRole AND u.physicianVerificationStatus IS NULL)))) "
                            + "AND (:q IS NULL OR LOWER(u.fullName) LIKE :q OR LOWER(u.email) LIKE :q)")
    Page<User> searchMedicalUsers(
            @Param("patientRole") UserRole patientRole,
            @Param("physicianRole") UserRole physicianRole,
            @Param("approved") PhysicianVerificationStatus approved,
            @Param("role") UserRole role,
            @Param("verificationStatus") PhysicianVerificationStatus verificationStatus,
            @Param("capability") String capability,
            @Param("q") String q,
            Pageable pageable);

    /**
     * Incremento ATÓMICO y CONDICIONAL del contador persistente de proyectos
     * completados. Solo incrementa si el usuario no supera el límite
     * ({@code limit} {@code null} = ilimitado). Nunca se decrementa al
     * eliminar proyectos (evita el abuso crear→completar→eliminar→crear).
     *
     * @return número de filas actualizadas (1 = cupo consumido, 0 = límite).
     */
    @Modifying(clearAutomatically = true)
    @Query(
            value = "UPDATE users SET completed_projects = completed_projects + 1, "
                    + "updated_at = now() WHERE id = :userId "
                    + "AND (:limit IS NULL OR completed_projects < :limit)",
            nativeQuery = true)
    int tryIncrementCompletedProjects(@Param("userId") UUID userId, @Param("limit") Integer limit);

    /**
     * Rollover mensual: si el período almacenado no es el vigente, reinicia el
     * contador. Idempotente y atómico (solo actualiza cuando corresponde).
     *
     * @return número de filas actualizadas (1 si hubo rollover, 0 si no).
     */
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query(
            value = "UPDATE users SET completed_projects = 0, "
                    + "completed_projects_period_start = :periodStart, updated_at = now() "
                    + "WHERE id = :userId AND "
                    + "(completed_projects_period_start IS NULL OR completed_projects_period_start <> :periodStart)",
            nativeQuery = true)
    int rolloverCompletedProjects(@Param("userId") UUID userId, @Param("periodStart") OffsetDateTime periodStart);
}
