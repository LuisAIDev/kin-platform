package com.kinplatform.kin.health.hce.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.kinplatform.kin.health.hce.dto.CreatePatientIdentificationRequest;
import com.kinplatform.kin.health.hce.dto.PatientIdentificationResponse;
import com.kinplatform.kin.health.hce.entity.PatientIdentification;
import com.kinplatform.kin.health.hce.repository.HceRepositoryTestSupport;
import com.kinplatform.kin.health.hce.repository.PatientIdentificationRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Tests de integración del UPSERT de identificación del paciente contra
 * PostgreSQL real (Testcontainers). Verifican creación, doble guardado
 * (actualización sin violar UNIQUE(user_id, document_number)) y actualización
 * parcial sin borrar datos existentes.
 */
class PatientIdentificationServiceIntegrationTest extends HceRepositoryTestSupport {

    @Autowired
    private PatientIdentificationService service;

    @Autowired
    private PatientIdentificationRepository repository;

    @Test
    void upsertIdentification_createsNewIdentification() {
        CreatePatientIdentificationRequest request = CreatePatientIdentificationRequest.builder()
                .userId(patientId)
                .documentType("CC")
                .documentNumber("1099887766")
                .firstName("Ana")
                .lastName("Gómez")
                .birthDate(LocalDate.of(1985, 5, 20))
                .rhFactor("O_POS")
                .eps("Sanitas")
                .regime("CONTRIBUTIVO")
                .phone("3001112233")
                .email("ana@test.com")
                .address("Calle 1 #2-3")
                .city("Bogotá")
                .emergencyContactName("Luis Gómez")
                .emergencyContactPhone("3009998877")
                .emergencyContactRelation("Hermano")
                .build();

        PatientIdentificationResponse response = service.upsertIdentification(patientId, request);

        assertThat(response.getId()).isNotNull();
        PatientIdentification saved = repository.findByUserId(patientId).orElseThrow();
        assertThat(saved.getDocumentNumber()).isEqualTo("1099887766");
        assertThat(saved.getFirstName()).isEqualTo("Ana");
        assertThat(saved.getLastName()).isEqualTo("Gómez");
        assertThat(saved.getBirthDate()).isEqualTo(LocalDate.of(1985, 5, 20));
        assertThat(saved.getEpsName()).isEqualTo("Sanitas");
        assertThat(saved.getRegimen()).isEqualTo(PatientIdentification.Regimen.CONTRIBUTIVO);
        assertThat(saved.getPhoneSecondary()).isEqualTo("3001112233");
        assertThat(saved.getEmailInstitutional()).isEqualTo("ana@test.com");
        assertThat(saved.getAddress()).isEqualTo("Calle 1 #2-3");
        assertThat(saved.getCityCode()).isEqualTo("Bogotá");
        assertThat(saved.getEmergencyContactRelationship()).isEqualTo("Hermano");
    }

    @Test
    void upsertIdentification_twice_updatesInsteadOfFailing() {
        PatientIdentificationResponse created = service.upsertIdentification(
                patientId,
                CreatePatientIdentificationRequest.builder()
                        .userId(patientId)
                        .documentType("CC")
                        .documentNumber("1010101010")
                        .firstName("Carlos")
                        .phone("3000000000")
                        .city("Medellín")
                        .build());

        PatientIdentificationResponse updated = service.upsertIdentification(
                patientId,
                CreatePatientIdentificationRequest.builder()
                        .userId(patientId)
                        .documentType("CC")
                        .documentNumber("1010101010")
                        .firstName("Carlos Andrés")
                        .phone("3111111111")
                        .city("Cali")
                        .build());

        assertThat(updated.getId()).isEqualTo(created.getId());
        assertThat(repository.findAll().stream()
                        .filter(p -> patientId.equals(p.getUserId()))
                        .count())
                .isEqualTo(1);

        PatientIdentification saved = repository.findByUserId(patientId).orElseThrow();
        assertThat(saved.getFirstName()).isEqualTo("Carlos Andrés");
        assertThat(saved.getPhoneSecondary()).isEqualTo("3111111111");
        assertThat(saved.getCityCode()).isEqualTo("Cali");
    }

    @Test
    void upsertIdentification_partialUpdate_keepsFieldsNotProvided() {
        service.upsertIdentification(
                patientId,
                CreatePatientIdentificationRequest.builder()
                        .userId(patientId)
                        .documentType("CC")
                        .documentNumber("2020202020")
                        .firstName("Laura")
                        .lastName("Ríos")
                        .address("Carrera 9 #10-11")
                        .build());

        service.upsertIdentification(
                patientId,
                CreatePatientIdentificationRequest.builder()
                        .userId(patientId)
                        .documentType("CC")
                        .documentNumber("2020202020")
                        .phone("3222222222")
                        .build());

        PatientIdentification saved = repository.findByUserId(patientId).orElseThrow();
        assertThat(saved.getFirstName()).isEqualTo("Laura");
        assertThat(saved.getLastName()).isEqualTo("Ríos");
        assertThat(saved.getAddress()).isEqualTo("Carrera 9 #10-11");
        assertThat(saved.getPhoneSecondary()).isEqualTo("3222222222");
    }
}
