package com.kinplatform.kin.interop.config;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración del transporte saliente al IHCE (MINSALUD).
 *
 * <p>Las credenciales se inyectan exclusivamente desde variables de entorno y
 * nunca se versionan: {@code KIN_INTEROP_IHCE_SUBSCRIPTION_KEY},
 * {@code KIN_INTEROP_IHCE_ENTRA_ID_CLIENT_ID} y
 * {@code KIN_INTEROP_IHCE_ENTRA_ID_CLIENT_SECRET}, entre otras.</p>
 */
@Data
@ConfigurationProperties(prefix = "kin.interop.ihce")
public class IhceProperties {

    /**
     * Habilita el envío saliente al IHCE. Deshabilitado por defecto para no
     * depender de la red ni de credenciales en entornos locales/tests.
     */
    private boolean enabled;

    /** Base URL del API Management del IHCE (p. ej. https://ihce.azure-api.net). */
    private String baseUrl = "";

    /** Ruta del recurso donde se publican los Bundle RDA. */
    private String bundlePath = "/rda/Bundle";

    /** Clave de suscripción de Azure API Management (header Ocp-Apim-Subscription-Key). */
    @ToString.Exclude
    private String subscriptionKey = "";

    /** Timeout de conexión (ms). */
    private int connectTimeoutMillis = 5000;

    /** Timeout de lectura (ms). */
    private int readTimeoutMillis = 15000;

    /** Número máximo de intentos por envío (incluye el primero). */
    private int maxAttempts = 3;

    /** Espera base entre reintentos (ms); se multiplica por el número de intento. */
    private long retryBackoffMillis = 500;

    /** Configuración de autenticación OAuth2 Client Credentials contra Entra ID. */
    private EntraId entraId = new EntraId();

    /** Credenciales y endpoint del token de Microsoft Entra ID. */
    @Data
    public static class EntraId {

        /** Tenant de Microsoft Entra ID. */
        private String tenantId = "";

        /** Client ID de la aplicación registrada. */
        private String clientId = "";

        /** Client Secret de la aplicación registrada. */
        @ToString.Exclude
        private String clientSecret = "";

        /** Scope OAuth2 solicitado (p. ej. api://ihce/.default). */
        private String scope = "";

        /**
         * Token endpoint completo. Si está vacío se deriva de
         * {@code https://login.microsoftonline.com/{tenantId}/oauth2/v2.0/token}.
         */
        private String tokenEndpoint = "";

        /** Margen de seguridad (s) para renovar el token antes de que expire. */
        private long expirySkewSeconds = 60;
    }
}
