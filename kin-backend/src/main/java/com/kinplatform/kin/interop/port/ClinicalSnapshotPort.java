package com.kinplatform.kin.interop.port;

import com.kinplatform.kin.interop.domain.snapshot.ClinicalRecordSnapshot;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de entrada que obtiene una instantánea clínica agnóstica del estándar
 * a partir del modelo interno de {@code kin.health.*}.
 *
 * <p>El adaptador de entrada (ACL) resuelve el paciente, el último encuentro y
 * el último triaje conocido y los proyecta a {@link ClinicalRecordSnapshot},
 * sin exponer entidades JPA al núcleo de interoperabilidad.</p>
 */
public interface ClinicalSnapshotPort {

    /**
     * Construye la instantánea clínica más reciente de un paciente.
     *
     * @param patientId identificador del paciente (usuario de la vertical Salud)
     * @return la instantánea si el paciente existe; vacío en caso contrario
     */
    Optional<ClinicalRecordSnapshot> loadByPatient(UUID patientId);
}
