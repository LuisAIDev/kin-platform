import { describe, expect, it } from "vitest";
import { registrationSuccessPath } from "@/utils/registration";

describe("registrationSuccessPath", () => {
  it("paciente: envía a la pantalla de revisar correo (sin token)", () => {
    expect(registrationSuccessPath("paciente@kin.local")).toBe(
      "/check-email?email=paciente%40kin.local",
    );
  });

  it("médico: incluye pending=1 para reflejar la revisión de cédula", () => {
    expect(registrationSuccessPath("medico@kin.local", { pending: true })).toBe(
      "/check-email?email=medico%40kin.local&pending=1",
    );
  });

  it("nunca apunta a /verify-email (eso requiere token)", () => {
    expect(registrationSuccessPath("x@y.com")).not.toContain("/verify-email");
    expect(registrationSuccessPath("x@y.com", { pending: true })).not.toContain("/verify-email");
  });
});
