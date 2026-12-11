package com.kinplatform.kin.interop.adapter.validation;

import com.kinplatform.kin.interop.domain.ValidationResult;
import com.kinplatform.kin.interop.port.FhirValidator;
import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Resource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Validación estructural offline y determinista de Bundles RDA.
 *
 * <p>Comprueba las invariantes mínimas para radicar: tipo de Bundle, al menos
 * una entrada, recursos no nulos, un {@link Patient} con identificador y
 * ausencia de identificadores duplicados. No sustituye la validación oficial
 * contra perfiles RDA: esa implementación puede sustituir a esta detrás del
 * puerto {@link FhirValidator}.</p>
 */
@Component
@ConditionalOnProperty(prefix = "kin.interop", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BasicFhirValidator implements FhirValidator {

    @Override
    public ValidationResult validate(Bundle bundle) {
        if (bundle == null) {
            return ValidationResult.failed("El Bundle FHIR es obligatorio");
        }

        List<String> issues = new ArrayList<>();
        if (bundle.getType() == null) {
            issues.add("Bundle.type es obligatorio");
        }
        if (bundle.getEntry().isEmpty()) {
            issues.add("Bundle.entry no puede estar vacío");
        }

        boolean hasPatient = false;
        List<String> seenIds = new ArrayList<>();
        for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
            Resource resource = entry.getResource();
            if (resource == null) {
                issues.add("Bundle.entry contiene un recurso nulo");
                continue;
            }
            if (resource instanceof Patient) {
                hasPatient = true;
                if (!resource.getIdElement().hasIdPart()) {
                    issues.add("El recurso Patient debe tener id");
                }
            }
            if (resource.getIdElement().hasIdPart()) {
                String resourceId =
                        resource.fhirType() + "/" + resource.getIdElement().getIdPart();
                if (seenIds.contains(resourceId)) {
                    issues.add("Identificador de recurso duplicado: " + resourceId);
                } else {
                    seenIds.add(resourceId);
                }
            }
        }

        if (!hasPatient) {
            issues.add("El Bundle debe incluir un recurso Patient");
        }

        return issues.isEmpty() ? ValidationResult.ok() : ValidationResult.failed(issues);
    }
}
