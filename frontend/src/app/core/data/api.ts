import { HttpErrorResponse } from '@angular/common/http';

/** Cuerpo de error uniforme que emite el backend. */
interface ErrorApi {
  readonly message?: string;
  readonly errors?: readonly { readonly field: string; readonly message: string }[];
}

/**
 * Traduce un fallo HTTP a un mensaje presentable.
 *
 * Se usa el texto que envía el backend cuando existe, porque ya viene en
 * español y describe la regla incumplida. Ante un error sin cuerpo se dan
 * mensajes genéricos: nunca se muestran códigos internos ni trazas.
 */
export function mensajeDeError(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return 'Ocurrió un problema inesperado al consultar el servidor.';
  }

  if (error.status === 0) {
    return 'No fue posible conectar con el servidor. Verifica tu conexión e inténtalo de nuevo.';
  }

  const cuerpo = error.error as ErrorApi | null;
  if (cuerpo?.message) {
    return cuerpo.message;
  }

  if (error.status === 403) {
    return 'No tienes permisos para consultar esta información.';
  }
  if (error.status >= 500) {
    return 'El servidor no pudo completar la solicitud. Inténtalo de nuevo en unos minutos.';
  }
  return 'No fue posible completar la solicitud.';
}
