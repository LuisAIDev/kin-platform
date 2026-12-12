import { api } from "./api";
import type { PendingPhysician } from "./adminUsers";
import type { PageResponse } from "@/types";

/** Tarjetas de resumen del panel de administración médica. */
export interface MedicalMetrics {
  totalPatients: number;
  totalPhysicians: number;
  activeAppointments: number;
  pendingVerifications: number;
}

/** Persona de la vertical médica (rol persona + capacidades derivadas). */
export interface MedicalUser {
  id: string;
  email: string;
  fullName: string;
  role: string | null;
  licenseNumber: string | null;
  specialty: string | null;
  country: string | null;
  verificationStatus: string | null;
  emailVerified: boolean;
  active: boolean;
  patientCapability: boolean;
  physicianCapability: boolean;
  createdAt: string;
}

export interface MedicalUserFilters {
  role?: string;
  status?: string;
  capability?: string;
  q?: string;
  page?: number;
  size?: number;
}

/**
 * Cliente del panel de administración de la vertical médica.
 * Habla con `/api/v1/medical-admin/**` (superficie dedicada, separada de
 * Empresas). En Fase 1 el backend concede acceso al rol global ADMIN.
 */
export const medicalAdminService = {
  metrics: () => api.get<MedicalMetrics>("/medical-admin/metrics/summary"),

  users: (filters: MedicalUserFilters = {}) => {
    const params = new URLSearchParams();
    if (filters.role) params.set("role", filters.role);
    if (filters.status) params.set("status", filters.status);
    if (filters.capability) params.set("capability", filters.capability);
    if (filters.q?.trim()) params.set("q", filters.q.trim());
    params.set("page", String(filters.page ?? 0));
    params.set("size", String(filters.size ?? 20));
    return api.get<PageResponse<MedicalUser>>(`/medical-admin/users?${params.toString()}`);
  },

  pendingPhysicians: () =>
    api.get<PendingPhysician[]>("/medical-admin/physicians/pending"),

  approvePhysician: (userId: string) =>
    api.post<void>(`/medical-admin/physicians/${userId}/approve`, {}),

  rejectPhysician: (userId: string, reason?: string) =>
    api.post<void>(`/medical-admin/physicians/${userId}/reject`, {
      reason: reason ?? null,
    }),
};
