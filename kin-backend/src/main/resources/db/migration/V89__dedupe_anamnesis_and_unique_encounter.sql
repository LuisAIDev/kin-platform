-- Una sola anamnesis por encuentro.
-- 1) Limpiar duplicados históricos dejando el registro más reciente de cada
--    encounter_id (desempate estable por created_at e id).
-- 2) Añadir el UNIQUE que lo garantiza de ahora en adelante.

WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY encounter_id
               ORDER BY updated_at DESC NULLS LAST,
                        created_at DESC NULLS LAST,
                        id DESC
           ) AS rn
    FROM anamnesis
)
DELETE FROM anamnesis a
USING ranked r
WHERE a.id = r.id
  AND r.rn > 1;

ALTER TABLE anamnesis
    ADD CONSTRAINT uq_anamnesis_encounter_id UNIQUE (encounter_id);
