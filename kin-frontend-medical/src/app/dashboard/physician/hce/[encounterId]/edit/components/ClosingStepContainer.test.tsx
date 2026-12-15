import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import ToastProvider from '@/components/ui/ToastProvider';
import { ClosingStepContainer } from './ClosingStepContainer';

const { closeMutate, routerPush, diagnosisState } = vi.hoisted(() => ({
  closeMutate: vi.fn(),
  routerPush: vi.fn(),
  diagnosisState: {
    data: [
      {
        id: 'd1',
        encounterId: 'e1',
        diagnosisType: 'PRINCIPAL',
        cie10Code: 'K59.0',
        cie10Description: 'Constipación',
      },
    ] as unknown[],
  },
}));

vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: routerPush }),
}));

vi.mock('@/lib/hce/hooks', () => ({
  useEncounter: () => ({
    data: {
      id: 'e1',
      patientId: 'p1',
      chiefComplaint: 'Dolor abdominal',
      encounterType: 'OUTPATIENT',
      status: 'IN_PROGRESS',
    },
  }),
  usePatientIdentification: () => ({
    data: {
      firstName: 'Juan',
      lastName: 'Pérez',
      documentNumber: '1234567890',
      eps: 'Sanitas',
    },
  }),
  useAnamnesis: () => ({
    data: { evolutionDescription: 'Dolor de 2 días', severitySelfReported: 5 },
  }),
  usePhysicalExam: () => ({
    data: {
      bpSystolic: 120,
      bpDiastolic: 80,
      heartRate: 72,
      temperature: 36.5,
      spo2: 98,
      weightKg: 70,
      heightCm: 175,
      bmi: 22.9,
    },
  }),
  useDiagnoses: () => ({ data: diagnosisState.data, isLoading: false, refetch: vi.fn() }),
  useTreatmentPlan: () => ({
    data: { conduct: 'OUTPATIENT_TREATMENT', followupPlan: 'Control en 7 días' },
  }),
  useMedicalOrders: () => ({ data: [], isLoading: false }),
  usePatientHistory: () => ({ data: null }),
  useCloseEncounter: () => ({ mutateAsync: closeMutate, isPending: false }),
}));

const props = {
  encounterId: 'e1',
  patientId: 'p1',
  onSave: vi.fn(),
  isDirty: false,
};

function renderContainer() {
  return render(
    <ToastProvider>
      <ClosingStepContainer {...props} />
    </ToastProvider>,
  );
}

describe('ClosingStepContainer', () => {
  beforeEach(() => {
    closeMutate.mockReset();
    closeMutate.mockResolvedValue({});
    routerPush.mockReset();
    diagnosisState.data = [
      {
        id: 'd1',
        encounterId: 'e1',
        diagnosisType: 'PRINCIPAL',
        cie10Code: 'K59.0',
        cie10Description: 'Constipación',
      },
    ];
  });

  it('muestra el resumen cuando hay diagnóstico principal y plan', () => {
    renderContainer();

    expect(screen.getByText('Todos los requisitos cumplidos')).toBeInTheDocument();
    expect(screen.getByText('K59.0 - Constipación')).toBeInTheDocument();
  });

  it('bloquea el cierre si falta el diagnóstico principal', () => {
    diagnosisState.data = [];
    renderContainer();

    expect(screen.getByText('Completa los pasos anteriores')).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: /cerrar y firmar consulta/i }),
    ).not.toBeInTheDocument();
  });

  it('cierra la consulta contra la API y navega al portal médico', async () => {
    renderContainer();

    fireEvent.click(screen.getByRole('button', { name: /cerrar y firmar consulta/i }));
    await waitFor(() => {
      expect(screen.getByText('Confirmar Cierre de Consulta')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /confirmar y firmar/i }));

    await waitFor(() => {
      expect(closeMutate).toHaveBeenCalledTimes(1);
      expect(routerPush).toHaveBeenCalledWith('/dashboard/physician');
    });
  });
});
