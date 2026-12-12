"use client";

import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { medicalAdminService } from "@/services/adminMedical";
import type { PendingPhysician } from "@/services/adminUsers";
import Skeleton from "@/components/ui/Skeleton";
import ErrorState from "@/components/ui/ErrorState";
import EmptyState from "@/components/ui/EmptyState";
import { useToast } from "@/components/ui/ToastProvider";

function formatDate(iso: string | null) {
  if (!iso) return "—";
  return new Date(iso).toLocaleDateString("es-ES", {
    day: "numeric",
    month: "short",
    year: "numeric",
  });
}

export default function AdminPhysiciansPage() {
  const queryClient = useQueryClient();
  const { success, error: toastError } = useToast();
  const [rejectingId, setRejectingId] = useState<string | null>(null);
  const [reason, setReason] = useState("");

  const pendingQuery = useQuery({
    queryKey: ["medical-admin", "physicians", "pending"],
    queryFn: medicalAdminService.pendingPhysicians,
  });

  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: ["medical-admin"] });

  const approveMutation = useMutation({
    mutationFn: (userId: string) => medicalAdminService.approvePhysician(userId),
    onSuccess: () => {
      success("Médico aprobado. Ya puede operar en el portal médico.");
      void invalidate();
    },
    onError: (err) => {
      toastError((err as Error).message || "No se pudo aprobar la solicitud.");
    },
  });

  const rejectMutation = useMutation({
    mutationFn: ({ userId, motivo }: { userId: string; motivo?: string }) =>
      medicalAdminService.rejectPhysician(userId, motivo),
    onSuccess: () => {
      success("Solicitud rechazada.");
      setRejectingId(null);
      setReason("");
      void invalidate();
    },
    onError: (err) => {
      toastError((err as Error).message || "No se pudo rechazar la solicitud.");
    },
  });

  const busyId = approveMutation.isPending
    ? approveMutation.variables
    : rejectMutation.isPending
      ? rejectMutation.variables?.userId
      : null;

  const handleApprove = (physician: PendingPhysician) => {
    approveMutation.mutate(physician.id);
  };

  const handleReject = (physician: PendingPhysician) => {
    rejectMutation.mutate({ userId: physician.id, motivo: reason.trim() || undefined });
  };

  return (
    <main className="flex-1 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto w-full max-w-6xl">
        <div className="flex flex-col gap-1">
          <h1 className="text-2xl font-bold tracking-tight text-neutral-900">
            Verificación de médicos
          </h1>
          <p className="text-sm text-neutral-500">
            Revisa la cédula profesional y activa la capacidad médica. Aprobar no cambia el rol ni
            el plan de la persona.
          </p>
        </div>

        <div className="mt-6">
          {pendingQuery.isLoading ? (
            <div className="flex flex-col gap-3">
              <Skeleton className="h-16" />
              <Skeleton className="h-16" />
              <Skeleton className="h-16" />
            </div>
          ) : pendingQuery.isError ? (
            <ErrorState
              message={(pendingQuery.error as Error).message || "No se pudieron cargar las solicitudes."}
              onRetry={() => pendingQuery.refetch()}
            />
          ) : (pendingQuery.data?.length ?? 0) === 0 ? (
            <EmptyState
              title="Sin solicitudes pendientes"
              description="No hay médicos esperando verificación en este momento."
            />
          ) : (
            <div className="overflow-x-auto rounded-xl border border-neutral-200 bg-white">
              <table className="w-full min-w-[860px] text-sm">
                <thead className="bg-neutral-50 text-left text-xs uppercase text-neutral-400">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Médico</th>
                    <th scope="col" className="px-4 py-3 font-medium">Rol actual</th>
                    <th scope="col" className="px-4 py-3 font-medium">Cédula</th>
                    <th scope="col" className="px-4 py-3 font-medium">Especialidad</th>
                    <th scope="col" className="px-4 py-3 font-medium">País</th>
                    <th scope="col" className="px-4 py-3 font-medium">Solicitado</th>
                    <th scope="col" className="px-4 py-3 font-medium text-right">Acciones</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-neutral-100">
                  {pendingQuery.data?.map((physician) => (
                    <tr key={physician.id} className="align-top">
                      <td className="px-4 py-4">
                        <p className="font-semibold text-neutral-900">{physician.fullName}</p>
                        <p className="text-xs text-neutral-500">{physician.email}</p>
                      </td>
                      <td className="px-4 py-4">
                        <span className="rounded-full bg-primary-50 px-2.5 py-0.5 text-xs font-medium text-primary-700">
                          {physician.role ?? "—"}
                        </span>
                      </td>
                      <td className="px-4 py-4 text-neutral-600">{physician.licenseNumber ?? "—"}</td>
                      <td className="px-4 py-4 text-neutral-600">{physician.specialty ?? "—"}</td>
                      <td className="px-4 py-4 text-neutral-600">{physician.country ?? "—"}</td>
                      <td className="px-4 py-4 text-neutral-600">{formatDate(physician.createdAt)}</td>
                      <td className="px-4 py-4">
                        <div className="flex flex-col items-end gap-2">
                          <div className="flex gap-2">
                            <button
                              type="button"
                              onClick={() =>
                                setRejectingId(rejectingId === physician.id ? null : physician.id)
                              }
                              disabled={busyId === physician.id}
                              className="rounded-lg border border-neutral-300 px-3 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 transition disabled:opacity-50"
                            >
                              Rechazar
                            </button>
                            <button
                              type="button"
                              onClick={() => handleApprove(physician)}
                              disabled={busyId === physician.id}
                              className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-emerald-700 transition disabled:opacity-50"
                            >
                              {busyId === physician.id && approveMutation.isPending
                                ? "Aprobando..."
                                : "Aprobar"}
                            </button>
                          </div>

                          {rejectingId === physician.id && (
                            <div className="w-64 rounded-lg border border-neutral-200 bg-neutral-50 p-3">
                              <label
                                htmlFor={`reason-${physician.id}`}
                                className="block text-xs font-medium text-neutral-600"
                              >
                                Motivo del rechazo (opcional)
                              </label>
                              <textarea
                                id={`reason-${physician.id}`}
                                value={reason}
                                onChange={(e) => setReason(e.target.value)}
                                rows={2}
                                maxLength={500}
                                className="mt-1 w-full rounded-lg border border-neutral-300 px-2 py-1.5 text-xs text-neutral-800 focus:outline-none focus:ring-2 focus:ring-medical-500"
                              />
                              <div className="mt-2 flex justify-end gap-2">
                                <button
                                  type="button"
                                  onClick={() => {
                                    setRejectingId(null);
                                    setReason("");
                                  }}
                                  className="rounded-lg px-2 py-1 text-xs text-neutral-500 hover:bg-neutral-100 transition"
                                >
                                  Cancelar
                                </button>
                                <button
                                  type="button"
                                  onClick={() => handleReject(physician)}
                                  disabled={busyId === physician.id}
                                  className="rounded-lg bg-red-600 px-2 py-1 text-xs font-medium text-white hover:bg-red-700 transition disabled:opacity-50"
                                >
                                  {busyId === physician.id && rejectMutation.isPending
                                    ? "Rechazando..."
                                    : "Confirmar"}
                                </button>
                              </div>
                            </div>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </main>
  );
}
