package com.kinplatform.test;

import java.util.ArrayList;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.accept.ContentNegotiationManager;
import org.springframework.web.accept.HeaderContentNegotiationStrategy;
import org.springframework.web.context.request.NativeWebRequest;

/**
 * Utilidades para tests de controladores con MockMvc en modo standalone.
 *
 * <p>El classpath del proyecto incluye {@code jackson-dataformat-xml}, por lo que
 * un {@link MockMvcBuilders#standaloneSetup(Object...)} sin cabecera
 * {@code Accept} negocia la respuesta como XML. Los tests de controlador de este
 * proyecto esperan JSON, así que si la petición no trae {@code Accept} (o trae
 * {@code *&#47;*}) se prioriza {@code application/json}, dejando el resto de tipos
 * aceptados como fallback para endpoints que producen PDF, binarios, SSE, etc.
 * Un {@code Accept} explícito (p. ej. {@code text/event-stream}) se respeta tal
 * cual.</p>
 */
public final class MockMvcSupport {

    private static final HeaderContentNegotiationStrategy HEADER_NEGOTIATION = new HeaderContentNegotiationStrategy();

    private MockMvcSupport() {}

    public static StandaloneMockMvcBuilder standalone(Object... controllers) {
        return MockMvcBuilders.standaloneSetup(controllers)
                .setContentNegotiationManager(new ContentNegotiationManager(MockMvcSupport::resolveMediaTypes));
    }

    private static List<MediaType> resolveMediaTypes(NativeWebRequest request)
            throws HttpMediaTypeNotAcceptableException {
        List<MediaType> accepted = HEADER_NEGOTIATION.resolveMediaTypes(request);
        if (accepted.isEmpty() || accepted.contains(MediaType.ALL)) {
            List<MediaType> withJson = new ArrayList<>(accepted.size() + 1);
            withJson.add(MediaType.APPLICATION_JSON);
            withJson.addAll(accepted);
            return withJson;
        }
        return accepted;
    }
}
