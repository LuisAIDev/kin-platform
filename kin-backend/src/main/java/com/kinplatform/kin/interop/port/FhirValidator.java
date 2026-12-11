package com.kinplatform.kin.interop.port;

import com.kinplatform.kin.interop.domain.ValidationResult;
import org.hl7.fhir.r4.model.Bundle;

/**
 * Puerto de validación de Bundles FHIR R4 antes de radicarlos.
 *
 * <p>La implementación por defecto realiza una validación estructural offline
 * y determinista (tipo de Bundle, entradas y recursos obligatorios). La
 * validación contra perfiles oficiales (RDA Colombia) puede enchufarse con otra
 * implementación sin cambiar el orquestador.</p>
 */
public interface FhirValidator {

    /**
     * Valida un Bundle FHIR R4.
     *
     * @param bundle Bundle a validar (puede ser {@code null})
     * @return resultado con la lista de problemas encontrados; nunca {@code null}
     */
    ValidationResult validate(Bundle bundle);
}
