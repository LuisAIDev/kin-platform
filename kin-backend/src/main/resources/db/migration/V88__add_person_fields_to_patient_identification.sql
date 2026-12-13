-- Datos personales que el wizard HCE envía en el Paso 1 (Identificación)
-- y que antes se ignoraban en silencio porque no existían en el DTO/entidad.
ALTER TABLE patient_identification
    ADD COLUMN IF NOT EXISTS first_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS last_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS birth_date DATE;
