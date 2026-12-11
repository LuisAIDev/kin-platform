package com.kinplatform.kin.interop.domain;

import java.util.List;

/**
 * Resultado de la validación estructural de un Bundle FHIR.
 *
 * @param valid  {@code true} si el Bundle cumple las reglas estructurales
 * @param issues problemas encontrados (lista vacía cuando {@code valid} es {@code true})
 */
public record ValidationResult(boolean valid, List<String> issues) {

    public ValidationResult {
        issues = issues == null ? List.of() : List.copyOf(issues);
    }

    public static ValidationResult ok() {
        return new ValidationResult(true, List.of());
    }

    public static ValidationResult failed(List<String> issues) {
        return new ValidationResult(false, issues);
    }

    public static ValidationResult failed(String issue) {
        return new ValidationResult(false, List.of(issue));
    }
}
