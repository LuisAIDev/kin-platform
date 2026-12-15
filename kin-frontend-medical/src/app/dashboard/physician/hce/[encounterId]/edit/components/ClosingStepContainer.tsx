'use client';

import type { FC } from 'react';
import { ClosingStep } from './ClosingStep';
import { useToast } from '@/components/ui/ToastProvider';
import {
  useAnamnesis,
  useCloseEncounter,
  useDiagnoses,
  useEncounter,
  useMedicalOrders,
  usePatientHistory,
  usePatientIdentification,
  usePhysicalExam,
  useTreatmentPlan,
} from '@/lib/hce/hooks';

interface ClosingStepContainerProps {
  encounterId: string;
  patientId?: string;
  onSave: () => void;
  isDirty: boolean;
  className?: string;
}

export const ClosingStepContainer: FC<ClosingStepContainerProps> = ({
  encounterId,
  patientId,
  onSave,
  isDirty,
  className,
}) => {
  const { success, error: toastError } = useToast();
  const { data: encounter } = useEncounter(encounterId);
  const { data: identification } = usePatientIdentification(patientId ?? null);
  const { data: anamnesis } = useAnamnesis(encounterId);
  const { data: physicalExam } = usePhysicalExam(encounterId);
  const { data: diagnoses } = useDiagnoses(encounterId);
  const { data: treatmentPlan } = useTreatmentPlan(encounterId);
  const { data: orders } = useMedicalOrders(encounterId);
  const { data: history } = usePatientHistory(patientId ?? null);
  const closeEncounter = useCloseEncounter(encounterId);

  const diagnosisList = Array.isArray(diagnoses) ? diagnoses : [];
  const principalDiagnosis =
    diagnosisList.find((d) => (d.diagnosisType ?? d.type) === 'PRINCIPAL') ?? null;
  const secondaryDiagnoses = diagnosisList.filter(
    (d) => (d.diagnosisType ?? d.type) !== 'PRINCIPAL',
  );

  const plan = Array.isArray(treatmentPlan) ? treatmentPlan[0] : treatmentPlan;

  const historyCount = history
    ? {
        allergies: history.allergies?.length ?? 0,
        surgeries: history.surgeries?.length ?? 0,
        medications: history.medications?.length ?? 0,
        vaccines: history.vaccines?.length ?? 0,
        familyHistory: history.familyHistory?.length ?? 0,
        toxicHabits: history.toxicHabits?.length ?? 0,
      }
    : undefined;

  const hasPrincipalDiagnosis = !!principalDiagnosis;
  const hasTreatmentPlan = !!plan?.conduct;
  const canClose = hasPrincipalDiagnosis && hasTreatmentPlan;

  const handleCloseEncounter = async () => {
    try {
      await closeEncounter.mutateAsync();
      success('Consulta cerrada correctamente.');
    } catch (err) {
      const message =
        (err as Error)?.message || 'No se pudo cerrar la consulta. Intenta nuevamente.';
      toastError(message);
      throw err;
    }
  };

  return (
    <ClosingStep
      encounterId={encounterId}
      onSave={onSave}
      isDirty={isDirty}
      className={className}
      patientData={
        identification
          ? {
              fullName: `${identification.firstName} ${identification.lastName}`.trim(),
              documentNumber: identification.documentNumber,
              eps: identification.eps ?? '',
            }
          : undefined
      }
      encounterData={
        encounter
          ? {
              chiefComplaint: encounter.chiefComplaint,
              encounterType: encounter.encounterType,
            }
          : undefined
      }
      anamnesisData={
        anamnesis
          ? {
              evolutionDescription: anamnesis.evolutionDescription ?? '',
              severitySelfReported: anamnesis.severitySelfReported ?? 0,
            }
          : undefined
      }
      historyCount={historyCount}
      physicalExamData={
        physicalExam
          ? {
              bpSystolic: physicalExam.bpSystolic,
              bpDiastolic: physicalExam.bpDiastolic,
              heartRate: physicalExam.heartRate,
              temperature: physicalExam.temperature,
              spo2: physicalExam.spo2,
              weightKg: physicalExam.weightKg,
              heightCm: physicalExam.heightCm,
              bmi: physicalExam.bmi,
            }
          : undefined
      }
      diagnosisData={{
        principal: principalDiagnosis
          ? {
              cie10Code: principalDiagnosis.cie10Code,
              cie10Description: principalDiagnosis.cie10Description ?? '',
            }
          : null,
        secondary: secondaryDiagnoses.map((d) => ({
          cie10Code: d.cie10Code,
          cie10Description: d.cie10Description ?? '',
        })),
      }}
      treatmentPlanData={
        plan
          ? {
              conduct: plan.conduct ?? '',
              followupPlan: plan.followupPlan ?? '',
            }
          : undefined
      }
      ordersCount={Array.isArray(orders) ? orders.length : 0}
      canClose={canClose}
      onCloseEncounter={handleCloseEncounter}
    />
  );
};
