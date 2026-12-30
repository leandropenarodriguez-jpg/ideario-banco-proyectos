import { ParamMap, Params } from '@angular/router';

import { FiltroDeCatalogo } from '../../core/data/proyectos.service';
import { ESTADOS_DEL_FLUJO, EstadoProyecto } from '../../core/models/modelos';
import {
  ClaveDeRango,
  RANGOS_DE_CARGA,
  instanteDesde,
} from '../ui/barra-de-filtros/rango-de-carga';

/**
 * Los nombres de los parámetros, en un solo sitio.
 *
 * <p>Están aquí y no escritos a mano en cada pantalla porque el panel de
 * control, el tablero y la pantalla de proyectos **comparten enlaces**: un
 * recorte armado en el catálogo tiene que abrirse igual en el análisis. Escritos
 * tres veces, la primera errata convierte un enlace compartido en un tablero sin
 * filtros que nadie sabe que ha perdido el recorte.
 */
export const PARAMETRO = {
  estados: 'estados',
  categoria: 'categoria',
  zona: 'zona',
  entidad: 'entidad',
  ano: 'ano',
  creadoDesde: 'creadoDesde',
  texto: 'texto',
  tipo: 'tipo',
  ods: 'ods',
  proyectos: 'proyectos',
} as const;

/**
 * El recorte tal como lo maneja la interfaz: lo del catálogo, más las dos ramas
 * completas y la selección explícita de proyectos.
 *
 * <p><strong>Aquí solo hay ejes que recortan de verdad.</strong> Tipo y ODS
 * entraron el 18-ago, cuando el servidor aprendió a recortarlos: `GET /proyectos`
 * acepta `tipoId` y `ods`, y las filas traen ya el tipo resuelto. Antes no
 * estaban justamente por esta regla —guardar un eje que no cambia ni una cifra
 * acaba pintándose como filtro aplicado—, y la regla sigue en pie para cualquier
 * eje que el servidor todavía no sepa recortar.
 */
export interface Recorte {
  /** Selección múltiple: se suman con O. Vacío es «todos los estados». */
  readonly estados: readonly EstadoProyecto[];
  readonly categoriaId: string | null;
  /** Rama del territorio, de la región al municipio. Vacía es «todo». */
  readonly zona: readonly string[];
  /** Rama académica, de la entidad al grupo. Vacía es «todas». */
  readonly entidad: readonly string[];
  readonly ano: number | null;
  /**
   * Desde cuándo, en palabras: «últimos 30 días» y no un instante.
   *
   * <p><strong>El rango y no la marca de tiempo.</strong> Guardar el instante
   * calculado haría que una vista guardada el lunes siguiera preguntando por el
   * lunes, y que un enlace compartido devolviera la ventana del día en que se
   * copió. Lo que quiere decir quien pulsa «últimos 30 días» es eso, medido
   * cuando se mire. El instante se calcula al pedir, en el navegador, porque a
   * qué hora empieza «hoy» solo lo sabe el reloj de quien mira.
   *
   * <p>Recorta por **fecha de creación**: es la única que el catálogo filtra
   * —`cargadoDesde` compara contra `proyecto.created_at`—.
   */
  readonly creadoDesde: ClaveDeRango | null;
  readonly texto: string | null;
  /**
   * Naturaleza del proyecto: investigación, innovación, institucional,
   * emprendimiento o aula.
   *
   * <p>Va aparte de la categoría y no fundido con ella porque son **ortogonales**:
   * un proyecto de innovación puede ser agropecuario, y un desplegable único
   * ofrecería combinaciones que no existen.
   */
  readonly tipoId: string | null;
  /**
   * Objetivos de Desarrollo Sostenible declarados.
   *
   * <p>Se suman con **O**, como los estados: quien pide «3 y 4» busca lo que
   * toque salud o educación, no lo que toque las dos cosas a la vez. Y solo
   * cuenta la declaración vigente; una versión reemplazada traería proyectos por
   * un objetivo que su autor ya retiró.
   */
  readonly ods: readonly number[];
  /** Identificadores elegidos a mano. Vacío es «los que salgan del recorte». */
  readonly proyectos: readonly string[];
}

export const SIN_RECORTE: Recorte = {
  estados: [],
  categoriaId: null,
  zona: [],
  entidad: [],
  ano: null,
  creadoDesde: null,
  texto: null,
  tipoId: null,
  ods: [],
  proyectos: [],
};

/** Cuántos ejes están puestos. Es el número que se lee en «Limpiar N». */
export function cuantosRecortes(recorte: Recorte): number {
  return [
    recorte.estados.length > 0,
    recorte.categoriaId !== null,
    recorte.zona.length > 0,
    recorte.entidad.length > 0,
    recorte.ano !== null,
    recorte.creadoDesde !== null,
    (recorte.texto ?? '') !== '',
    recorte.tipoId !== null,
    recorte.ods.length > 0,
    recorte.proyectos.length > 0,
  ].filter(Boolean).length;
}

export function estaRecortado(recorte: Recorte): boolean {
  return cuantosRecortes(recorte) > 0;
}

