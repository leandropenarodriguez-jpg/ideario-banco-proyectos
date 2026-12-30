import { ProyectoDeCatalogo } from '../../core/models/modelos';
import { RAMPA_SECUENCIAL } from './paleta-de-datos';

/**
 * Cuánto llevan esperando los proyectos que aún no se han revisado.
 *
 * <p>El dato no lo agrega el servidor: `/dashboard/resumen` no lo trae y no
 * acepta filtros. Lo que sí hay es el catálogo con `recibidoEl` de cada
 * proyecto, así que el reparto por antigüedad se calcula aquí, sobre lo que el
 * servidor devolvió, y <strong>se dice sobre cuántos</strong> está calculado. Un
 * histograma que no dice de cuántos habla es una forma elegante de mentir.
 *
 * <p>Los tramos salen de los compromisos de respuesta de
 * `MONETIZACION_Y_MOTORES.md`: 24 h para premium, 72 h para plus y 15 días para
 * free. No son intervalos redondos elegidos por gusto: son las fronteras en las
 * que un proyecto pasa de estar dentro de plazo a estar fuera del de alguien.
 */

export interface TramoDeEspera {
  readonly clave: string;
  readonly etiqueta: string;
  /** Qué significa ese tramo, para que la barra no dependa de saberse la tabla. */
  readonly nota: string;
  readonly proyectos: number;
  readonly color: string;
}

export interface RepartoDeEspera {
  readonly tramos: readonly TramoDeEspera[];
  /** Cuántos hay esperando en total, según el servidor. */
  readonly total: number;
  /** Sobre cuántos se calculó el reparto. Menor que el total si vino recortado. */
  readonly medidos: number;
  /** Días que lleva el que más espera, de los medidos. */
  readonly esperaMasLarga: number;
}

const HORAS = 60 * 60 * 1000;

interface DefinicionDeTramo {
  readonly clave: string;
  readonly etiqueta: string;
  readonly nota: string;
  /** Límite superior en horas; el último no tiene. */
  readonly hasta: number | null;
}

const TRAMOS: readonly DefinicionDeTramo[] = [
  {
    clave: 'dentro_de_24h',
    etiqueta: 'Menos de 24 h',
    nota: 'Recibido en el último día',
    hasta: 24,
  },
  {
    clave: 'hasta_72h',
    etiqueta: 'De 1 a 3 días',
    nota: 'En atención reciente',
    hasta: 72,
  },
  {
    clave: 'hasta_15_dias',
    etiqueta: 'De 3 a 15 días',
    nota: 'Dentro del plazo regular de revisión',
    hasta: 15 * 24,
  },
  {
    clave: 'mas_de_15_dias',
    etiqueta: 'Más de 15 días',
    nota: 'Espera excesiva: requiere atención prioritaria',
    hasta: null,
  },
];

/**
 * Reparte por antigüedad los proyectos recibidos y todavía sin resolver.
 *
 * @param total cuántos hay según el servidor, que puede ser más de los que vinieron
 * @param ahora se pasa desde fuera para que la función sea comprobable con reloj fijo
 */
export function repartoDeEspera(
  proyectos: readonly ProyectoDeCatalogo[],
  total: number,
  ahora: Date = new Date(),
): RepartoDeEspera {
  const conteo = new Map<string, number>(TRAMOS.map((tramo) => [tramo.clave, 0]));
  let esperaMasLarga = 0;

  for (const proyecto of proyectos) {
    const recibido = Date.parse(proyecto.recibidoEl);
    if (Number.isNaN(recibido)) {
      // Un proyecto sin fecha de recepción no es un proyecto que espera cero:
      // es un dato que no sabemos, y contarlo como reciente adornaría la cola.
      continue;
    }
    const horas = Math.max(0, (ahora.getTime() - recibido) / HORAS);
    esperaMasLarga = Math.max(esperaMasLarga, horas / 24);

    const tramo = TRAMOS.find((candidato) => candidato.hasta === null || horas < candidato.hasta);
    if (tramo) {
      conteo.set(tramo.clave, (conteo.get(tramo.clave) ?? 0) + 1);
    }
  }

  return {
    tramos: TRAMOS.map((tramo, indice) => ({
      clave: tramo.clave,
      etiqueta: tramo.etiqueta,
      nota: tramo.nota,
      proyectos: conteo.get(tramo.clave) ?? 0,
      color: RAMPA_SECUENCIAL[indice].token,
    })),
    total,
    medidos: proyectos.length,
    esperaMasLarga: Math.floor(esperaMasLarga),
  };
}
