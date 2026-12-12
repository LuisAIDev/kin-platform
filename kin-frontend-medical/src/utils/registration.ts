/**
 * Ruta de éxito tras un registro. El usuario aún NO tiene token de verificación
 * (no ha abierto el correo), así que nunca debe enviarse a `/verify-email`.
 * Se usa la pantalla "revisa tu correo" (`/check-email`). El grupo `(auth)` no
 * forma parte de la URL en el App Router de Next.js.
 *
 * @param email correo de la cuenta recién creada.
 * @param options.pending `true` para médicos: además del email, la cédula queda
 *   pendiente de revisión por un administrador.
 */
export function registrationSuccessPath(
  email: string,
  options: { pending?: boolean } = {},
): string {
  const params = new URLSearchParams({ email: email.trim() });
  if (options.pending) params.set("pending", "1");
  return `/check-email?${params.toString()}`;
}
