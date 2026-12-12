"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { medicalAdminService } from "@/services/adminMedical";
import Skeleton from "@/components/ui/Skeleton";
import ErrorState from "@/components/ui/ErrorState";
import EmptyState from "@/components/ui/EmptyState";

function formatNumber(value: number) {
  return new Intl.NumberFormat("es-ES").format(value);
}

function MetricCard({
  label,
  value,
  hint,
  accent,
}: {
  label: string;
  value: number;
  hint: string;
  accent: string;
}) {
  return (
    <div className="rounded-xl border border-neutral-200 bg-white p-5">
      <div className="flex items-start justify-between gap-3">
        <p className="text-sm font-medium text-neutral-500">{label}</p>
        <span className={`h-2.5 w-2.5 rounded-full ${accent}`} aria-hidden="true" />
      </div>
      <p className="mt-2 text-3xl font-bold tracking-tight text-neutral-900">
        {formatNumber(value)}
      </p>
      <p className="mt-1 text-xs text-neutral-500">{hint}</p>
    </div>
  );
}

export default function AdminOverviewPage() {
  const metricsQuery = useQuery({
    queryKey: ["medical-admin", "metrics"],
    queryFn: medicalAdminService.metrics,
  });
  const pendingQuery = useQuery({
    queryKey: ["medical-admin", "physicians", "pending"],
    queryFn: medicalAdminService.pendingPhysicians,
  });

  const pendingPreview = pendingQuery.data?.slice(0, 5) ?? [];

  return (
    <main className="flex-1 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto w-full max-w-6xl">
        <div className="flex flex-col gap-1">
          <h1 className="text-2xl font-bold tracking-tight text-neutral-900">
            Administración de KIN Medical
          </h1>
          <p className="text-sm text-neutral-500">
            Métricas de la instalación médica y solicitudes de capacidad profesional.
          </p>
        </div>

        <section aria-label="Métricas" className="mt-6">
          {metricsQuery.isLoading ? (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <Skeleton className="h-32" />
              <Skeleton className="h-32" />
              <Skeleton className="h-32" />
            </div>
          ) : metricsQuery.isError ? (
            <ErrorState
              message={(metricsQuery.error as Error).message || "No se pudieron cargar las métricas."}
              onRetry={() => metricsQuery.refetch()}
            />
          ) : metricsQuery.data ? (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <MetricCard
                label="Pacientes"
                value={metricsQuery.data.totalPatients}
                hint="Personas con capacidad de paciente"
                accent="bg-medical-500"
              />
              <MetricCard
                label="Médicos"
                value={metricsQuery.data.totalPhysicians}
                hint="Capacidad profesional aprobada"
                accent="bg-emerald-500"
              />
              <MetricCard
                label="Citas activas"
                value={metricsQuery.data.activeAppointments}
                hint="Pendientes o confirmadas"
                accent="bg-accent-500"
              />
            </div>
          ) : null}
        </section>

        <section aria-label="Verificación de médicos" className="mt-8">
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <h2 className="text-lg font-semibold text-neutral-900">
                Médicos pendientes de verificación
              </h2>
              {metricsQuery.data && metricsQuery.data.pendingVerifications > 0 && (
                <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-amber-700">
                  {metricsQuery.data.pendingVerifications}
                </span>
              )}
            </div>
            <Link
              href="/dashboard/admin/physicians"
              className="text-sm font-medium text-medical-700 hover:text-medical-800"
            >
              Ver todas
            </Link>
          </div>

          <div className="mt-3 rounded-xl border border-neutral-200 bg-white overflow-hidden">
            {pendingQuery.isLoading ? (
              <div className="flex flex-col gap-3 p-5">
                <Skeleton className="h-12" />
                <Skeleton className="h-12" />
              </div>
            ) : pendingQuery.isError ? (
              <div className="p-6">
                <ErrorState
                  message={(pendingQuery.error as Error).message || "No se pudieron cargar las solicitudes."}
                  onRetry={() => pendingQuery.refetch()}
                />
              </div>
            ) : pendingPreview.length === 0 ? (
              <EmptyState
                title="Sin solicitudes pendientes"
                description="No hay médicos esperando verificación en este momento."
              />
            ) : (
              <ul className="divide-y divide-neutral-100">
                {pendingPreview.map((physician) => (
                  <li
                    key={physician.id}
                    className="flex flex-col gap-2 px-5 py-4 sm:flex-row sm:items-center sm:justify-between"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-sm font-semibold text-neutral-900">
                        {physician.fullName}
                      </p>
                      <p className="truncate text-xs text-neutral-500">{physician.email}</p>
                    </div>
                    <div className="flex flex-wrap items-center gap-2 text-xs text-neutral-500">
                      <span className="rounded-full bg-neutral-100 px-2 py-0.5">
                        {physician.specialty ?? "Sin especialidad"}
                      </span>
                      <span className="rounded-full bg-neutral-100 px-2 py-0.5">
                        Cédula: {physician.licenseNumber ?? "—"}
                      </span>
                      <Link
                        href="/dashboard/admin/physicians"
                        className="rounded-lg border border-neutral-300 px-3 py-1.5 font-medium text-neutral-700 hover:bg-neutral-50 transition"
                      >
                        Revisar
                      </Link>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>
      </div>
    </main>
  );
}
