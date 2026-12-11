package com.kinplatform.kin.interop.port;

/**
 * Falla de infraestructura al comunicarse con el IHCE.
 *
 * <p>No incluye cuerpos de respuesta ni credenciales para no filtrar PHI ni
 * secretos en trazas o logs.</p>
 */
public class IhceTransportException extends RuntimeException {

    public IhceTransportException(String message) {
        super(message);
    }

    public IhceTransportException(String message, Throwable cause) {
        super(message, cause);
    }
}
