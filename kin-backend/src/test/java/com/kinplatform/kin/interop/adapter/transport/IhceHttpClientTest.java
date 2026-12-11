package com.kinplatform.kin.interop.adapter.transport;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import ca.uhn.fhir.context.FhirContext;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.kinplatform.kin.interop.config.IhceProperties;
import com.kinplatform.kin.interop.domain.IhceSubmissionResult;
import java.util.stream.Collectors;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.HumanName;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Patient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class IhceHttpClientTest {

    private static final String TOKEN_PATH = "/oauth2/v2.0/token";
    private static final String BUNDLE_PATH = "/rda/Bundle";

    private WireMockServer server;
    private IhceProperties properties;
    private FhirContext fhirContext;
    private ObjectMapper objectMapper;
    private IhceHttpClient client;

    @BeforeEach
    void setUp() {
        server = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        server.start();

        properties = new IhceProperties();
        properties.setEnabled(true);
        properties.setBaseUrl(server.baseUrl());
        properties.setBundlePath(BUNDLE_PATH);
        properties.setSubscriptionKey("subscription-key");
        properties.setMaxAttempts(3);
        properties.setRetryBackoffMillis(1);

        IhceProperties.EntraId entra = properties.getEntraId();
        entra.setTenantId("tenant-1");
        entra.setClientId("client-1");
        entra.setClientSecret("secret-1");
        entra.setScope("api://ihce/.default");
        entra.setTokenEndpoint(server.baseUrl() + TOKEN_PATH);
        entra.setExpirySkewSeconds(60);

        fhirContext = FhirContext.forR4();
        objectMapper = new ObjectMapper();
        EntraIdTokenProvider tokenProvider = new EntraIdTokenProvider(properties, objectMapper);
        client = new IhceHttpClient(properties, fhirContext, tokenProvider, objectMapper);
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    @Test
    void submitsBundleAndMapsNumeroVida() {
        stubToken("token-A");
        server.stubFor(post(urlEqualTo(BUNDLE_PATH)).willReturn(okJson("{\"numeroVida\":\"VIDA-2026-0001\"}")));

        IhceSubmissionResult result = client.submit(bundle(), "corr-123");

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.status()).isEqualTo(IhceSubmissionResult.Status.ACCEPTED);
        assertThat(result.numeroVida()).isEqualTo("VIDA-2026-0001");
        assertThat(result.httpStatus()).isEqualTo(200);
        assertThat(result.correlationId()).isEqualTo("corr-123");

        server.verify(postRequestedFor(urlEqualTo(BUNDLE_PATH))
                .withHeader("Authorization", equalTo("Bearer token-A"))
                .withHeader("Ocp-Apim-Subscription-Key", equalTo("subscription-key"))
                .withHeader("X-Correlation-Id", equalTo("corr-123"))
                .withHeader("Content-Type", containing("application/fhir+json"))
                .withHeader("Accept", containing("application/fhir+json"))
                .withRequestBody(containing("\"resourceType\":\"Bundle\""))
                .withRequestBody(containing("Pérez")));
    }

    @Test
    void refreshesTokenAndRetriesOnUnauthorized() {
        server.stubFor(post(urlEqualTo(TOKEN_PATH))
                .inScenario("tokens")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(okJson("{\"access_token\":\"token-A\",\"expires_in\":3600}"))
                .willSetStateTo("second"));
        server.stubFor(post(urlEqualTo(TOKEN_PATH))
                .inScenario("tokens")
                .whenScenarioStateIs("second")
                .willReturn(okJson("{\"access_token\":\"token-B\",\"expires_in\":3600}")));

        server.stubFor(post(urlEqualTo(BUNDLE_PATH))
                .withHeader("Authorization", equalTo("Bearer token-A"))
                .willReturn(aResponse().withStatus(401)));
        server.stubFor(post(urlEqualTo(BUNDLE_PATH))
                .withHeader("Authorization", equalTo("Bearer token-B"))
                .willReturn(okJson("{\"numeroVida\":\"VIDA-RETRY\"}")));

        IhceSubmissionResult result = client.submit(bundle(), "corr-401");

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.numeroVida()).isEqualTo("VIDA-RETRY");
        server.verify(2, postRequestedFor(urlEqualTo(TOKEN_PATH)));
        server.verify(2, postRequestedFor(urlEqualTo(BUNDLE_PATH)));
    }

    @Test
    void mapsBusinessRejectionWithoutRetrying() {
        stubToken("token-A");
        server.stubFor(post(urlEqualTo(BUNDLE_PATH))
                .willReturn(aResponse()
                        .withStatus(422)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"codigo\":\"RDA-001\",\"message\":\"Documento rechazado por validación\"}")));

        IhceSubmissionResult result = client.submit(bundle(), "corr-422");

        assertThat(result.status()).isEqualTo(IhceSubmissionResult.Status.REJECTED);
        assertThat(result.isAccepted()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(422);
        assertThat(result.message()).isEqualTo("Documento rechazado por validación");
        server.verify(1, postRequestedFor(urlEqualTo(BUNDLE_PATH)));
        server.verify(1, postRequestedFor(urlEqualTo(TOKEN_PATH)));
    }

    @Test
    void retriesTransientServerErrors() {
        stubToken("token-A");
        server.stubFor(post(urlEqualTo(BUNDLE_PATH))
                .inScenario("bundle")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(503))
                .willSetStateTo("ok"));
        server.stubFor(post(urlEqualTo(BUNDLE_PATH))
                .inScenario("bundle")
                .whenScenarioStateIs("ok")
                .willReturn(okJson("{\"numeroVida\":\"VIDA-TRAS-REINTENTO\"}")));

        IhceSubmissionResult result = client.submit(bundle(), "corr-503");

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.numeroVida()).isEqualTo("VIDA-TRAS-REINTENTO");
        server.verify(2, postRequestedFor(urlEqualTo(BUNDLE_PATH)));
    }

    @Test
    void neverLogsPhiTokensOrSecrets() {
        Logger clientLogger = (Logger) LoggerFactory.getLogger(IhceHttpClient.class);
        Logger tokenLogger = (Logger) LoggerFactory.getLogger(EntraIdTokenProvider.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        clientLogger.addAppender(appender);
        tokenLogger.addAppender(appender);

        try {
            stubToken("token-A");
            server.stubFor(post(urlEqualTo(BUNDLE_PATH)).willReturn(okJson("{\"numeroVida\":\"VIDA-2026-0001\"}")));

            client.submit(bundle(), "corr-phi");
        } finally {
            clientLogger.detachAppender(appender);
            tokenLogger.detachAppender(appender);
            appender.stop();
        }

        String logs =
                appender.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining(" | "));

        assertThat(logs).contains("corr-phi");
        assertThat(logs)
                .doesNotContain("Pérez")
                .doesNotContain("Ana")
                .doesNotContain("1020304050")
                .doesNotContain("token-A")
                .doesNotContain("secret-1")
                .doesNotContain("subscription-key");
    }

    private void stubToken(String token) {
        server.stubFor(post(urlEqualTo(TOKEN_PATH))
                .willReturn(okJson("{\"access_token\":\"" + token + "\",\"expires_in\":3600}")));
    }

    private Bundle bundle() {
        Patient patient = new Patient();
        patient.addIdentifier(new Identifier().setValue("1020304050"));
        patient.addName(new HumanName().setFamily("Pérez").addGiven("Ana"));

        Bundle bundle = new Bundle();
        bundle.setType(Bundle.BundleType.COLLECTION);
        bundle.addEntry().setResource(patient);
        return bundle;
    }
}
