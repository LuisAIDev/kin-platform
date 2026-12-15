import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { WizardLayout } from './layout';

vi.mock('next/navigation', () => ({
  useParams: () => ({ encounterId: 'e1' }),
  useRouter: () => ({ push: vi.fn(), back: vi.fn() }),
}));

vi.mock('@/lib/hce/hooks/useEncounter', () => ({
  useEncounter: () => ({
    data: { id: 'e1', patientId: 'p1', encounterType: 'OUTPATIENT', chiefComplaint: 'Dolor' },
    isLoading: false,
  }),
}));

vi.mock('./components/IdentificationStep', () => ({ IdentificationStep: () => <div>STEP_IDENTIFICACION</div> }));
vi.mock('./components/MotiveStep', () => ({ MotiveStep: () => <div>STEP_MOTIVO</div> }));
vi.mock('./components/IllnessStep', () => ({ IllnessStep: () => <div>STEP_ENFERMEDAD</div> }));
vi.mock('./components/HistoryStep', () => ({ HistoryStep: () => <div>STEP_ANTECEDENTES</div> }));
vi.mock('./components/PhysicalExamStep', () => ({ PhysicalExamStep: () => <div>STEP_EXAMEN</div> }));
vi.mock('./components/DiagnosisPlanStep', () => ({ DiagnosisPlanStep: () => <div>STEP_DX_PLAN</div> }));
vi.mock('./components/ClosingStepContainer', () => ({ ClosingStepContainer: () => <div>STEP_CIERRE</div> }));

describe('WizardLayout - navegación', () => {
  it('desde el paso 7 "Anterior" vuelve al paso 6 (Dx y Plan)', () => {
    render(<WizardLayout />);

    for (let i = 0; i < 6; i += 1) {
      fireEvent.click(screen.getByRole('button', { name: 'Paso siguiente' }));
    }

    expect(screen.getByText('STEP_CIERRE')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Paso anterior' }));

    expect(screen.getByText('STEP_DX_PLAN')).toBeInTheDocument();
    expect(screen.queryByText('STEP_CIERRE')).not.toBeInTheDocument();
  });
});
