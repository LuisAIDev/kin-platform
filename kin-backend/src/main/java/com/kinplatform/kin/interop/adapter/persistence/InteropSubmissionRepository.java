package com.kinplatform.kin.interop.adapter.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA de radicaciones al IHCE.
 */
@Repository
public interface InteropSubmissionRepository extends JpaRepository<InteropSubmissionEntity, UUID> {

    List<InteropSubmissionEntity> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
}
