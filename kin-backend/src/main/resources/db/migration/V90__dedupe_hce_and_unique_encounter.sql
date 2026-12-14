-- HCE: eliminar duplicados por encounter_id y garantizar 1:1 donde aplica.
--
-- Tablas 1:1 con el encuentro:
--   * physical_exam      (un examen físico por encuentro)
--   * treatment_plans    (un plan de manejo por encuentro)
--
-- `diagnoses` es 1:N (principal + secundarios/comorbilidades). No se puede
-- poner UNIQUE(encounter_id) sin romper el modelo clínico; en su lugar se
-- garantiza UN solo PRINCIPAL ACTIVO por encuentro con un índice parcial.

-- ============================================================
-- 1) physical_exam: dejar el más reciente por encounter_id
-- ============================================================
WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY encounter_id
               ORDER BY updated_at DESC NULLS LAST,
                        created_at DESC NULLS LAST,
                        id DESC
           ) AS rn
    FROM physical_exam
)
DELETE FROM physical_exam p
USING ranked r
WHERE p.id = r.id
  AND r.rn > 1;

ALTER TABLE physical_exam
    ADD CONSTRAINT uq_physical_exam_encounter_id UNIQUE (encounter_id);

-- ============================================================
-- 2) treatment_plans: reasignar órdenes al plan conservado y deduplicar
-- ============================================================
WITH ranked AS (
    SELECT id,
           FIRST_VALUE(id) OVER (
               PARTITION BY encounter_id
               ORDER BY updated_at DESC NULLS LAST,
                        created_at DESC NULLS LAST,
                        id DESC
           ) AS keep_id,
           ROW_NUMBER() OVER (
               PARTITION BY encounter_id
               ORDER BY updated_at DESC NULLS LAST,
                        created_at DESC NULLS LAST,
                        id DESC
           ) AS rn
    FROM treatment_plans
)
UPDATE medical_orders m
SET treatment_plan_id = r.keep_id
FROM ranked r
WHERE m.treatment_plan_id = r.id
  AND r.rn > 1;

WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY encounter_id
               ORDER BY updated_at DESC NULLS LAST,
                        created_at DESC NULLS LAST,
                        id DESC
           ) AS rn
    FROM treatment_plans
)
DELETE FROM treatment_plans t
USING ranked r
WHERE t.id = r.id
  AND r.rn > 1;

ALTER TABLE treatment_plans
    ADD CONSTRAINT uq_treatment_plans_encounter_id UNIQUE (encounter_id);

-- ============================================================
-- 3) diagnoses: un solo PRINCIPAL ACTIVO por encuentro (índice parcial)
--    Los duplicados antiguos se degradan a SECUNDARIO (no se borran datos).
-- ============================================================
WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY encounter_id
               ORDER BY updated_at DESC NULLS LAST,
                        created_at DESC NULLS LAST,
                        id DESC
           ) AS rn
    FROM diagnoses
    WHERE diagnosis_type = 'PRINCIPAL'
      AND status = 'ACTIVE'
)
UPDATE diagnoses d
SET diagnosis_type = 'SECUNDARIO'
FROM ranked r
WHERE d.id = r.id
  AND r.rn > 1;

CREATE UNIQUE INDEX uq_diagnoses_principal_active_per_encounter
    ON diagnoses (encounter_id)
    WHERE diagnosis_type = 'PRINCIPAL'
      AND status = 'ACTIVE';
