-- ============================================================
-- V87: Registro de radicaciones al IHCE (bounded context kin.interop)
-- Persiste el desenlace de cada envío RDA: acuse (número VIDA), rechazo
-- de negocio, fallo de transporte o rechazo de validación local.
-- No almacena el Bundle ni tokens.
-- ============================================================

CREATE TABLE IF NOT EXISTS interop_submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    correlation_id VARCHAR(100) NOT NULL,
    patient_id UUID,
    encounter_id UUID,
    event_type VARCHAR(50),
    status VARCHAR(20) NOT NULL CHECK (status IN (
        'ACCEPTED', 'REJECTED', 'FAILED', 'VALIDATION_FAILED'
    )),
    numero_vida VARCHAR(64),
    http_status INTEGER,
    message VARCHAR(500),
    observation_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_interop_submissions_patient
    ON interop_submissions(patient_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_interop_submissions_correlation
    ON interop_submissions(correlation_id);
CREATE INDEX IF NOT EXISTS idx_interop_submissions_status
    ON interop_submissions(status);

CREATE TRIGGER trg_interop_submissions_updated BEFORE UPDATE ON interop_submissions
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
