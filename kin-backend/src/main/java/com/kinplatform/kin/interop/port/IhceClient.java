package com.kinplatform.kin.interop.port;

import com.kinplatform.kin.interop.domain.IhceSubmissionResult;
import org.hl7.fhir.r4.model.Bundle;

/**
 * Puerto de salida hacia la Historia Clínica Electrónica Nacional (IHCE).
 *
 * <p>El núcleo clínico entrega un {@link Bundle} FHIR R4 y recibe el acuse de
 * radicación (número VIDA) o el rechazo de negocio, sin conocer el transporte
 * (HTTP, autenticación, reintentos).</p>
 */
public interface IhceClient {

    /**
     * Radica un Bundle RDA en el IHCE.
     *
     * @param bundle        contenido FHIR R4 a enviar (puede contener PHI)
     * @param correlationId identificador de correlación para trazabilidad
     * @return acuse con número VIDA o rechazo de negocio
     */
    IhceSubmissionResult submit(Bundle bundle, String correlationId);
}
