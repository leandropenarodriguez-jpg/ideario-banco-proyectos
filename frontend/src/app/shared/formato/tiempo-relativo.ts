/**
 * «hace 3 h», «hace 2 días». Una sola forma de decirlo en toda la plataforma.
 *
 * <p>Estaba escrito dentro del panel de control y hacía falta otra vez en la
 * bandeja de borradores. Copiarlo habría dejado dos relojes: el día que uno gane
 * los meses o cambie el corte de «hace minutos», la misma antigüedad se leería
 * distinta en dos pantallas del mismo producto, y quien lo note pensará que uno
 * de los dos datos está mal.
 *
 * <p>Sale movido tal cual, sin aprovechar para «mejorarlo». El panel de control
 * está aprobado y una extracción que además cambia lo que se ve deja de ser una
 * extracción.
 *
 * @param fechaIso instante en ISO-8601 tal como lo manda el servidor
 * @param ahora    referencia; se pasa desde fuera para que la pantalla la fije
 *                 una vez y no salte entre tarjetas de la misma lista
 */
export function hace(fechaIso: string, ahora: Date = new Date()): string {
  const horas = Math.floor((ahora.getTime() - new Date(fechaIso).getTime()) / 3.6e6);
  if (horas < 1) {
    return 'hace minutos';
  }
  if (horas < 24) {
    return `hace ${horas} h`;
  }
  const dias = Math.floor(horas / 24);
  return dias === 1 ? 'hace 1 día' : `hace ${dias} días`;
}
