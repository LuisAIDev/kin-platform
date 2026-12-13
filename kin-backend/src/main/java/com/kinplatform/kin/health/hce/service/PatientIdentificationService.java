package com.kinplatform.kin.health.hce.service;

import com.kinplatform.common.user.UserRepository;
import com.kinplatform.kin.health.hce.dto.CreatePatientIdentificationRequest;
import com.kinplatform.kin.health.hce.dto.PatientIdentificationResponse;
import com.kinplatform.kin.health.hce.entity.PatientIdentification.DocumentType;
import com.kinplatform.kin.health.hce.entity.PatientIdentification.Regimen;
import com.kinplatform.kin.health.hce.mapper.PatientIdentificationMapper;
import com.kinplatform.kin.health.hce.repository.PatientIdentificationRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PatientIdentificationService {

    private final PatientIdentificationRepository repository;
    private final UserRepository userRepository;
    private final PatientIdentificationMapper mapper;

    @Transactional
    public PatientIdentificationResponse upsertIdentification(UUID userId, CreatePatientIdentificationRequest request) {
        // Verificar que el usuario existe
        if (!userRepository.existsById(request.getUserId())) {
            throw new EntityNotFoundException("User not found");
        }

        com.kinplatform.kin.health.hce.entity.PatientIdentification.DocumentType documentType =
                toDocumentType(request.getDocumentType());
        String documentNumber = blankToNull(request.getDocumentNumber());

        // El documento es único global: solo se rechaza si pertenece a OTRO usuario.
        // Si pertenece al mismo usuario es una actualización (UPSERT), no un error.
        if (documentType != null && documentNumber != null) {
            repository
                    .findByDocumentTypeAndDocumentNumber(documentType, documentNumber)
                    .filter(owner -> !owner.getUserId().equals(request.getUserId()))
                    .ifPresent(owner -> {
                        throw new IllegalStateException("Document number already registered for another user");
                    });
        }

        // UPSERT real: reutilizar la fila existente del usuario para no violar
        // UNIQUE (user_id, document_number).
        com.kinplatform.kin.health.hce.entity.PatientIdentification entity = repository
                .findByUserId(request.getUserId())
                .orElseGet(com.kinplatform.kin.health.hce.entity.PatientIdentification::new);

        entity.setUserId(request.getUserId());
        applyRequest(entity, request);

        com.kinplatform.kin.health.hce.entity.PatientIdentification saved = repository.save(entity);
        return mapper.toResponse(saved);
    }

    /**
     * Copia a la entidad solo los campos provistos en el request. Así un update
     * parcial (p. ej. el wizard que no envía todos los campos) no borra datos
     * existentes. Los campos del wizard que llegan como '' se normalizan a NULL
     * para permitir limpiar un valor de forma explícita.
     */
    private static void applyRequest(
            com.kinplatform.kin.health.hce.entity.PatientIdentification entity,
            CreatePatientIdentificationRequest request) {
        if (request.getDocumentType() != null) {
            entity.setDocumentType(toDocumentType(request.getDocumentType()));
        }
        if (request.getDocumentNumber() != null) {
            entity.setDocumentNumber(blankToNull(request.getDocumentNumber()));
        }
        if (request.getFirstName() != null) {
            entity.setFirstName(blankToNull(request.getFirstName()));
        }
        if (request.getLastName() != null) {
            entity.setLastName(blankToNull(request.getLastName()));
        }
        if (request.getBirthDate() != null) {
            entity.setBirthDate(request.getBirthDate());
        }
        if (request.getDocumentExpeditionDate() != null) {
            entity.setDocumentExpeditionDate(request.getDocumentExpeditionDate());
        }
        if (request.getDocumentExpeditionPlace() != null) {
            entity.setDocumentExpeditionPlace(blankToNull(request.getDocumentExpeditionPlace()));
        }
        if (request.getRhFactor() != null) {
            entity.setRhFactor(toRhFactor(request.getRhFactor()));
        }
        if (request.getEpsCode() != null) {
            entity.setEpsCode(blankToNull(request.getEpsCode()));
        }
        if (request.getEps() != null || request.getEpsName() != null) {
            entity.setEpsName(firstNonBlank(request.getEps(), request.getEpsName()));
        }
        if (request.getRegime() != null || request.getRegimen() != null) {
            entity.setRegimen(toRegimen(firstNonBlank(request.getRegime(), request.getRegimen())));
        }
        if (request.getGuardianName() != null) {
            entity.setGuardianName(blankToNull(request.getGuardianName()));
        }
        if (request.getGuardianDocumentType() != null) {
            entity.setGuardianDocumentType(toDocumentType(request.getGuardianDocumentType()));
        }
        if (request.getGuardianDocumentNumber() != null) {
            entity.setGuardianDocumentNumber(blankToNull(request.getGuardianDocumentNumber()));
        }
        if (request.getGuardianPhone() != null) {
            entity.setGuardianPhone(blankToNull(request.getGuardianPhone()));
        }
        if (request.getGuardianRelationship() != null) {
            entity.setGuardianRelationship(blankToNull(request.getGuardianRelationship()));
        }
        if (request.getEmergencyContactName() != null) {
            entity.setEmergencyContactName(blankToNull(request.getEmergencyContactName()));
        }
        if (request.getEmergencyContactPhone() != null) {
            entity.setEmergencyContactPhone(blankToNull(request.getEmergencyContactPhone()));
        }
        if (request.getEmergencyContactRelation() != null || request.getEmergencyContactRelationship() != null) {
            entity.setEmergencyContactRelationship(
                    firstNonBlank(request.getEmergencyContactRelation(), request.getEmergencyContactRelationship()));
        }
        if (request.getAddress() != null) {
            entity.setAddress(blankToNull(request.getAddress()));
        }
        if (request.getCity() != null || request.getCityCode() != null) {
            entity.setCityCode(firstNonBlank(request.getCity(), request.getCityCode()));
        }
        if (request.getDepartmentCode() != null) {
            entity.setDepartmentCode(blankToNull(request.getDepartmentCode()));
        }
        if (request.getZone() != null) {
            String zone = blankToNull(request.getZone());
            entity.setZone(
                    zone != null
                            ? com.kinplatform.kin.health.hce.entity.PatientIdentification.Zone.valueOf(zone)
                            : null);
        }
        if (request.getStratum() != null) {
            entity.setStratum(request.getStratum());
        }
        if (request.getEmail() != null || request.getEmailInstitutional() != null) {
            entity.setEmailInstitutional(firstNonBlank(request.getEmail(), request.getEmailInstitutional()));
        }
        if (request.getPhone() != null || request.getPhoneSecondary() != null) {
            entity.setPhoneSecondary(firstNonBlank(request.getPhone(), request.getPhoneSecondary()));
        }
        if (request.getEthnicity() != null) {
            entity.setEthnicity(blankToNull(request.getEthnicity()));
        }
        if (request.getDisplacementVictim() != null) {
            entity.setDisplacementVictim(request.getDisplacementVictim());
        }
        if (request.getDisabilityCertificate() != null) {
            entity.setDisabilityCertificate(blankToNull(request.getDisabilityCertificate()));
        }
    }

    /**
     * @deprecated Usar {@link #getByUserIdOptional(UUID)}; el endpoint devuelve
     * 204 (No Content) cuando no existe. Se conserva por compatibilidad.
     */
    @Deprecated
    @Transactional(readOnly = true)
    public PatientIdentificationResponse getByUserId(UUID userId) {
        return getByUserIdOptional(userId)
                .orElseThrow(() -> new EntityNotFoundException("Patient identification not found for user: " + userId));
    }

    @Transactional(readOnly = true)
    public Optional<PatientIdentificationResponse> getByUserIdOptional(UUID userId) {
        return repository.findByUserId(userId).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Optional<PatientIdentificationResponse> findByDocumentNumber(String documentType, String documentNumber) {
        return repository
                .findByDocumentTypeAndDocumentNumber(
                        com.kinplatform.kin.health.hce.entity.PatientIdentification.DocumentType.valueOf(documentType),
                        documentNumber)
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<PatientIdentificationResponse> findByEpsCode(String epsCode) {
        return repository.findByEpsCode(epsCode).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PatientIdentificationResponse> findByRegimen(String regimen) {
        return repository.findByRegimen(regimen).stream()
                .map(mapper::toResponse)
                .toList();
    }

    /** El formulario envía '' para campos opcionales; en BD preferimos NULL. */
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String firstNonBlank(String primary, String fallback) {
        String value = blankToNull(primary);
        return value != null ? value : blankToNull(fallback);
    }

    private static DocumentType toDocumentType(String value) {
        String v = blankToNull(value);
        return v != null ? DocumentType.valueOf(v) : null;
    }

    private static com.kinplatform.kin.health.hce.entity.PatientIdentification.RhFactor toRhFactor(String value) {
        String v = blankToNull(value);
        return v != null ? com.kinplatform.kin.health.hce.entity.PatientIdentification.RhFactor.valueOf(v) : null;
    }

    private static Regimen toRegimen(String value) {
        String v = blankToNull(value);
        return v != null ? Regimen.valueOf(v) : null;
    }
}
