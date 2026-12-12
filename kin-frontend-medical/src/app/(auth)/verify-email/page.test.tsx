import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

const nav = vi.hoisted(() => ({
  params: new URLSearchParams(),
  replace: vi.fn(),
  push: vi.fn(),
}));

vi.mock("next/navigation", () => ({
  useSearchParams: () => nav.params,
  useRouter: () => ({ replace: nav.replace, push: nav.push }),
}));

import VerifyEmailPage from "@/app/(auth)/verify-email/page";

describe("VerifyEmailPage", () => {
  beforeEach(() => {
    nav.replace.mockReset();
    nav.push.mockReset();
  });

  it("sin token pero viniendo del registro muestra un mensaje amigable", () => {
    nav.params = new URLSearchParams("registered=1&email=doc%40kin.local");

    render(<VerifyEmailPage />);

    expect(screen.getByText("¡Cuenta creada con éxito!")).toBeInTheDocument();
    expect(screen.getByText("doc@kin.local")).toBeInTheDocument();
    expect(screen.queryByText("Enlace no reconocido")).not.toBeInTheDocument();
  });

  it("sin token ni flujo de registro mantiene el aviso de enlace inválido", () => {
    nav.params = new URLSearchParams("");

    render(<VerifyEmailPage />);

    expect(screen.getByText("Enlace no reconocido")).toBeInTheDocument();
  });

  it("con token redirige a la confirmación", () => {
    nav.params = new URLSearchParams("token=abc123");

    render(<VerifyEmailPage />);

    expect(nav.replace).toHaveBeenCalledWith("/verify-email/confirm?token=abc123");
  });
});
