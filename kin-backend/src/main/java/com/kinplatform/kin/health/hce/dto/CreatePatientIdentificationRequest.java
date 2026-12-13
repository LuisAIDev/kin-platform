package com.kinplatform.kin.health.hce.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePatientIdentificationRequest {

    // userId se deriva del path variable en el controller (patrón AnamnesisController);
    // no se exige en el body.
    private UUID userId;

    @NotNull(message = "Document type is required")
    private String documentType;

    @NotNull(message = "Document number is required")
    @Size(max = 20, message = "Document number cannot exceed 20 characters")
    private String documentNumber;

    // Datos personales que el wizard HCE envía (antes se ignoraban en silencio).
    @Size(max = 100, message = "First name cannot exceed 100 characters")
    private String firstName;

    @Size(max = 100, message = "Last name cannot exceed 100 characters")
    private String lastName;

    private LocalDate birthDate;

    private LocalDate documentExpeditionDate;
    private String documentExpeditionPlace;

    private String rhFactor;
    private String epsCode;
    private String epsName;
    // Alias usados por el wizard del frontend (PatientIdentificationFormData).
    private String eps;
    private String regimen;
    private String regime;
    private String phone;
    private String email;
    private String city;
    private String emergencyContactRelation;

    private String guardianName;
    private String guardianDocumentType;
    private String guardianDocumentNumber;
    private String guardianPhone;
    private String guardianRelationship;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String emergencyContactRelationship;
    private String address;
    private String cityCode;
    private String departmentCode;
    private String zone;
    private Integer stratum;
    private String emailInstitutional;
    private String phoneSecondary;
    private String ethnicity;
    private Boolean displacementVictim;
    private String disabilityCertificate;
}
