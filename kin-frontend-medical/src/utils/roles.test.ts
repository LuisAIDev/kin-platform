import { describe, expect, it } from "vitest";
import { canAccessPath, homePathForRole, isMedicalAdmin } from "@/utils/roles";

describe("roles — panel de administración médica", () => {
  it("ADMIN accede a las rutas /dashboard/admin/**", () => {
    expect(canAccessPath({ role: "ADMIN" }, "/dashboard/admin")).toBe(true);
    expect(canAccessPath({ role: "ADMIN" }, "/dashboard/admin/physicians")).toBe(true);
    expect(canAccessPath({ role: "ADMIN" }, "/dashboard/admin/users")).toBe(true);
  });

  it("un médico o paciente sin capacidad de admin NO accede al panel", () => {
    expect(
      canAccessPath({ role: "PHYSICIAN", physicianCapability: true }, "/dashboard/admin"),
    ).toBe(false);
    expect(canAccessPath({ role: "PATIENT" }, "/dashboard/admin/users")).toBe(false);
    expect(canAccessPath({ role: "FREE" }, "/dashboard/admin")).toBe(false);
  });

  it("el admin aterriza en su panel (aunque también sea médico)", () => {
    expect(homePathForRole({ role: "ADMIN", physicianCapability: true })).toBe(
      "/dashboard/admin",
    );
    expect(homePathForRole({ role: "PHYSICIAN", physicianCapability: true })).toBe(
      "/dashboard/physician",
    );
    expect(homePathForRole({ role: "PATIENT" })).toBe("/dashboard/patient");
  });

  it("prepara la Fase 2: la capacidad medicalAdmin también habilita el panel", () => {
    expect(isMedicalAdmin({ role: "FREE", medicalAdmin: true })).toBe(true);
    expect(isMedicalAdmin({ role: "FREE" })).toBe(false);
    expect(canAccessPath({ role: "FREE", medicalAdmin: true }, "/dashboard/admin")).toBe(true);
  });
});
