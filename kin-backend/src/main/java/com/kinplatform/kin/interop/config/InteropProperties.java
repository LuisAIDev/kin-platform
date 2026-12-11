package com.kinplatform.kin.interop.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración del bounded context de interoperabilidad (FHIR / RDA).
 *
 * <p>Master switch y selección de perfil de país. El perfil determina qué
 * implementación de {@code InteropProfile} construye los recursos FHIR. Las
 * credenciales del transporte IHCE viven en {@link IhceProperties}.</p>
 *
 * <p>Variables de entorno: {@code KIN_INTEROP_ENABLED} y
 * {@code KIN_INTEROP_PROFILE}.</p>
 */
@Data
@ConfigurationProperties(prefix = "kin.interop")
public class InteropProperties {

    /** Master switch del bounded context de interoperabilidad. */
    private boolean enabled = true;

    /** Perfil activo: {@code GENERIC_FHIR} (FHIR R4 base) o {@code COLOMBIA} (RDA). */
    private String profile = "GENERIC_FHIR";
}
