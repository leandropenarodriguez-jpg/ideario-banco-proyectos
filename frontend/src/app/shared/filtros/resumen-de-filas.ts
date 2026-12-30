import {
  ConteoPorClave,
  ESTADOS_DEL_FLUJO,
  ETIQUETA_ESTADO,
  EstadoProyecto,
  Indicador,
  ProyectoDeCatalogo,
  PuntoSerieMensual,
} from '../../core/models/modelos';
import { ProyectoEnTarjeta } from '../ui/tarjeta-proyecto/tarjeta-proyecto';

/**
 * Meses en corto, **exactamente los del servidor**.
 *
 * <p>Están copiados de `EtiquetasDelResumen` y no sacados de `Intl` a propósito:
 * la gráfica de envíos alterna entre la serie del servidor —cuando no hay
 * recorte— y esta —cuando lo hay—, y si una dijera «sept» y la otra «sep», poner
 * un filtro cambiaría los rótulos del eje y parecería otro dato.
 */
const MES_CORTO = [
  'ene', 'feb', 'mar', 'abr', 'may', 'jun',
  'jul', 'ago', 'sep', 'oct', 'nov', 'dic',
] as const;

const MES_LARGO = [
  'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
  'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
] as const;

/** Los meses que enseña la serie, como en el panel sin recortar. */
const MESES_DE_LA_SERIE = 12;

/** Cuántas tarjetas de proyecto reciente caben en el panel. */
const RECIENTES_EN_EL_PANEL = 4;

/** Los estados que tiene delante quien despacha la cola. */
const PENDIENTES: readonly EstadoProyecto[] = ['enviado', 'en_revision'];

/** Los que ya pasaron la validación. */
const RESUELTOS_A_FAVOR: readonly EstadoProyecto[] = ['aprobado', 'publicado'];

const SIN_CATEGORIA = 'sin-categoria';

/**
 * El panel entero, recalculado sobre las filas que cumplen el recorte.
 *
 * <p>`total` es **exacto** —lo dice el servidor en `totalElements`— y `medidos`
 * es sobre cuántas filas están hechos los repartos. Cuando no coinciden hay que
 * decirlo en pantalla: un histograma que no dice de cuántos habla es una forma
 * elegante de mentir.
 */
export interface ResumenDeFilas {
  readonly total: number;
  readonly medidos: number;
  readonly completo: boolean;
  readonly indicadores: readonly Indicador[];
  readonly porEstado: readonly ConteoPorClave[];
  readonly porCategoria: readonly ConteoPorClave[];
  readonly enviosPorMes: readonly PuntoSerieMensual[];
  readonly recientes: readonly ProyectoEnTarjeta[];
}

/**
 * Rehace las cifras del panel de control con un recorte puesto.
 *
 * <p><strong>Por qué existe.</strong> `GET /dashboard/resumen` no acepta ni un
 * parámetro —está comprobado en `DashboardController`—, así que con la barra de
 * filtros arriba había dos salidas: dejar que solo recortara la tabla de
 * recientes, o recalcular. Lo primero es lo que el propio encargo prohíbe: la
 * barra dice «Estado · Tipo · Categoría» sin más, y unas cifras que la ignoran
 * mientras la tabla la obedece son cifras creíbles y equivocadas.
 *
 * <p><strong>De dónde salen los datos.</strong> De **una sola** consulta al
 * catálogo con el recorte aplicado, que es la que el servidor sí sabe filtrar.
 * Una consulta por cambio de filtro, no seis.
 *
 * <p><strong>Lo que esta función no puede recalcular</strong> y por eso no
 * devuelve: los usuarios registrados y la actividad reciente. Ni una ni otra son
 * cifras de proyectos —la actividad incluye altas de cuenta— y no hay recorte de
 * taxonomía que las toque. Se quedan globales, y la pantalla lo dice.
 *
 * @param filas       las filas del catálogo ya recortadas por el servidor
 * @param total       cuántas cumplen el recorte en total, aunque no hayan venido
 * @param clavePorNombre nombre de categoría → clave, del resumen sin recortar.
 *        Las filas del catálogo traen el nombre pero no la clave, y la clave es
 *        lo que da el color a la barra de categoría.
 * @param ahora       instante de referencia; entra para poder fijarlo al probar
 */
export function resumenDeFilas(
  filas: readonly ProyectoDeCatalogo[],
  total: number,
  clavePorNombre: ReadonlyMap<string, string>,
  ahora: Date,
): ResumenDeFilas {
  const porEstado = contarPorEstado(filas);
  const pendientes = sumar(porEstado, PENDIENTES);
  const aFavor = sumar(porEstado, RESUELTOS_A_FAVOR);

  return {
    total,
    medidos: filas.length,
    completo: filas.length >= total,
    indicadores: indicadores(total, pendientes, aFavor, porEstado, filas, ahora),
    porEstado: ESTADOS_DEL_FLUJO.map((clave) => ({
      clave,
      etiqueta: ETIQUETA_ESTADO[clave],
      valor: porEstado.get(clave) ?? 0,
    })),
    porCategoria: contarPorCategoria(filas, clavePorNombre),
    enviosPorMes: enviosPorMes(filas, ahora),
    recientes: masRecientes(filas),
  };
}

