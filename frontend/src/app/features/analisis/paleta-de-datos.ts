/**
 * Las paletas del apartado de análisis.
 *
 * <p><strong>No son la paleta del sistema tal cual, y tampoco son nuevas.</strong>
 * Una serie de datos necesita más registros de color de los que tiene una marca,
 * pero inventar matices rompería la unidad; así que estas paletas se arman con
 * los tonos que ya existen en `_tokens.scss`, eligiendo el paso y el orden con
 * un criterio que se puede comprobar.
 *
 * <p><strong>Comprobadas con el validador de la skill `dataviz`</strong>
 * (`scripts/validate_palette.js`, superficie `#ffffff`), no a ojo:
 *
 * <pre>
 * Categórica (6)   banda de luminosidad PASS · croma PASS
 *                  separación con daltonismo PASS — el peor par contiguo es
 *                  rojo↔teal, ΔE 12,3 (protan)
 *                  visión normal PASS — peor par teal↔violeta, ΔE 27,0
 *                  contraste con el papel: cian #06aed4 a 2,62:1, por debajo de
 *                  3:1 → exige etiqueta visible o tabla, y las dos se entregan
 *
 * Secuencial (4)   monotonía de luminosidad PASS · salto entre pasos PASS
 *                  extremo claro #f2a850 a 2,00:1, justo en el suelo
 *                  un solo matiz, 15° de dispersión PASS
 * </pre>
 *
 * <p><strong>Y un hallazgo que hay que saber.</strong> Los ocho colores de estado
 * del sistema (`--dato-*`) <em>fallan</em> como serie categórica: «aprobado»
 * (#3fb37c) y «publicado» (#23926a) están a <strong>ΔE 10,0 en visión normal</strong>,
 * por debajo del suelo de 15. Es coherente con para qué se diseñaron —un punto,
 * una insignia, un segmento— y no con distinguir dos barras vecinas. Por eso el
 * gráfico de estados <strong>no distingue por color</strong>: cada barra lleva su
 * nombre escrito al lado y el color solo acompaña.
 */

import { ESTADOS_DEL_FLUJO } from '../../core/models/modelos';

/** Un color de serie: el token con el que se pinta y su valor medido. */
export interface ColorDeSerie {
  /** Variable CSS del sistema. Es lo que se usa al pintar. */
  readonly token: string;
  /** El mismo color en hexadecimal, para poder medirlo y probarlo. */
  readonly hex: string;
}

/**
 * Paleta categórica: identidad, sin orden.
 *
 * <p>El orden es <strong>fijo y no se cicla</strong>: la serie 1 es siempre azul
 * y la 4 siempre teal, aunque un filtro deje fuera a la 2. Si el color siguiera
 * al puesto en vez de a la entidad, quitar una serie repintaría a las demás y el
 * lector creería estar viendo otra cosa.
 *
 * <p>Está ordenada para separar los pares contiguos con daltonismo: rojo y verde
 * nunca caen uno al lado del otro, que es el par que primero se confunde.
 */
export const SERIES_CATEGORICAS: readonly ColorDeSerie[] = [
  { token: 'var(--azul-600)', hex: '#1063f0' },
  { token: 'var(--ambar-700)', hex: '#b54708' },
  { token: 'var(--violeta-600)', hex: '#7a5af8' },
  { token: 'var(--teal-600)', hex: '#0e9384' },
  { token: 'var(--rojo-600)', hex: '#f04438' },
  { token: 'var(--cian-600)', hex: '#06aed4' },
];

/**
 * Rampa secuencial: magnitud, de menos a más.
 *
 * <p>Un solo matiz que se satura, porque el orden <em>es</em> el dato. Empieza en
 * el paso 3 de la rampa de densidad y no en el 1: los dos primeros quedan a 1,53
 * y 1,26 a uno contra el papel, y una barra que no se ve no es una barra clara,
 * es una barra ausente.
 */
export const RAMPA_SECUENCIAL: readonly ColorDeSerie[] = [
  { token: 'var(--dato-densidad-3)', hex: '#f2a850' },
  { token: 'var(--dato-densidad-4)', hex: '#e2851f' },
  { token: 'var(--dato-densidad-5)', hex: '#b85f0c' },
  { token: 'var(--dato-densidad-6)', hex: '#8a4406' },
];

/**
 * Los estados del proyecto, con el color que ya les asignó el sistema.
 *
 * <p>Es la paleta congelada de `DISENO.md` §3 y aquí no se toca. Lo que sí se
 * hace es no confiar en ella para distinguir: el orden es el del flujo —no el
 * del tamaño— y cada barra va etiquetada.
 */
export const COLOR_DEL_ESTADO: Readonly<Record<string, ColorDeSerie>> = {
  borrador: { token: 'var(--dato-inactivo)', hex: '#c6d0dd' },
  enviado: { token: 'var(--dato-flujo-1)', hex: '#86b0f7' },
  en_revision: { token: 'var(--dato-flujo-2)', hex: '#3b7ef0' },
  devuelto: { token: 'var(--dato-atencion)', hex: '#eda033' },
  aprobado: { token: 'var(--dato-exito-1)', hex: '#3fb37c' },
  publicado: { token: 'var(--dato-exito-2)', hex: '#23926a' },
  rechazado: { token: 'var(--dato-falla)', hex: '#e05545' },
  archivado: { token: 'var(--dato-cerrado)', hex: '#94a3b8' },
};

/**
 * El orden del flujo, que es como se leen los estados.
 *
 * <p>Se reexporta desde el modelo en vez de repetirse: era la segunda copia de
 * la misma lista, y con dos copias basta añadir un estado para que una de las
 * dos se quede corta sin que nada falle.
 */
export const ORDEN_DE_ESTADOS: readonly string[] = ESTADOS_DEL_FLUJO;

/** El color de una serie por su puesto. Nunca se cicla: la séptima no existe. */
export function colorDeSerie(indice: number): ColorDeSerie | null {
  return SERIES_CATEGORICAS[indice] ?? null;
}

/** El color de un estado, o el neutro si llegara uno que no conocemos. */
export function colorDeEstado(clave: string): ColorDeSerie {
  return COLOR_DEL_ESTADO[clave] ?? { token: 'var(--ink-300)', hex: '#b7c2d2' };
}
