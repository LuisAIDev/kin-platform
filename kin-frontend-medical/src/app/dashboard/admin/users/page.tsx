"use client";

import { useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { medicalAdminService } from "@/services/adminMedical";
import { useDebounce } from "@/hooks/useDebounce";
import Skeleton from "@/components/ui/Skeleton";
import ErrorState from "@/components/ui/ErrorState";
import EmptyState from "@/components/ui/EmptyState";

function formatDate(iso: string | null) {
  if (!iso) return "—";
  return new Date(iso).toLocaleDateString("es-ES", {
    day: "numeric",
    month: "short",
    year: "numeric",
  });
}

function VerificationBadge({ status }: { status: string | null }) {
  if (status === "PENDING") {
    return (
      <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-amber-700">
        Pendiente
      </span>
    );
  }
  if (status === "REJECTED") {
    return (
      <span className="rounded-full bg-red-100 px-2.5 py-0.5 text-xs font-bold text-red-700">
        Rechazado
      </span>
    );
  }
  if (status === "APPROVED") {
    return (
      <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-700">
        Aprobado
      </span>
    );
  }
  return <span className="text-xs text-neutral-400">—</span>;
}

const ROLE_OPTIONS = ["PATIENT", "PHYSICIAN", "FREE", "PREMIUM", "FACILITADOR"];
const STATUS_OPTIONS = ["PENDING", "APPROVED", "REJECTED"];

export default function AdminUsersPage() {
  const [q, setQ] = useState("");
  const [role, setRole] = useState("");
  const [capability, setCapability] = useState("");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const debouncedQ = useDebounce(q, 350);

  const usersQuery = useQuery({
    queryKey: ["medical-admin", "users", { role, capability, status, q: debouncedQ, page }],
    queryFn: () =>
      medicalAdminService.users({
        role: role || undefined,
        capability: capability || undefined,
        status: status || undefined,
        q: debouncedQ || undefined,
        page,
        size: 20,
      }),
    placeholderData: keepPreviousData,
  });

  const updateFilter = (setter: (value: string) => void) => (value: string) => {
    setter(value);
    setPage(0);
  };

  return (
    <main className="flex-1 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto w-full max-w-6xl">
        <div className="flex flex-col gap-1">
          <h1 className="text-2xl font-bold tracking-tight text-neutral-900">
            Usuarios registrados
          </h1>
          <p className="text-sm text-neutral-500">
            Personas con capacidad de salud (pacientes y médicos) en esta instalación médica.
          </p>
        </div>

        <div className="mt-5 grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <label className="flex flex-col gap-1 text-xs font-medium text-neutral-500">
            Buscar
            <input
              type="search"
              value={q}
              onChange={(e) => {
                setQ(e.target.value);
                setPage(0);
              }}
              placeholder="Nombre o email"
              className="rounded-lg border border-neutral-300 px-3 py-2 text-sm text-neutral-800 focus:outline-none focus:ring-2 focus:ring-medical-500 min-h-11"
            />
          </label>

          <label className="flex flex-col gap-1 text-xs font-medium text-neutral-500">
            Rol
            <select
              value={role}
              onChange={(e) => updateFilter(setRole)(e.target.value)}
              className="rounded-lg border border-neutral-300 bg-white px-3 py-2 text-sm text-neutral-800 focus:outline-none focus:ring-2 focus:ring-medical-500 min-h-11"
            >
              <option value="">Todos</option>
              {ROLE_OPTIONS.map((option) => (
                <option key={option} value={option}>
                  {option}
                </option>
              ))}
            </select>
          </label>

          <label className="flex flex-col gap-1 text-xs font-medium text-neutral-500">
            Capacidad
            <select
              value={capability}
              onChange={(e) => updateFilter(setCapability)(e.target.value)}
              className="rounded-lg border border-neutral-300 bg-white px-3 py-2 text-sm text-neutral-800 focus:outline-none focus:ring-2 focus:ring-medical-500 min-h-11"
            >
              <option value="">Todas</option>
              <option value="PATIENT">Paciente</option>
              <option value="PHYSICIAN">Médico</option>
            </select>
          </label>

          <label className="flex flex-col gap-1 text-xs font-medium text-neutral-500">
            Verificación
            <select
              value={status}
              onChange={(e) => updateFilter(setStatus)(e.target.value)}
              className="rounded-lg border border-neutral-300 bg-white px-3 py-2 text-sm text-neutral-800 focus:outline-none focus:ring-2 focus:ring-medical-500 min-h-11"
            >
              <option value="">Todas</option>
              {STATUS_OPTIONS.map((option) => (
                <option key={option} value={option}>
                  {option === "PENDING" ? "Pendiente" : option === "APPROVED" ? "Aprobado" : "Rechazado"}
                </option>
              ))}
            </select>
          </label>
        </div>

        <div className="mt-6">
          {usersQuery.isLoading ? (
            <div className="flex flex-col gap-3">
              <Skeleton className="h-14" />
              <Skeleton className="h-14" />
              <Skeleton className="h-14" />
            </div>
          ) : usersQuery.isError ? (
            <ErrorState
              message={(usersQuery.error as Error).message || "No se pudieron cargar los usuarios."}
              onRetry={() => usersQuery.refetch()}
            />
          ) : (usersQuery.data?.content.length ?? 0) === 0 ? (
            <EmptyState
              title="Sin resultados"
              description="No hay usuarios que coincidan con los filtros seleccionados."
            />
          ) : (
            <>
              <div className="overflow-x-auto rounded-xl border border-neutral-200 bg-white">
                <table className="w-full min-w-[820px] text-sm">
                  <thead className="bg-neutral-50 text-left text-xs uppercase text-neutral-400">
                    <tr>
                      <th scope="col" className="px-4 py-3 font-medium">Usuario</th>
                      <th scope="col" className="px-4 py-3 font-medium">Rol</th>
                      <th scope="col" className="px-4 py-3 font-medium">Capacidades</th>
                      <th scope="col" className="px-4 py-3 font-medium">Verificación</th>
                      <th scope="col" className="px-4 py-3 font-medium">Email</th>
                      <th scope="col" className="px-4 py-3 font-medium">Alta</th>
                      <th scope="col" className="px-4 py-3 font-medium">Estado</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-neutral-100">
                    {usersQuery.data?.content.map((user) => (
                      <tr key={user.id}>
                        <td className="px-4 py-3">
                          <p className="font-semibold text-neutral-900">{user.fullName}</p>
                          <p className="text-xs text-neutral-500">{user.email}</p>
                        </td>
                        <td className="px-4 py-3 text-neutral-600">{user.role ?? "—"}</td>
                        <td className="px-4 py-3">
                          <div className="flex flex-wrap gap-1">
                            {user.patientCapability && (
                              <span className="rounded-full bg-medical-50 px-2 py-0.5 text-xs font-medium text-medical-700">
                                Paciente
                              </span>
                            )}
                            {user.physicianCapability && (
                              <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700">
                                Médico
                              </span>
                            )}
                            {!user.patientCapability && !user.physicianCapability && (
                              <span className="text-xs text-neutral-400">—</span>
                            )}
                          </div>
                        </td>
                        <td className="px-4 py-3">
                          <VerificationBadge status={user.verificationStatus} />
                        </td>
                        <td className="px-4 py-3">
                          <span
                            className={
                              user.emailVerified
                                ? "rounded-full bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700"
                                : "rounded-full bg-neutral-100 px-2 py-0.5 text-xs font-medium text-neutral-500"
                            }
                          >
                            {user.emailVerified ? "Verificado" : "Pendiente"}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-neutral-600">{formatDate(user.createdAt)}</td>
                        <td className="px-4 py-3">
                          <span
                            className={
                              user.active
                                ? "rounded-full bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700"
                                : "rounded-full bg-neutral-100 px-2 py-0.5 text-xs font-medium text-neutral-500"
                            }
                          >
                            {user.active ? "Activo" : "Inactivo"}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="mt-4 flex items-center justify-between text-sm text-neutral-500">
                <span>
                  {usersQuery.data?.totalElements ?? 0} usuario
                  {(usersQuery.data?.totalElements ?? 0) === 1 ? "" : "s"} · Página{" "}
                  {(usersQuery.data?.currentPage ?? 0) + 1} de{" "}
                  {Math.max(1, usersQuery.data?.totalPages ?? 1)}
                </span>
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                    disabled={page === 0}
                    className="rounded-lg border border-neutral-300 px-3 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-100 disabled:opacity-40"
                  >
                    Anterior
                  </button>
                  <button
                    type="button"
                    onClick={() => setPage((p) => p + 1)}
                    disabled={page + 1 >= (usersQuery.data?.totalPages ?? 1)}
                    className="rounded-lg border border-neutral-300 px-3 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-100 disabled:opacity-40"
                  >
                    Siguiente
                  </button>
                </div>
              </div>
            </>
          )}
        </div>
      </div>
    </main>
  );
}
