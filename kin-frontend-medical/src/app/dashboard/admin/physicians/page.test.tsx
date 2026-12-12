import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { beforeEach, describe, expect, it, vi } from "vitest";
import ToastProvider from "@/components/ui/ToastProvider";

vi.mock("@/services/adminMedical", () => ({
  medicalAdminService: {
    metrics: vi.fn(),
    users: vi.fn(),
    pendingPhysicians: vi.fn(),
    approvePhysician: vi.fn(),
    rejectPhysician: vi.fn(),
  },
}));

import { medicalAdminService } from "@/services/adminMedical";
import AdminPhysiciansPage from "@/app/dashboard/admin/physicians/page";

const PENDING = [
  {
    id: "u1",
    email: "medico.prueba@kin.local",
    fullName: "Dr. Gregory House",
    role: "PHYSICIAN",
    licenseNumber: "CED-123",
    specialty: "Diagnóstico",
    country: "México",
    phone: null,
    createdAt: "2026-01-02T10:00:00Z",
  },
];

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <AdminPhysiciansPage />
      </ToastProvider>
    </QueryClientProvider>,
  );
}

describe("AdminPhysiciansPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("lista los médicos pendientes y los aprueba", async () => {
    (medicalAdminService.pendingPhysicians as ReturnType<typeof vi.fn>).mockResolvedValue(PENDING);
    (medicalAdminService.approvePhysician as ReturnType<typeof vi.fn>).mockResolvedValue(undefined);

    renderPage();

    await waitFor(() =>
      expect(screen.getByText("Dr. Gregory House")).toBeInTheDocument(),
    );

    const user = userEvent.setup();
    await user.click(screen.getByRole("button", { name: "Aprobar" }));

    await waitFor(() =>
      expect(medicalAdminService.approvePhysician).toHaveBeenCalledWith("u1"),
    );
  });

  it("permite rechazar con un motivo", async () => {
    (medicalAdminService.pendingPhysicians as ReturnType<typeof vi.fn>).mockResolvedValue(PENDING);
    (medicalAdminService.rejectPhysician as ReturnType<typeof vi.fn>).mockResolvedValue(undefined);

    renderPage();

    await waitFor(() =>
      expect(screen.getByText("Dr. Gregory House")).toBeInTheDocument(),
    );

    const user = userEvent.setup();
    await user.click(screen.getByRole("button", { name: "Rechazar" }));
    await user.type(
      screen.getByLabelText("Motivo del rechazo (opcional)"),
      "Cédula ilegible",
    );
    await user.click(screen.getByRole("button", { name: "Confirmar" }));

    await waitFor(() =>
      expect(medicalAdminService.rejectPhysician).toHaveBeenCalledWith(
        "u1",
        "Cédula ilegible",
      ),
    );
  });

  it("muestra el estado vacío cuando no hay solicitudes", async () => {
    (medicalAdminService.pendingPhysicians as ReturnType<typeof vi.fn>).mockResolvedValue([]);

    renderPage();

    await waitFor(() =>
      expect(screen.getByText("Sin solicitudes pendientes")).toBeInTheDocument(),
    );
  });
});
