package com.kinplatform.kin.health.aiassist.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kinplatform.common.ai.config.AiProperties;
import com.kinplatform.kin.health.aiassist.InMemoryAIAssistRepository;
import com.kinplatform.kin.health.aiassist.api.AIAssistNotFoundException;
import com.kinplatform.kin.health.aiassist.config.AIAssistProperties;
import com.kinplatform.kin.health.aiassist.domain.AIAssistRequest;
import com.kinplatform.kin.health.aiassist.domain.AIAssistType;
import com.kinplatform.kin.health.aiassist.port.AIProviderPort;
import com.kinplatform.kin.health.documents.InMemoryClinicalDocumentRepository;
import com.kinplatform.kin.health.followup.InMemoryFollowUpRepositories;
import com.kinplatform.kin.health.physician.InMemoryPhysicianRepositories;
import com.kinplatform.kin.health.physician.access.RelationshipAccessValidator;
import com.kinplatform.kin.health.physician.access.RelationshipNotActiveException;
import com.kinplatform.kin.health.telemedicine.InMemoryTelemedicineRepositories;
import com.kinplatform.kin.health.triage.InMemoryTriageConsultationRepository;
import com.kinplatform.kin.health.triage.domain.Severity;
import com.kinplatform.kin.health.triage.domain.TriageConditionResult;
import com.kinplatform.kin.health.triage.domain.TriageConsultation;
import com.kinplatform.kin.health.triage.domain.Urgency;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests de seguridad del historial de AI Assist (P1-1): solo el médico con
 * relaci\u00f3n ACTIVE puede consultar el historial cl\u00ednico de un paciente.
 */
class AIAssistServiceTest {

    private static final UUID PHYSICIAN = UUID.randomUUID();
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID OTHER_PATIENT = UUID.randomUUID();

    private InMemoryAIAssistRepository assistRepository;
    private InMemoryTriageConsultationRepository triageRepository;
    private CapturingAIProvider aiProvider;
    private AIAssistService service;
    private AIAssistProperties properties;

    @BeforeEach
    void setUp() {
        assistRepository = new InMemoryAIAssistRepository();
        triageRepository = new InMemoryTriageConsultationRepository();
        aiProvider = new CapturingAIProvider();
        properties = new AIAssistProperties();
        properties.setEnabled(true);

        var physicians = new InMemoryPhysicianRepositories();
        physicians.patientRepository().assign(InMemoryPhysicianRepositories.assignment(PHYSICIAN, PATIENT));

        service = new AIAssistService(
                assistRepository,
                aiProvider,
                properties,
                new AiProperties(),
                new RelationshipAccessValidator(physicians.patientRepository()),
                new com.kinplatform.common.audit.api.AuditService(null, null, null, disabledAuditProps()),
                triageRepository,
                new InMemoryFollowUpRepositories().planRepository(),
                new InMemoryTelemedicineRepositories().appointmentRepository(),
                new InMemoryClinicalDocumentRepository());
    }

    private com.kinplatform.common.audit.config.AuditProperties disabledAuditProps() {
        var auditProps = new com.kinplatform.common.audit.config.AuditProperties();
        auditProps.setEnabled(false);
        return auditProps;
    }

    private void seedHistory(UUID patientId) {
        assistRepository.save(AIAssistRequest.of(
                AIAssistType.SUMMARY, "datos clinicos de " + patientId, "resumen", PHYSICIAN, patientId, "test"));
    }

    @Test
    void getHistory_medicoConRelacionActiva_deberiaDevolverHistorialDelPaciente() {
        seedHistory(PATIENT);

        List<AIAssistRequest> history = service.getHistory(PHYSICIAN, PATIENT);

        assertEquals(1, history.size());
        assertEquals(PATIENT, history.get(0).patientId());
        assertTrue(history.get(0).inputData().contains("datos clinicos de " + PATIENT));
    }

    @Test
    void getHistory_medicoSinRelacionActiva_deberiaLanzar() {
        seedHistory(OTHER_PATIENT);

        assertThrows(RelationshipNotActiveException.class, () -> service.getHistory(PHYSICIAN, OTHER_PATIENT));
    }

