package com.kinplatform.kin.interop.adapter.transport;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kinplatform.kin.interop.config.IhceProperties;
import com.kinplatform.kin.interop.port.IhceTransportException;
import java.time.Instant;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Obtiene y cachea el token OAuth2 Client Credentials de Microsoft Entra ID.
 *
 * <p>El token se reutiliza entre envíos hasta {@code expirySkewSeconds} antes de
 * su expiración. Un fallo de autenticación del IHCE (HTTP 401) puede invalidar
 * el token con {@link #invalidate()} para forzar su renovación en el reintento.</p>
 *
 * <p>Nunca se registran el token, el client secret ni el cuerpo de la respuesta
 * del endpoint de identidad; solo el resultado de la renovación.</p>
 */
@Component
@ConditionalOnProperty(prefix = "kin.interop", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EntraIdTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(EntraIdTokenProvider.class);

    private final IhceProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final LongSupplier epochSeconds;

    private volatile String cachedToken = "";
    private volatile long tokenExpiresAtEpochSecond;

    @Autowired
    public EntraIdTokenProvider(IhceProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, () -> Instant.now().getEpochSecond());
    }

    EntraIdTokenProvider(IhceProperties properties, ObjectMapper objectMapper, LongSupplier epochSeconds) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.epochSeconds = epochSeconds;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getConnectTimeoutMillis());
        factory.setReadTimeout(properties.getReadTimeoutMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    /**
     * Devuelve un token válido, solicitando uno nuevo si la caché está vacía o
     * el token está por expirar.
     */
    public String getAccessToken() {
        long now = epochSeconds.getAsLong();
        if (hasValidCache(now)) {
            return cachedToken;
        }
        synchronized (this) {
            now = epochSeconds.getAsLong();
            if (hasValidCache(now)) {
                return cachedToken;
            }
            fetchToken(now);
            return cachedToken;
        }
    }

    /** Descarta el token cacheado para forzar su renovación en la próxima llamada. */
    public void invalidate() {
        synchronized (this) {
            cachedToken = "";
            tokenExpiresAtEpochSecond = 0L;
        }
    }

    private boolean hasValidCache(long now) {
        return !cachedToken.isBlank() && now < tokenExpiresAtEpochSecond;
    }

    private void fetchToken(long now) {
        IhceProperties.EntraId entra = properties.getEntraId();
        validateCredentials(entra);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", entra.getClientId());
        form.add("client_secret", entra.getClientSecret());
        if (hasText(entra.getScope())) {
            form.add("scope", entra.getScope());
        }

        try {
            String body = restClient
                    .post()
                    .uri(tokenEndpoint(entra))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(body == null ? "{}" : body);
            String token = root.path("access_token").asText("");
            long expiresIn = root.path("expires_in").asLong(3600);
            if (token.isBlank()) {
                throw new IhceTransportException("Entra ID no devolvió access_token");
            }

            long skew = Math.max(0L, entra.getExpirySkewSeconds());
            long lifetime = Math.max(1L, expiresIn - skew);
            cachedToken = token;
            tokenExpiresAtEpochSecond = now + lifetime;
            log.info("Entra ID: token renovado (validez {}s)", lifetime);
        } catch (IhceTransportException e) {
            throw e;
        } catch (RestClientException e) {
            throw new IhceTransportException("No se pudo obtener el token de Entra ID (HTTP)");
        } catch (Exception e) {
            throw new IhceTransportException("No se pudo obtener el token de Entra ID", e);
        }
    }

    private static void validateCredentials(IhceProperties.EntraId entra) {
        if (!hasText(entra.getClientId()) || !hasText(entra.getClientSecret())) {
            throw new IhceTransportException(
                    "IHCE sin credenciales Entra ID (KIN_INTEROP_IHCE_ENTRA_ID_CLIENT_ID/CLIENT_SECRET)");
        }
        if (!hasText(entra.getTokenEndpoint()) && !hasText(entra.getTenantId())) {
            throw new IhceTransportException(
                    "IHCE sin tenant de Entra ID (KIN_INTEROP_IHCE_ENTRA_ID_TENANT_ID o TOKEN_ENDPOINT)");
        }
    }

    private static String tokenEndpoint(IhceProperties.EntraId entra) {
        if (hasText(entra.getTokenEndpoint())) {
            return entra.getTokenEndpoint();
        }
        return "https://login.microsoftonline.com/" + entra.getTenantId() + "/oauth2/v2.0/token";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
