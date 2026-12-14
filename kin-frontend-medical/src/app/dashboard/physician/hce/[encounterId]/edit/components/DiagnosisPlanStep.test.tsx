import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { DiagnosisPlanStep } from './DiagnosisPlanStep';

const { mutateAsync, createDiagnosis, createPlan } = vi.hoisted(() => ({
  mutateAsync: vi.fn(),
  createDiagnosis: vi.fn(),
  createPlan: vi.fn(),
}));

vi.mock('@/lib/hce/hooks', () => ({
  useDiagnoses: () => ({ data: [], isLoading: false, refetch: vi.fn() }),
  useTreatmentPlan: () => ({ data: null, isLoading: false }),
  useMedicalOrders: () => ({ data: [], isLoading: false }),
  useCreateMedicalOrder: () => ({ mutateAsync, isPending: false }),
  useCreateDiagnosis: () => ({ mutateAsync: createDiagnosis, isPending: false }),
  useCreateTreatmentPlan: () => ({ mutateAsync: createPlan, isPending: false }),
}));

const props = {
  encounterId: '123e4567-e89b-12d3-a456-426614174000',
  onSave: vi.fn(),
  isDirty: false,
};

describe('DiagnosisPlanStep - Nueva Orden Médica', () => {
  beforeEach(() => {
    mutateAsync.mockReset();
    mutateAsync.mockResolvedValue({});
    createDiagnosis.mockReset();
    createDiagnosis.mockResolvedValue({});
    createPlan.mockReset();
    createPlan.mockResolvedValue({});
  });

  it('no deja el overlay montado cuando el modal está cerrado', () => {
    render(<DiagnosisPlanStep {...props} />);

    expect(screen.queryByText('Nueva Orden Médica')).not.toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('abre y cierra el modal con Cancelar', async () => {
    render(<DiagnosisPlanStep {...props} />);

    fireEvent.click(screen.getByRole('button', { name: /Agregar Orden/ }));
    expect(await screen.findByText('Nueva Orden Médica')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Cancelar/ }));
    await waitFor(() => {
      expect(screen.queryByText('Nueva Orden Médica')).not.toBeInTheDocument();
    });
  });

  it('al guardar cierra el modal (no se queda congelado)', async () => {
    render(<DiagnosisPlanStep {...props} />);

    fireEvent.click(screen.getByRole('button', { name: /Agregar Orden/ }));
    expect(await screen.findByText('Nueva Orden Médica')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Guardar' }));

    await waitFor(() => {
      expect(mutateAsync).toHaveBeenCalledTimes(1);
      expect(screen.queryByText('Nueva Orden Médica')).not.toBeInTheDocument();
    });
  });

  it('guarda el diagnóstico contra la API y cierra el modal', async () => {
    render(<DiagnosisPlanStep {...props} />);

    fireEvent.click(screen.getByRole('button', { name: /Agregar Diagnóstico/ }));
    expect(await screen.findByText('Nuevo Diagnóstico')).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText('K59.0, J18.9...'), {
      target: { value: 'I10' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Guardar' }));

    await waitFor(() => {
      expect(createDiagnosis).toHaveBeenCalledTimes(1);
    });

    expect(createDiagnosis.mock.calls[0][0]).toMatchObject({
      encounterId: props.encounterId,
      cie10Code: 'I10',
      diagnosisType: 'SECUNDARIO',
    });

    await waitFor(() => {
      expect(screen.queryByText('Nuevo Diagnóstico')).not.toBeInTheDocument();
    });
  });

  it('guarda el plan de manejo contra la API', async () => {
    render(<DiagnosisPlanStep {...props} />);

    fireEvent.click(screen.getByRole('button', { name: 'Guardar Plan' }));

    await waitFor(() => {
      expect(createPlan).toHaveBeenCalledTimes(1);
    });

    expect(createPlan.mock.calls[0][0]).toMatchObject({
      encounterId: props.encounterId,
      conduct: 'OUTPATIENT_TREATMENT',
      prognosis: 'GOOD',
    });
  });
});
