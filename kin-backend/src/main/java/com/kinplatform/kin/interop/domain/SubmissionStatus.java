package com.kinplatform.kin.interop.domain;

/**
 * Estado de una radicación al IHCE.
 *
 * <ul>
 *   <li>{@link #ACCEPTED}: el IHCE devolvió acuse (eventualmente con número VIDA).</li>
 *   <li>{@link #REJECTED}: el IHCE rechazó el Bundle por reglas de negocio.</li>
 *   <li>{@link #FAILED}: no fue posible completar el envío (red, autenticación o
 *       indisponibilidad tras los reintentos).</li>
 *   <li>{@link #VALIDATION_FAILED}: el Bundle no superó la validación local y no
 *       se envió al IHCE.</li>
 * </ul>
 */
public enum SubmissionStatus {
    ACCEPTED,
    REJECTED,
    FAILED,
    VALIDATION_FAILED
}
