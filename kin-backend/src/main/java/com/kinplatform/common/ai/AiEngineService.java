package com.kinplatform.common.ai;

import com.kinplatform.common.ai.config.AiProperties;
import com.kinplatform.common.ai.config.RedactionMode;
import com.kinplatform.common.ai.provider.ProviderRouter;
import com.kinplatform.common.ai.redaction.PhiRedactor;
import com.kinplatform.common.context.Message;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador del puerto {@link AIResponder} sobre el router de proveedores de IA.
 *
 * <p>Recibe una petición ya resuelta y solo enruta la petición al proveedor,
 * aplicando el fallback de indisponibilidad. Es el único borde por el que salen
 * todas las peticiones, por lo que aquí se aplica el kill-switch global
 * ({@code kin.ai.enabled}) y la pseudonimización ({@code PSEUDONYMIZE}).</p>
 */
@Service
public class AiEngineService implements AIResponder {

    private static final Logger log = LoggerFactory.getLogger(AiEngineService.class);
    private static final String AI_UNAVAILABLE_MESSAGE =
            "Estoy teniendo dificultades temporales para conectarme con mi motor de IA. Por favor, intentá de nuevo en unos segundos.";

    private final ProviderRouter providerRouter;
    private final AiProperties properties;
    private final PhiRedactor phiRedactor;

    public AiEngineService(ProviderRouter providerRouter, AiProperties properties, PhiRedactor phiRedactor) {
        this.providerRouter = providerRouter;
        this.properties = properties;
        this.phiRedactor = phiRedactor;
    }

    @Override
    public String respond(AIRequest request) {
        requireAiEnabled();
        AIRequest effective = redactIfConfigured(request);
        log.info(
                "=== CALLING AI PROVIDER === historySize={}",
                effective.history() != null ? effective.history().size() : 0);
        var response = providerRouter.routeBlocking(
                effective.history(), effective.userMessage(), effective.systemPrompt());
        if (response == null || response.isBlank()) {
            log.warn("=== ALL PROVIDERS FAILED === returning unavailable message");
            return AI_UNAVAILABLE_MESSAGE;
        }
        return response;
    }

    @Override
    public Flux<String> respondStream(AIRequest request) {
        requireAiEnabled();
        AIRequest effective = redactIfConfigured(request);
        log.info(
                "=== CALLING AI PROVIDER STREAM === historySize={}",
                effective.history() != null ? effective.history().size() : 0);
        return providerRouter
                .routeStream(effective.history(), effective.userMessage(), effective.systemPrompt())
                .switchIfEmpty(Mono.fromCallable(() -> {
                    log.warn("=== STREAM ALL PROVIDERS FAILED ===");
                    return AI_UNAVAILABLE_MESSAGE;
                }));
    }

    private void requireAiEnabled() {
        if (!properties.isEnabled()) {
            log.warn("=== AI DISABLED (kin.ai.enabled=false) === peticion bloqueada");
            throw new AiDisabledException();
        }
    }

    private AIRequest redactIfConfigured(AIRequest request) {
        AiProperties.Redaction redaction = properties.getRedaction();
        if (redaction == null
                || !redaction.isEnabled()
                || redaction.getMode() != RedactionMode.PSEUDONYMIZE
                || phiRedactor == null) {
            return request;
        }
        List<Message> history = request.history() == null
                ? null
                : request.history().stream()
                        .map(m -> new Message(m.role(), phiRedactor.redact(m.content())))
                        .toList();
        return new AIRequest(
                history,
                phiRedactor.redact(request.userMessage()),
                phiRedactor.redact(request.systemPrompt()));
    }
}
