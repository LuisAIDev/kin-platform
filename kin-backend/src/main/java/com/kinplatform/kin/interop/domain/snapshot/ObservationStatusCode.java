package com.kinplatform.kin.interop.domain.snapshot;

/** Estado de una observación clínica, independiente del estándar FHIR. */
public enum ObservationStatusCode {
    REGISTERED,
    PRELIMINARY,
    FINAL,
    AMENDED,
    CORRECTED,
    CANCELLED,
    ENTERED_IN_ERROR,
    UNKNOWN
}
