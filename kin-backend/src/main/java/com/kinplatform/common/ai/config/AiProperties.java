package com.kinplatform.common.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración transversal de IA ({@code kin.ai}).
 *
 * <p>{@code enabled} es el kill-switch global: si es {@code false} no se emite
 * ninguna petición al proveedor (todas las rutas pasan por
 * {@code AiEngineService}). {@code redaction} controla el tratamiento de PHI
 * antes de construir el prompt.</p>
 */
@Data
@ConfigurationProperties(prefix = "kin.ai")
public class AiProperties {

    private boolean enabled = true;

    private Redaction redaction = new Redaction();

    @Data
    public static class Redaction {

        private boolean enabled = true;

        private RedactionMode mode = RedactionMode.STRUCTURED_ONLY;
    }
}
