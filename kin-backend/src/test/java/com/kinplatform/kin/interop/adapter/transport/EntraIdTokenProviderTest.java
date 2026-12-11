package com.kinplatform.kin.interop.adapter.transport;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.kinplatform.kin.interop.config.IhceProperties;
import com.kinplatform.kin.interop.port.IhceTransportException;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EntraIdTokenProviderTest {

    private static final String TOKEN_PATH = "/tenant-1/oauth2/v2.0/token";

    private WireMockServer server;
    private IhceProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        server = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        server.start();
        properties = new IhceProperties();
        IhceProperties ihce = properties;
        ihce.setEnabled(true);
        ihce.setBaseUrl(server.baseUrl());
        ihce.setSubscriptionKey("subscription-key");

        IhceProperties.EntraId entra = ihce.getEntraId();
        entra.setTenantId("tenant-1");
        entra.setClientId("client-1");
        entra.setClientSecret("secret-1");
        entra.setScope("api://ihce/.default");
        entra.setTokenEndpoint(server.baseUrl() + TOKEN_PATH);
        entra.setExpirySkewSeconds(60);
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    @Test
    void obtainsAndCachesToken() {
        server.stubFor(
                post(urlEqualTo(TOKEN_PATH)).willReturn(okJson("{\"access_token\":\"token-A\",\"expires_in\":3600}")));

        EntraIdTokenProvider provider = new EntraIdTokenProvider(properties, objectMapper);

        assertThat(provider.getAccessToken()).isEqualTo("token-A");
        assertThat(provider.getAccessToken()).isEqualTo("token-A");

        server.verify(1, postRequestedFor(urlEqualTo(TOKEN_PATH)));
        server.verify(
                postRequestedFor(urlEqualTo(TOKEN_PATH)).withRequestBody(containing("grant_type=client_credentials")));
        server.verify(postRequestedFor(urlEqualTo(TOKEN_PATH)).withRequestBody(containing("client_id=client-1")));
        server.verify(postRequestedFor(urlEqualTo(TOKEN_PATH)).withRequestBody(containing("client_secret=secret-1")));
    }

    @Test
    void refreshesTokenWhenExpired() {
        server.stubFor(post(urlEqualTo(TOKEN_PATH))
                .inScenario("tokens")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(okJson("{\"access_token\":\"token-A\",\"expires_in\":3600}"))
                .willSetStateTo("second"));
        server.stubFor(post(urlEqualTo(TOKEN_PATH))
                .inScenario("tokens")
                .whenScenarioStateIs("second")
                .willReturn(okJson("{\"access_token\":\"token-B\",\"expires_in\":3600}")));

        AtomicLong clock = new AtomicLong(1_000L);
        EntraIdTokenProvider provider = new EntraIdTokenProvider(properties, objectMapper, clock::get);

        assertThat(provider.getAccessToken()).isEqualTo("token-A");
        clock.addAndGet(4_000L);
        assertThat(provider.getAccessToken()).isEqualTo("token-B");

        server.verify(2, postRequestedFor(urlEqualTo(TOKEN_PATH)));
    }

    @Test
    void invalidateForcesRefresh() {
        server.stubFor(post(urlEqualTo(TOKEN_PATH))
                .inScenario("invalidate")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(okJson("{\"access_token\":\"token-A\",\"expires_in\":3600}"))
                .willSetStateTo("second"));
        server.stubFor(post(urlEqualTo(TOKEN_PATH))
                .inScenario("invalidate")
                .whenScenarioStateIs("second")
                .willReturn(okJson("{\"access_token\":\"token-B\",\"expires_in\":3600}")));

        EntraIdTokenProvider provider = new EntraIdTokenProvider(properties, objectMapper);

        assertThat(provider.getAccessToken()).isEqualTo("token-A");
        provider.invalidate();
        assertThat(provider.getAccessToken()).isEqualTo("token-B");
    }

    @Test
    void failsWithoutCredentials() {
        properties.getEntraId().setClientId("");
        EntraIdTokenProvider provider = new EntraIdTokenProvider(properties, objectMapper);

        assertThatThrownBy(provider::getAccessToken)
                .isInstanceOf(IhceTransportException.class)
                .hasMessageContaining("KIN_INTEROP_IHCE_ENTRA_ID_CLIENT_ID");
    }
}
