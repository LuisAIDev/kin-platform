package com.kinplatform.kin.interop.domain;

/**
 * Resultado de un envío al IHCE.
 *
 * <p>Nunca transporta el Bundle ni el token: solo el desenlace de negocio, el
 * número VIDA cuando existe y metadatos de correlación.</p>
 *
 * @param status        {@link Status#ACCEPTED} si hubo acuse, {@link Status#REJECTED} si hubo rechazo
 * @param numeroVida    número VIDA del acuse (puede ser {@code null})
 * @param httpStatus    código HTTP devuelto por el IHCE
 * @param correlationId identificador de correlación usado en la petición
 * @param message       descripción corta y saneada del rechazo (puede ser {@code null})
 */
public record IhceSubmissionResult(
        Status status, String numeroVida, int httpStatus, String correlationId, String message) {

    /** Desenlace lógico de la radicación. */
    public enum Status {
        ACCEPTED,
        REJECTED
    }

    public static IhceSubmissionResult accepted(String numeroVida, int httpStatus, String correlationId) {
        return new IhceSubmissionResult(Status.ACCEPTED, numeroVida, httpStatus, correlationId, null);
    }

    public static IhceSubmissionResult rejected(int httpStatus, String correlationId, String message) {
        return new IhceSubmissionResult(Status.REJECTED, null, httpStatus, correlationId, message);
    }

    public boolean isAccepted() {
        return status == Status.ACCEPTED;
    }
}
