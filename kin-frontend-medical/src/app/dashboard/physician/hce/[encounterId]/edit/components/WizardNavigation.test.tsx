import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { WizardNavigation } from './WizardNavigation';

const baseProps = {
  currentStep: 'identification' as const,
  totalSteps: 7,
  currentStepIndex: 0,
  onPrevious: vi.fn(),
  onNext: vi.fn(),
  onFinish: vi.fn(),
  isSubmitting: false,
  canProceed: false,
  isLastStep: false,
};

describe('WizardNavigation', () => {
  it('mantiene "Siguiente" habilitado aunque el paso no esté guardado (canProceed=false)', () => {
    const onNext = vi.fn();
    render(<WizardNavigation {...baseProps} onNext={onNext} />);

    const next = screen.getByRole('button', { name: 'Paso siguiente' });
    expect(next).toBeEnabled();

    fireEvent.click(next);
    expect(onNext).toHaveBeenCalledTimes(1);
  });

  it('deshabilita "Siguiente" mientras se está enviando', () => {
    render(<WizardNavigation {...baseProps} isSubmitting />);

    expect(screen.getByRole('button', { name: 'Paso siguiente' })).toBeDisabled();
  });

  it('en el último paso mantiene "Cerrar consulta" sujeto a canProceed', () => {
    render(<WizardNavigation {...baseProps} currentStepIndex={6} isLastStep />);

    expect(screen.getByRole('button', { name: 'Finalizar y cerrar consulta' })).toBeDisabled();
  });

  it('en el último paso "Anterior" está habilitado y navega hacia atrás', () => {
    const onPrevious = vi.fn();
    render(
      <WizardNavigation
        {...baseProps}
        currentStepIndex={6}
        currentStep="closing"
        isLastStep
        onPrevious={onPrevious}
      />
    );

    const previous = screen.getByRole('button', { name: 'Paso anterior' });
    expect(previous).toBeEnabled();

    fireEvent.click(previous);
    expect(onPrevious).toHaveBeenCalledTimes(1);
  });

  it('mantiene "Anterior" habilitado aunque se esté enviando y navega hacia atrás', () => {
    const onPrevious = vi.fn();
    render(
      <WizardNavigation
        {...baseProps}
        currentStepIndex={5}
        currentStep="diagnosisPlan"
        isSubmitting
        onPrevious={onPrevious}
      />
    );

    const previous = screen.getByRole('button', { name: 'Paso anterior' });
    expect(previous).toBeEnabled();

    fireEvent.click(previous);
    expect(onPrevious).toHaveBeenCalledTimes(1);
  });
});
