import { z } from 'zod';

export const systemsReviewItemSchema = z.object({
  checked: z.boolean().default(false),
  notes: z.string().max(1000).optional(),
});

export type SystemsReviewItem = z.infer<typeof systemsReviewItemSchema>;

export const systemsReviewSchema = z.object({
  general: systemsReviewItemSchema.default({ checked: false }),
  cardiovascular: systemsReviewItemSchema.default({ checked: false }),
  respiratory: systemsReviewItemSchema.default({ checked: false }),
  digestive: systemsReviewItemSchema.default({ checked: false }),
  genitourinary: systemsReviewItemSchema.default({ checked: false }),
  musculoskeletal: systemsReviewItemSchema.default({ checked: false }),
  neurological: systemsReviewItemSchema.default({ checked: false }),
  endocrine: systemsReviewItemSchema.default({ checked: false }),
  hematological: systemsReviewItemSchema.default({ checked: false }),
  dermatological: systemsReviewItemSchema.default({ checked: false }),
  psychiatric: systemsReviewItemSchema.default({ checked: false }),
  ophthalmological: systemsReviewItemSchema.default({ checked: false }),
  otorhinolaryngological: systemsReviewItemSchema.default({ checked: false }),
  other: systemsReviewItemSchema.default({ checked: false }),
});

export type SystemsReviewData = z.infer<typeof systemsReviewSchema>;

const isValidDateString = (value: string): boolean => !Number.isNaN(new Date(value).getTime());

// El input `datetime-local` devuelve "YYYY-MM-DDTHH:mm" (sin segundos ni zona),
// que `z.string().datetime()` rechaza. Aceptamos ese formato y lo validamos con
// `Date`; la conversión a ISO 8601 (con 'Z') se hace antes de enviar al backend.
const onsetDatetimeSchema = z.preprocess(
  (val) => (val === '' ? undefined : val),
  z
    .string()
    .refine(isValidDateString, 'Fecha y hora de inicio inválida')
    .refine((val) => new Date(val) <= new Date(), 'La fecha de inicio no puede ser futura')
    .optional()
);

// "Episodios previos" llega como NaN cuando el input numérico se vacía
// (`valueAsNumber`), o como string vacío. Ambos casos son "sin valor".
const optionalEpisodesSchema = z.preprocess(
  (val) =>
    val === '' ||
    val === null ||
    val === undefined ||
    (typeof val === 'number' && Number.isNaN(val))
      ? undefined
      : val,
  z.coerce.number().int('Debe ser un número entero').min(0, 'No puede ser negativo').nullable().optional()
);

export const illnessStepSchema = z.object({
  encounterId: z.string().uuid(),
  onsetDatetime: onsetDatetimeSchema,
  evolutionDescription: z.string().max(2000, 'Máximo 2000 caracteres').optional(),
  aggravatingFactors: z.string().max(1000, 'Máximo 1000 caracteres').optional(),
  alleviatingFactors: z.string().max(1000, 'Máximo 1000 caracteres').optional(),
  associatedSymptoms: z.string().max(1000, 'Máximo 1000 caracteres').optional(),
  severitySelfReported: z.number().int().min(1, 'Mínimo 1').max(10, 'Máximo 10').optional(),
  systemsReview: systemsReviewSchema.optional(),
  previousEpisodes: optionalEpisodesSchema,
  previousTreatments: z.string().max(1000, 'Máximo 1000 caracteres').optional(),
  functionalImpact: z.string().max(1000, 'Máximo 1000 caracteres').optional(),
});

export type IllnessStepFormData = z.infer<typeof illnessStepSchema>;

// Convierte un datetime-local (o cualquier fecha parseable) a ISO 8601 UTC,
// que es el formato que espera el backend (`Instant`).
export const toIsoDatetime = (value?: string | null): string | undefined => {
  if (!value) return undefined;
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
};

// Formatea una fecha como valor para un input `datetime-local` en hora local
// (evita el desfase de usar `toISOString()`, que devuelve UTC).
export const toLocalDatetimeInput = (value?: string | Date | null): string => {
  const date = value instanceof Date ? value : value ? new Date(value) : new Date();
  if (Number.isNaN(date.getTime())) return '';
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
};

export const validateOnsetDatetime = (value: string): { valid: boolean; message?: string } => {
  if (!value) return { valid: true };
  const onset = new Date(value);
  if (Number.isNaN(onset.getTime())) {
    return { valid: false, message: 'Fecha y hora de inicio inválida' };
  }
  const now = new Date();
  if (onset > now) {
    return { valid: false, message: 'La fecha de inicio no puede ser futura' };
  }
  return { valid: true };
};