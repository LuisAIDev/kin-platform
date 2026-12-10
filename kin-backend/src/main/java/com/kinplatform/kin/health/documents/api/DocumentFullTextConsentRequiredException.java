package com.kinplatform.kin.health.documents.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * El análisis del texto completo de un documento requiere opt-in explícito y
 * consentimiento activo del paciente ({@code HEALTH_DATA}).
 */
public class DocumentFullTextConsentRequiredException extends ResponseStatusException {

    public DocumentFullTextConsentRequiredException() {
        super(
                HttpStatus.FORBIDDEN,
                "El analisis del texto completo requiere consentimiento explicito del paciente (HEALTH_DATA)");
    }
}
