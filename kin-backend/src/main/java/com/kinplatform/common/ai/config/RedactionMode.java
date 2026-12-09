package com.kinplatform.common.ai.config;

/**
 * Política de tratamiento de datos antes de enviar un prompt al proveedor.
 *
 * <ul>
 *   <li>{@link #STRUCTURED_ONLY}: los llamadores minimizan (solo datos
 *       estructurados, sin texto libre ni nombres de archivo).</li>
 *   <li>{@link #PSEUDONYMIZE}: se envía el contexto completo, pero el borde de
 *       {@code AIResponder} sustituye identificadores por tokens.</li>
 *   <li>{@link #OFF}: sin minimización ni pseudonimización en el borde.</li>
 * </ul>
 */
public enum RedactionMode {
    STRUCTURED_ONLY,
    PSEUDONYMIZE,
    OFF
}
