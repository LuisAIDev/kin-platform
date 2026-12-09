package com.kinplatform.common.ai;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * La IA está apagada por configuración ({@code kin.ai.enabled=false}). Los
 * módulos deterministas (triaje/diferencial) siguen operativos.
 */
public class AiDisabledException extends ResponseStatusException {

    public AiDisabledException() {
        super(HttpStatus.SERVICE_UNAVAILABLE,
                "La IA esta deshabilitada en esta instalacion (kin.ai.enabled=false)");
    }
}
