import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { DiagnosisPlanStep } from './DiagnosisPlanStep';

const { mutateAsync } = vi.hoisted(() => ({ mutateAsync: vi.fn() }));

vi.mock('@/lib/hce/hooks', () => ({
  useDiagnoses: () => ({ data: [], isLoading: false, refetch: vi.fn() }),
  useTreatmentPlan: () => ({ data: null, isLoading: false }),
  useMedicalOrders: () => ({ data: [], isLoading: false }),
  useCreateMedicalOrder: () => ({ mutateAsync, isPending: false }),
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
});