    @Test
    void getHistory_pacienteNoAutorizado_deberiaLanzar() {
        seedHistory(OTHER_PATIENT);

        assertThrows(RelationshipNotActiveException.class, () -> service.getHistory(PATIENT, OTHER_PATIENT));
    }

    @Test
    void getHistory_medicoConRelacionActiva_noDebeDevolverHistorialDeOtroPaciente() {
        seedHistory(PATIENT);
        seedHistory(OTHER_PATIENT);

        List<AIAssistRequest> history = service.getHistory(PHYSICIAN, PATIENT);

        assertEquals(1, history.size());
        assertEquals(PATIENT, history.get(0).patientId());
        assertTrue(history.stream().noneMatch(r -> r.patientId().equals(OTHER_PATIENT)));
    }

    @Test
    void getMyHistory_paciente_deberiaDevolverSoloSusRegistros() {
        assistRepository.save(AIAssistRequest.of(
                AIAssistType.EXPLAIN, "datos del paciente A", "explicacion", PATIENT, PATIENT, "test"));
        assistRepository.save(AIAssistRequest.of(
                AIAssistType.EXPLAIN, "datos del paciente B", "explicacion", OTHER_PATIENT, OTHER_PATIENT, "test"));

        List<AIAssistRequest> myHistory = service.getMyHistory(PATIENT);

        assertEquals(1, myHistory.size());
        assertEquals(PATIENT, myHistory.get(0).userId());
        assertTrue(myHistory.stream().noneMatch(r -> r.userId().equals(OTHER_PATIENT)));
    }

    @Test
    void getMyHistory_pacienteSinRegistros_deberiaDevolverVacio() {
        List<AIAssistRequest> myHistory = service.getMyHistory(PATIENT);

        assertTrue(myHistory.isEmpty());
    }

    @Test
    void organizeSymptoms_enModoEstructurado_noEnviaTextoCrudoNiIdentificadores() {
        UUID triageId = UUID.randomUUID();
        triageRepository.save(TriageConsultation.of(
                triageId,
                PATIENT,
                List.of("Juan Perez tiene fiebre y tos"),
                List.of(new TriageConditionResult(
                        UUID.randomUUID(),
                        "Gripe",
                        "Cuadro respiratorio",
                        0.82,
                        Severity.MODERADO,
                        Urgency.BAJA,
                        "",
                        List.of())),
                OffsetDateTime.now()));

        service.organizeSymptoms(PATIENT, triageId);

        String prompt = aiProvider.lastPrompt();
        assertTrue(prompt.contains("Gripe"));
        assertFalse(prompt.contains("Juan Perez"));
        assertFalse(prompt.contains("fiebre y tos"));
    }

    @Test
    void delete_propietario_eliminaRegistro() {
        AIAssistRequest request =
                AIAssistRequest.of(AIAssistType.SUMMARY, "datos", "resumen", PHYSICIAN, PATIENT, "test");
        assistRepository.save(request);

        service.delete(PHYSICIAN, request.id());

        assertTrue(assistRepository.findById(request.id()).isEmpty());
    }

    @Test
    void delete_ajeno_lanza_noEncontradoYNoElimina() {
        AIAssistRequest request =
                AIAssistRequest.of(AIAssistType.SUMMARY, "datos", "resumen", OTHER_PATIENT, OTHER_PATIENT, "test");
        assistRepository.save(request);

        assertThrows(AIAssistNotFoundException.class, () -> service.delete(PHYSICIAN, request.id()));
        assertTrue(assistRepository.findById(request.id()).isPresent());
    }

    private static final class CapturingAIProvider implements AIProviderPort {

        private String lastPrompt;

        @Override
        public String generate(String prompt) {
            this.lastPrompt = prompt;
            return "respuesta IA de prueba";
        }

        @Override
        public String generate(String prompt, int maxTokens, double temperature) {
            return generate(prompt);
        }

        String lastPrompt() {
            return lastPrompt;
        }
    }
}
