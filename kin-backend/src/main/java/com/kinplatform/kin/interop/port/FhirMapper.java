package com.kinplatform.kin.interop.port;

/**
 * Traduce una vista de dominio ({@code S}) a un recurso FHIR ({@code T}).
 *
 * <p>Los mappers deben ser puros y deterministas: la misma entrada produce
 * siempre el mismo recurso, sin I/O ni dependencia de la hora del sistema.</p>
 *
 * @param <S> tipo de la vista de dominio de entrada
 * @param <T> tipo de recurso FHIR de salida
 */
public interface FhirMapper<S, T> {

    T toFhir(S source);
}
