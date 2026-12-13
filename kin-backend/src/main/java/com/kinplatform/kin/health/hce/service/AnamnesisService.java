package com.kinplatform.kin.health.hce.service;

import com.kinplatform.common.security.AuthenticatedUsers;
import com.kinplatform.common.user.User;
import com.kinplatform.common.user.UserRepository;
import com.kinplatform.kin.health.hce.dto.AnamnesisResponse;
import com.kinplatform.kin.health.hce.dto.CreateAnamnesisRequest;
import com.kinplatform.kin.health.hce.dto.UpdateAnamnesisRequest;
import com.kinplatform.kin.health.hce.entity.Anamnesis;
import com.kinplatform.kin.health.hce.entity.Encounter;
import com.kinplatform.kin.health.hce.repository.AnamnesisRepository;
import com.kinplatform.kin.health.hce.repository.EncounterRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AnamnesisService {

    private final AnamnesisRepository anamnesisRepository;
    private final EncounterRepository encounterRepository;
    private final UserRepository userRepository;

    /**
     * UPSERT de la anamnesis del encuentro: hay exactamente una por
     * {@code encounter_id} (UNIQUE en V89). Si ya existe se actualiza la misma
     * fila; si no, se crea. Así el autosave/doble clic del frontend no genera
     * duplicados ni {@code NonUniqueResultException}.
     */
    @Transactional
    public AnamnesisResponse saveOrUpdate(CreateAnamnesisRequest request) {
        Encounter encounter = encounterRepository
                .findById(request.getEncounterId())
                .orElseThrow(() -> new EntityNotFoundException("Encounter not found"));

        checkAccess(encounter);
        validateSeverity(request.getSeveritySelfReported());

        User currentUser = AuthenticatedUsers.require(
                userRepository, SecurityContextHolder.getContext().getAuthentication());

        Anamnesis anamnesis = anamnesisRepository
                .findFirstByEncounterIdOrderByUpdatedAtDesc(encounter.getId())
                .orElseGet(() -> Anamnesis.builder()
                        .encounterId(encounter.getId())
                        .patientId(encounter.getPatientId())
                        .physicianId(currentUser.getId())
                        .build());

        applyRequest(anamnesis, request);

        Anamnesis saved = anamnesisRepository.saveAndFlush(anamnesis);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public AnamnesisResponse getByEncounterId(UUID encounterId) {
        Anamnesis anamnesis = anamnesisRepository
                .findFirstByEncounterIdOrderByUpdatedAtDesc(encounterId)
                .orElseThrow(() -> new EntityNotFoundException("Anamnesis not found for encounter"));
        checkAccessByAnamnesis(anamnesis);
        return toResponse(anamnesis);
    }

    private static void validateSeverity(Integer severity) {
        if (severity != null && (severity < 1 || severity > 10)) {
            throw new IllegalArgumentException("Severity self-reported must be between 1 and 10");
        }
    }

    /** Copia solo los campos provistos (partial update) del request a la entidad. */
    private static void applyRequest(Anamnesis anamnesis, CreateAnamnesisRequest request) {
        if (request.getOnsetDatetime() != null) {
            anamnesis.setOnsetDatetime(request.getOnsetDatetime());
        }
        if (request.getEvolutionDescription() != null) {
            anamnesis.setEvolutionDescription(request.getEvolutionDescription());
        }
        if (request.getAggravatingFactors() != null) {
            anamnesis.setAggravatingFactors(request.getAggravatingFactors());
        }
        if (request.getAlleviatingFactors() != null) {
            anamnesis.setAlleviatingFactors(request.getAlleviatingFactors());
        }
        if (request.getAssociatedSymptoms() != null) {
            anamnesis.setAssociatedSymptoms(request.getAssociatedSymptoms());
        }
        if (request.getSeveritySelfReported() != null) {
            anamnesis.setSeveritySelfReported(request.getSeveritySelfReported());
        }
        if (request.getSystemsReview() != null) {
            anamnesis.setSystemsReview(request.getSystemsReview());
        }
        if (request.getPreviousEpisodes() != null) {
            anamnesis.setPreviousEpisodes(request.getPreviousEpisodes());
        }
        if (request.getPreviousTreatments() != null) {
            anamnesis.setPreviousTreatments(request.getPreviousTreatments());
        }
        if (request.getFunctionalImpact() != null) {
            anamnesis.setFunctionalImpact(request.getFunctionalImpact());
        }
    }

    @Transactional
    public AnamnesisResponse updateAnamnesis(UUID id, UpdateAnamnesisRequest request) {
        Anamnesis anamnesis =
                anamnesisRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Anamnesis not found"));

        checkAccessByAnamnesis(anamnesis);

        if (request.getSeveritySelfReported() != null) {
            if (request.getSeveritySelfReported() < 1 || request.getSeveritySelfReported() > 10) {
                throw new IllegalArgumentException("Severity self-reported must be between 1 and 10");
            }
            anamnesis.setSeveritySelfReported(request.getSeveritySelfReported());
        }

        if (request.getOnsetDatetime() != null) {
            anamnesis.setOnsetDatetime(request.getOnsetDatetime());
        }
        if (request.getEvolutionDescription() != null) {
            anamnesis.setEvolutionDescription(request.getEvolutionDescription());
        }
        if (request.getAggravatingFactors() != null) {
            anamnesis.setAggravatingFactors(request.getAggravatingFactors());
        }
        if (request.getAlleviatingFactors() != null) {
            anamnesis.setAlleviatingFactors(request.getAlleviatingFactors());
        }
        if (request.getAssociatedSymptoms() != null) {
            anamnesis.setAssociatedSymptoms(request.getAssociatedSymptoms());
        }
        if (request.getSystemsReview() != null) {
            anamnesis.setSystemsReview(request.getSystemsReview());
        }
        if (request.getPreviousEpisodes() != null) {
            anamnesis.setPreviousEpisodes(request.getPreviousEpisodes());
        }
        if (request.getPreviousTreatments() != null) {
            anamnesis.setPreviousTreatments(request.getPreviousTreatments());
        }
        if (request.getFunctionalImpact() != null) {
            anamnesis.setFunctionalImpact(request.getFunctionalImpact());
        }

        Anamnesis updated = anamnesisRepository.saveAndFlush(anamnesis);
        return toResponse(updated);
    }

    @Transactional(readOnly = true)
    public List<AnamnesisResponse> findByPatientId(UUID patientId) {
        return anamnesisRepository.findByPatientIdOrderByCreatedAtDesc(patientId).stream()
                .map(this::toResponse)
                .toList();
    }

    private void checkAccess(Encounter encounter) {
        User currentUser = AuthenticatedUsers.require(
                userRepository, SecurityContextHolder.getContext().getAuthentication());
        boolean isAdmin = SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_IPS_ADMIN")
                        || a.getAuthority().equals("ROLE_ADMIN"));
        boolean isPhysician = encounter.getPhysicianId().equals(currentUser.getId());

        if (!isAdmin && !isPhysician) {
            throw new AccessDeniedException("Only the assigned physician or an admin can access this encounter");
        }
    }

    private void checkAccessByAnamnesis(Anamnesis anamnesis) {
        User currentUser = AuthenticatedUsers.require(
                userRepository, SecurityContextHolder.getContext().getAuthentication());
        boolean isAdmin = SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_IPS_ADMIN")
                        || a.getAuthority().equals("ROLE_ADMIN"));
        boolean isPhysician = anamnesis.getPhysicianId().equals(currentUser.getId());

        if (!isAdmin && !isPhysician) {
            throw new AccessDeniedException("Only the assigned physician or an admin can access this anamnesis");
        }
    }

    private AnamnesisResponse toResponse(Anamnesis a) {
        return AnamnesisResponse.builder()
                .id(a.getId())
                .encounterId(a.getEncounterId())
                .patientId(a.getPatientId())
                .physicianId(a.getPhysicianId())
                .onsetDatetime(a.getOnsetDatetime())
                .evolutionDescription(a.getEvolutionDescription())
                .aggravatingFactors(a.getAggravatingFactors())
                .alleviatingFactors(a.getAlleviatingFactors())
                .associatedSymptoms(a.getAssociatedSymptoms())
                .severitySelfReported(a.getSeveritySelfReported())
                .systemsReview(a.getSystemsReview())
                .previousEpisodes(a.getPreviousEpisodes())
                .previousTreatments(a.getPreviousTreatments())
                .functionalImpact(a.getFunctionalImpact())
                .createdAt(a.getCreatedAt())
                .updatedAt(a.getUpdatedAt())
                .build();
    }
}
