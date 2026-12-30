/**
 * El filtro «fecha de carga», resuelto en el navegador.
 *
 * <p>El usuario elige un rango con palabras —«últimos 30 días»— y de ahí sale
 * un instante ISO que el servidor entiende. **La cuenta se hace aquí a
 * propósito:** «hoy» empieza a medianoche, y a qué hora ocurre esa medianoche
 * solo lo sabe el reloj de quien mira. Si el servidor la calculara, alguien en
 * otro huso vería aparecer y desaparecer proyectos sin tocar nada.
 */
export type ClaveDeRango = 'siempre' | 'hoy' | 'semana' | 'mes' | 'trimestre' | 'ano';

export interface RangoDeCarga {
  readonly clave: ClaveDeRango;
  readonly etiqueta: string;
}

export const RANGOS_DE_CARGA: readonly RangoDeCarga[] = [
  { clave: 'siempre', etiqueta: 'Cualquier fecha' },
  { clave: 'hoy', etiqueta: 'Hoy' },
  { clave: 'semana', etiqueta: 'Últimos 7 días' },
  { clave: 'mes', etiqueta: 'Últimos 30 días' },
  { clave: 'trimestre', etiqueta: 'Últimos 3 meses' },
  { clave: 'ano', etiqueta: 'Último año' },
];

/**
 * Devuelve el instante desde el que contar, o `null` para «sin recorte».
 *
 * <p>`hoy` se ancla a la medianoche local y no a «hace veinticuatro horas»: son
 * cosas distintas y quien pulsa «Hoy» espera lo primero.
 */
export function instanteDesde(clave: ClaveDeRango, ahora = new Date()): string | null {
  if (clave === 'siempre') {
    return null;
  }

  const desde = new Date(ahora);

  switch (clave) {
    case 'hoy':
      desde.setHours(0, 0, 0, 0);
      break;
    case 'semana':
      desde.setDate(desde.getDate() - 7);
      break;
    case 'mes':
      desde.setDate(desde.getDate() - 30);
      break;
    case 'trimestre':
      desde.setMonth(desde.getMonth() - 3);
      break;
    case 'ano':
      desde.setFullYear(desde.getFullYear() - 1);
      break;
  }

  return desde.toISOString();
}
