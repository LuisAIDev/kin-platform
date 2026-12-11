package com.kinplatform.kin.interop.adapter.transport;

import ca.uhn.fhir.context.FhirContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kinplatform.kin.interop.config.IhceProperties;
import com.kinplatform.kin.interop.domain.IhceSubmissionResult;
import com.kinplatform.kin.interop.port.IhceClient;
import com.kinplatform.kin.interop.port.IhceTransportException;
import java.util.UUID;
import org.hl7.fhir.r4.model.Bundle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Transporte HTTP del IHCE: autentica con Entra ID, radica el Bundle RDA y
 * traduce el acuse (número VIDA) o el rechazo de negocio.
 *
 * <p>Reintentos: renueva el token ante un {@code 401}, reintenta errores
 * transitorios ({@code 408}, {@code 425}, {@code 429} y {@code 5xx}) con
 * backoff lineal y NO reintenta rechazos de negocio ({@code 4xx}), que se
 * devuelven como {@link IhceSubmissionResult.Status#REJECTED}.</p>
 *
 * <p>Enmascaramiento de PHI: los logs solo incluyen el ID de correlación, el
 * intento, el estado HTTP y el número VIDA. Nunca se registran el cuerpo del
 * Bundle, la respuesta, el token ni la subscription key.</p>
 */
@Component
@ConditionalOnProperty(prefix = "kin.interop", name = "enabled", havingValue = "true", matchIfMissing = true)
public class IhceHttpClient implements IhceClient {

    private static final Logger log = LoggerFactory.getLogger(IhceHttpClient.class);

    private static final MediaType FHIR_JSON = MediaType.parseMediaType("application/fhir+json");
    private static final String HEADER_SUBSCRIPTION_KEY = "Ocp-Apim-Subscription-Key";
    private static final String HEADER_CORRELATION_ID = "X-Correlation-Id";

    private static final int HTTP_UNAUTHORIZED = 401;
    private static final int HTTP_REQUEST_TIMEOUT = 408;
    private static final int HTTP_TOO_EARLY = 425;
    private static final int HTTP_TOO_MANY_REQUESTS = 429;
    private static final int HTTP_SERVER_ERROR = 500;
    private static final int MAX_MESSAGE_LENGTH = 300;

    private final IhceProperties properties;
    private final FhirContext fhirContext;
    private final EntraIdTokenProvider tokenProvider;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public IhceHttpClient(
            IhceProperties properties,
            FhirContext fhirContext,
            EntraIdTokenProvider tokenProvider,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.fhirContext = fhirContext;
        this.tokenProvider = tokenProvider;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getConnectTimeoutMillis());
        factory.setReadTimeout(properties.getReadTimeoutMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public IhceSubmissionResult submit(Bundle bundle, String correlationId) {
        IhceProperties ihce = properties;
        validateConfiguration(ihce);
        if (bundle == null) {
            throw new IllegalArgumentException("El Bundle FHIR es obligatorio para radicar en el IHCE");
        }

        String correlation = hasText(correlationId)
                ? correlationId.trim()
                : UUID.randomUUID().toString();
        String payload = encode(bundle);
        int maxAttempts = Math.max(1, ihce.getMaxAttempts());
        String endpoint = endpoint(ihce.getBaseUrl(), ihce.getBundlePath());

        log.info("IHCE: radicando Bundle correlationId={} intentosMax={}", correlation, maxAttempts);

        IhceTransportException lastFailure = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            String token = tokenProvider.getAccessToken();
            try {
                ResponseEntity<String> response = restClient
                        .post()
                        .uri(endpoint)
                        .contentType(FHIR_JSON)
                        .accept(FHIR_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header(HEADER_SUBSCRIPTION_KEY, ihce.getSubscriptionKey())
                        .header(HEADER_CORRELATION_ID, correlation)
                        .body(payload)
                        .retrieve()
                        .toEntity(String.class);

                int status = response.getStatusCode().value();
                String numeroVida = extractNumeroVida(response.getBody());
                log.info(
                        "IHCE: acuse recibido correlationId={} http={} numeroVida={}", correlation, status, numeroVida);
                return IhceSubmissionResult.accepted(numeroVida, status, correlation);
            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                if (status == HTTP_UNAUTHORIZED) {
                    tokenProvider.invalidate();
                    lastFailure = new IhceTransportException("IHCE no autorizó el envío (HTTP 401)");
                    log.warn(
                            "IHCE: no autorizado correlationId={} intento={}; se renueva el token",
                            correlation,
                            attempt);
                } else if (isRetryable(status)) {
                    lastFailure = new IhceTransportException("IHCE no disponible (HTTP " + status + ")");
                    log.warn(
                            "IHCE: error transitorio correlationId={} http={} intento={}",
                            correlation,
                            status,
                            attempt);
                } else {
                    String message = rejectionMessage(e.getResponseBodyAsString(), status);
                    log.warn("IHCE: rechazo de negocio correlationId={} http={}", correlation, status);
                    return IhceSubmissionResult.rejected(status, correlation, message);
                }
            } catch (RestClientException e) {
                lastFailure = new IhceTransportException("Error de red comunicándose con el IHCE");
                log.warn(
                        "IHCE: error de red correlationId={} intento={} tipo={}",
                        correlation,
                        attempt,
                        e.getClass().getSimpleName());
            }

            if (attempt < maxAttempts) {
                sleepBackoff(ihce.getRetryBackoffMillis(), attempt);
            }
        }

        throw lastFailure != null
                ? lastFailure
                : new IhceTransportException("IHCE no devolvió respuesta tras los reintentos");
    }

    private String encode(Bundle bundle) {
        try {
            return fhirContext.newJsonParser().encodeResourceToString(bundle);
        } catch (Exception e) {
            throw new IhceTransportException("No se pudo serializar el Bundle FHIR para el IHCE", e);
        }
    }

    private static void validateConfiguration(IhceProperties ihce) {
        if (!ihce.isEnabled()) {
            throw new IhceTransportException("IHCE deshabilitado (KIN_INTEROP_IHCE_ENABLED)");
        }
        if (!hasText(ihce.getBaseUrl())) {
            throw new IhceTransportException("IHCE sin base URL (KIN_INTEROP_IHCE_BASE_URL)");
        }
        if (!hasText(ihce.getSubscriptionKey())) {
            throw new IhceTransportException("IHCE sin subscription key (KIN_INTEROP_IHCE_SUBSCRIPTION_KEY)");
        }
    }

    private static boolean isRetryable(int status) {
        return status == HTTP_REQUEST_TIMEOUT
                || status == HTTP_TOO_EARLY
                || status == HTTP_TOO_MANY_REQUESTS
                || status >= HTTP_SERVER_ERROR;
    }

    private static void sleepBackoff(long baseMillis, int attempt) {
        long waitMillis = Math.max(0L, baseMillis) * attempt;
        if (waitMillis <= 0L) {
            return;
        }
        try {
            Thread.sleep(waitMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IhceTransportException("Reintento del IHCE interrumpido", e);
        }
    }

    private String extractNumeroVida(String body) {
        JsonNode root = readJson(body);
        if (root == null) {
            return null;
        }
        String direct = firstText(root, "numeroVida", "numeroVidaAcuse", "vidaNumber", "numeroVidaIHCE");
        if (direct != null) {
            return direct;
        }
        JsonNode acuse = root.get("acuse");
        if (acuse != null && acuse.isObject()) {
            return firstText(acuse, "numeroVida", "numero", "id");
        }
        return null;
    }

    private String rejectionMessage(String body, int status) {
        JsonNode root = readJson(body);
        if (root != null) {
            String message = firstText(root, "message", "detail", "title", "error_description", "codigo", "code");
            if (message == null) {
                message = firstText(root.path("error"), "message", "detail", "code");
            }
            if (message == null) {
                message = firstText(root.path("issue").path(0), "diagnostics", "details");
            }
            if (message != null) {
                return truncate(message);
            }
        }
        return "Rechazo IHCE (HTTP " + status + ")";
    }

    private JsonNode readJson(String body) {
        if (!hasText(body)) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            return root == null || root.isMissingNode() ? null : root;
        } catch (Exception e) {
            return null;
        }
    }

    private static String firstText(JsonNode node, String... fields) {
        if (node == null) {
            return null;
        }
        for (String field : fields) {
            JsonNode value = node.get(field);
            if (value != null && value.isTextual() && !value.asText().isBlank()) {
                return value.asText();
            }
        }
        return null;
    }

    private static String truncate(String value) {
        String trimmed = value.strip();
        return trimmed.length() <= MAX_MESSAGE_LENGTH ? trimmed : trimmed.substring(0, MAX_MESSAGE_LENGTH);
    }

    private static String endpoint(String baseUrl, String path) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return base + normalizedPath;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