function contarPorEstado(filas: readonly ProyectoDeCatalogo[]): Map<string, number> {
  const cuenta = new Map<string, number>();
  for (const fila of filas) {
    cuenta.set(fila.estado, (cuenta.get(fila.estado) ?? 0) + 1);
  }
  return cuenta;
}

function sumar(cuenta: ReadonlyMap<string, number>, estados: readonly EstadoProyecto[]): number {
  return estados.reduce((suma, estado) => suma + (cuenta.get(estado) ?? 0), 0);
}

/**
 * Los tres indicadores que sí son de proyectos, en el orden del contrato: el
 * panel asigna icono y tono por posición.
 */
function indicadores(
  total: number,
  pendientes: number,
  aFavor: number,
  porEstado: ReadonlyMap<string, number>,
  filas: readonly ProyectoDeCatalogo[],
  ahora: Date,
): Indicador[] {
  const delMes = filas.filter((fila) => esDelMes(fila.creadoEl, ahora)).length;
  return [
    {
      etiqueta: 'Proyectos totales',
      valor: total,
      nota: `+${delMes} en ${MES_LARGO[ahora.getMonth()]}`,
    },
    {
      etiqueta: 'Pendientes de revisión',
      valor: pendientes,
      nota:
        `${porEstado.get('enviado') ?? 0} enviados · ` +
        `${porEstado.get('en_revision') ?? 0} en revisión`,
    },
    {
      etiqueta: 'Aprobados',
      valor: aFavor,
      nota: `${porEstado.get('publicado') ?? 0} ya publicados`,
    },
  ];
}

/**
 * El reparto por categoría, con la clave del resumen para conservar el color.
 *
 * <p>Una fila sin categoría no se descarta: un proyecto a medio llenar es justo
 * el que un administrador necesita encontrar, y sumarlo a otra categoría o
 * dejarlo fuera haría que el reparto no cuadrara con el total.
 */
function contarPorCategoria(
  filas: readonly ProyectoDeCatalogo[],
  clavePorNombre: ReadonlyMap<string, string>,
): ConteoPorClave[] {
  const cuenta = new Map<string, number>();
  for (const fila of filas) {
    const nombre = fila.categoria?.trim() || '';
    cuenta.set(nombre, (cuenta.get(nombre) ?? 0) + 1);
  }

  return [...cuenta.entries()]
    .map(([nombre, valor]) => ({
      clave: nombre === '' ? SIN_CATEGORIA : (clavePorNombre.get(nombre) ?? SIN_CATEGORIA),
      etiqueta: nombre === '' ? 'Sin categoría' : nombre,
      valor,
    }))
    .sort((uno, otro) => otro.valor - uno.valor);
}

/**
 * Envíos de los últimos doce meses, contados sobre `recibidoEl`.
 *
 * <p><strong>Los borradores no cuentan.</strong> El servidor devuelve
 * `recibidoEl` como «primer envío, y si no lo hay, fecha de creación», así que
 * contar todas las filas convertiría cada borrador en un envío que nunca
 * ocurrió. Todo lo demás salió de las manos de su autor al menos una vez.
 */
function enviosPorMes(filas: readonly ProyectoDeCatalogo[], ahora: Date): PuntoSerieMensual[] {
  const serie: PuntoSerieMensual[] = [];
  const indicePorMes = new Map<string, number>();

  for (let atras = MESES_DE_LA_SERIE - 1; atras >= 0; atras--) {
    const mes = new Date(ahora.getFullYear(), ahora.getMonth() - atras, 1);
    indicePorMes.set(claveDeMes(mes), serie.length);
    serie.push({ mes: MES_CORTO[mes.getMonth()], valor: 0 });
  }

  for (const fila of filas) {
    if (fila.estado === 'borrador') {
      continue;
    }
    const fecha = new Date(fila.recibidoEl);
    if (Number.isNaN(fecha.getTime())) {
      continue;
    }
    const posicion = indicePorMes.get(claveDeMes(fecha));
    if (posicion !== undefined) {
      serie[posicion] = { ...serie[posicion], valor: serie[posicion].valor + 1 };
    }
  }

  return serie;
}

function masRecientes(filas: readonly ProyectoDeCatalogo[]): ProyectoEnTarjeta[] {
  return [...filas]
    .sort((uno, otro) => instante(otro.recibidoEl) - instante(uno.recibidoEl))
    .slice(0, RECIENTES_EN_EL_PANEL) as ProyectoEnTarjeta[];
}

function instante(iso: string): number {
  const fecha = new Date(iso).getTime();
  return Number.isNaN(fecha) ? 0 : fecha;
}

function claveDeMes(fecha: Date): string {
  return `${fecha.getFullYear()}-${fecha.getMonth()}`;
}

function esDelMes(iso: string, ahora: Date): boolean {
  const fecha = new Date(iso);
  return (
    !Number.isNaN(fecha.getTime()) &&
    fecha.getFullYear() === ahora.getFullYear() &&
    fecha.getMonth() === ahora.getMonth()
  );
}