/**
 * Lo que se manda al servidor.
 *
 * <p>La selección de proyectos **no viaja**: el catálogo no sabe filtrar por una
 * lista de identificadores. Se aplica después, sobre las filas ya recibidas, y
 * quien la aplica dice sobre cuántas está calculando.
 */
export function comoFiltroDeCatalogo(recorte: Recorte): FiltroDeCatalogo {
  return {
    estados: recorte.estados.length ? recorte.estados : undefined,
    categoriaId: recorte.categoriaId,
    ano: recorte.ano,
    // Aquí y no antes: el instante se mide en el momento de preguntar.
    cargadoDesde: recorte.creadoDesde ? instanteDesde(recorte.creadoDesde) : null,
    texto: recorte.texto,
    regionId: recorte.zona[0] ?? null,
    departamentoId: recorte.zona[1] ?? null,
    municipioId: recorte.zona[2] ?? null,
    entidadId: recorte.entidad[0] ?? null,
    facultadId: recorte.entidad[1] ?? null,
    asignaturaId: recorte.entidad[2] ?? null,
    grupoId: recorte.entidad[3] ?? null,
    tipoId: recorte.tipoId,
    ods: recorte.ods.length ? recorte.ods : undefined,
  };
}

/**
 * El recorte escrito para la barra de direcciones.
 *
 * <p>**Todas las claves salen siempre**, con `null` las que no tienen valor. Con
 * `queryParamsHandling: 'merge'`, que es como navegan estas pantallas, un
 * parámetro ausente se queda como estaba: omitir el eje que se acaba de quitar
 * dejaría el filtro puesto en la URL y devuelto al recargar, que es justo lo que
 * hace que «limpiar todo» parezca no funcionar.
 */
export function comoParametros(recorte: Recorte): Params {
  return {
    [PARAMETRO.estados]: recorte.estados.length ? recorte.estados.join(',') : null,
    [PARAMETRO.categoria]: recorte.categoriaId,
    [PARAMETRO.zona]: recorte.zona.length ? recorte.zona.join('/') : null,
    [PARAMETRO.entidad]: recorte.entidad.length ? recorte.entidad.join('/') : null,
    [PARAMETRO.ano]: recorte.ano === null ? null : String(recorte.ano),
    [PARAMETRO.creadoDesde]: recorte.creadoDesde,
    [PARAMETRO.texto]: recorte.texto || null,
    [PARAMETRO.tipo]: recorte.tipoId,
    [PARAMETRO.ods]: recorte.ods.length ? recorte.ods.join(',') : null,
    [PARAMETRO.proyectos]: recorte.proyectos.length ? recorte.proyectos.join(',') : null,
  };
}

/**
 * Y la vuelta. Lo que no se entiende se descarta en silencio.
 *
 * <p>Es deliberado: una URL la escribe cualquiera, la recorta un cliente de
 * correo y la hereda una versión anterior de la pantalla. Fallar con un estado
 * que ya no existe dejaría el tablero en blanco por un parámetro sobrante, y lo
 * que quería quien abrió el enlace era ver el tablero.
 */
export function desdeParametros(parametros: ParamMap): Recorte {
  return {
    estados: lista(parametros.get(PARAMETRO.estados), ',').filter(esEstado),
    categoriaId: parametros.get(PARAMETRO.categoria) || null,
    zona: lista(parametros.get(PARAMETRO.zona), '/'),
    entidad: lista(parametros.get(PARAMETRO.entidad), '/'),
    ano: entero(parametros.get(PARAMETRO.ano)),
    creadoDesde: rango(parametros.get(PARAMETRO.creadoDesde)),
    texto: parametros.get(PARAMETRO.texto)?.trim() || null,
    tipoId: parametros.get(PARAMETRO.tipo) || null,
    ods: lista(parametros.get(PARAMETRO.ods), ',').map(Number).filter(esOds),
    proyectos: lista(parametros.get(PARAMETRO.proyectos), ','),
  };
}

/**
 * Los objetivos son diecisiete y el catálogo está cerrado.
 *
 * <p>Lo que no lo sea se descarta aquí y no se manda al servidor. Es la misma
 * regla que los estados: una URL la escribe cualquiera, y un «ODS 42» heredado
 * de un enlace roto no puede dejar el tablero en blanco. El servidor rechaza
 * igual lo que no cuadre —con un 400— pero eso es la última barrera, no la
 * primera.
 */
function esOds(valor: number): boolean {
  return Number.isInteger(valor) && valor >= 1 && valor <= 17;
}

function lista(valor: string | null, separador: string): string[] {
  return (valor ?? '')
    .split(separador)
    .map((parte) => parte.trim())
    .filter((parte) => parte !== '');
}

function entero(valor: string | null): number | null {
  const numero = Number(valor);
  return valor !== null && valor.trim() !== '' && Number.isInteger(numero) ? numero : null;
}

function esEstado(valor: string): valor is EstadoProyecto {
  return (ESTADOS_DEL_FLUJO as readonly string[]).includes(valor);
}

/** «siempre» no es un rango: es la ausencia de rango, y se guarda como tal. */
function rango(valor: string | null): ClaveDeRango | null {
  const encontrado = RANGOS_DE_CARGA.find(
    (opcion) => opcion.clave === valor && opcion.clave !== 'siempre',
  );
  return encontrado?.clave ?? null;
}
