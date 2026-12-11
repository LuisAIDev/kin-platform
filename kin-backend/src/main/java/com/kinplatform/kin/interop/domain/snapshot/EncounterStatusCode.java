package com.kinplatform.kin.interop.domain.snapshot;

/** Estado de un encuentro clínico, independiente del estándar FHIR. */
public enum EncounterStatusCode {
    PLANNED,
    ARRIVED,
    TRIAGED,
    IN_PROGRESS,
    ONLEAVE,
    FINISHED,
    CANCELLED,
    ENTERED_IN_ERROR,
    UNKNOWN
}
