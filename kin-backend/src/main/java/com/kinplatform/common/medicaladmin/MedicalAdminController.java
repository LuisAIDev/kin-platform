package com.kinplatform.common.medicaladmin;

import com.kinplatform.common.dto.PageResponse;
import com.kinplatform.common.user.AdminUserService;
import com.kinplatform.common.user.PendingPhysicianResponse;
import com.kinplatform.common.user.PhysicianVerificationStatus;
import com.kinplatform.common.user.UserRole;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Panel de administración de la vertical médica (Medical Platform Admin).
 *
 * <p>Superficie dedicada (no comparte namespace con Empresas). En la Fase 1 el
 * acceso se concede al rol global {@code ADMIN}; la Fase 2 introducirá la
 * capacidad derivada {@code MEDICAL_ADMIN} sin cambiar estos contratos.</p>
 *
 * <ul>
 *   <li>{@code GET  /medical-admin/metrics/summary} - tarjetas de resumen.</li>
 *   <li>{@code GET  /medical-admin/users} - usuarios de la vertical médica.</li>
 *   <li>{@code GET  /medical-admin/physicians/pending} - solicitudes pendientes.</li>
 *   <li>{@code POST /medical-admin/physicians/{id}/approve} - aprobar.</li>
 *   <li>{@code POST /medical-admin/physicians/{id}/reject} - rechazar.</li>
 * </ul>
 */
@RestController
@RequestMapping("/medical-admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICAL_ADMIN')")
public class MedicalAdminController {

    private final MedicalAdminService medicalAdminService;
    private final AdminUserService adminUserService;

    @GetMapping("/metrics/summary")
    public ResponseEntity<MedicalMetricsResponse> summary() {
        return ResponseEntity.ok(medicalAdminService.summary());
    }

    @GetMapping("/users")
    public ResponseEntity<PageResponse<MedicalUserResponse>> users(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) PhysicianVerificationStatus status,
            @RequestParam(required = false) String capability,
            @RequestParam(required = false) String q,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(medicalAdminService.users(role, status, capability, q, pageable));
    }

    @GetMapping("/physicians/pending")
    public ResponseEntity<List<PendingPhysicianResponse>> pendingPhysicians() {
        return ResponseEntity.ok(adminUserService.pendingPhysicians());
    }

    @PostMapping("/physicians/{userId}/approve")
    public ResponseEntity<Void> approvePhysician(@PathVariable UUID userId) {
        adminUserService.setVerificationStatus(userId, PhysicianVerificationStatus.APPROVED);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/physicians/{userId}/reject")
    public ResponseEntity<Void> rejectPhysician(
            @PathVariable UUID userId, @RequestBody(required = false) RejectRequest body) {
        String reason = body == null ? null : body.reason();
        adminUserService.setVerificationStatus(userId, PhysicianVerificationStatus.REJECTED, reason);
        return ResponseEntity.ok().build();
    }

    /** Cuerpo opcional del rechazo con el motivo (se guarda en audit_logs). */
    public record RejectRequest(String reason) {}
}
