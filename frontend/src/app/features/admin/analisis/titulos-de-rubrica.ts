import {
  ConfianzaDelAnalisis,
  DimensionDeRubrica,
  HallazgoDelAnalisis,
} from '../../../core/models/modelos';

/**
 * Los nombres de la rúbrica, en un módulo propio.
 *
 * <p>Los usan el panel y el formulario de edición, y el panel muestra el
 * formulario: dejarlos en cualquiera de los dos cerraría un ciclo de imports
 * entre ellos.
 *
 * <p>El backend envía la clave del enum —`RIGOR`— y quien revisa no tiene por
 * qué aprenderse ese vocabulario.
 */
export const TITULO_DIMENSION: Record<DimensionDeRubrica, string> = {
  PLANTEAMIENTO: 'Claridad y pertinencia del planteamiento',
  COHERENCIA: 'Coherencia entre problema, objetivos y metodología',
  RIGOR: 'Rigor metodológico y factibilidad',
  VIABILIDAD: 'Viabilidad técnica, de tiempo y de recursos',
  IMPACTO: 'Impacto esperado y pertinencia regional',
  COMPLETITUD: 'Completitud de la formulación',
};

export const ETIQUETA_CONFIANZA: Record<ConfianzaDelAnalisis, string> = {
  ALTA: 'Confianza alta',
  MEDIA: 'Confianza media',
  BAJA: 'Confianza baja',
};

/**
 * Nombre legible de un campo de la ficha, para que la cita lleve a algún sitio.
 * Un `metodologia` no le dice nada a quien revisa; «Metodología» le dice dónde
 * mirar.
 */
export const NOMBRE_DE_CAMPO: Record<string, string> = {
  titulo: 'Título',
  resumen: 'Resumen',
  planteamientoProblema: 'Planteamiento del problema',
  justificacion: 'Justificación',
  objetivoGeneral: 'Objetivo general',
  objetivosEspecificos: 'Objetivos específicos',
  metodologia: 'Metodología',
  impacto: 'Impacto esperado',
  palabrasClave: 'Palabras clave',
};

/**
 * La cita de un hallazgo, en palabras del usuario.
 *
 * <p>Es la promesa entera del análisis: sin poder rastrear una afirmación hasta
 * un campo de la ficha o un bloque del documento, el resultado hay que
 * creérselo. Por eso vive aquí y no en cada componente — la lectura y la
 * corrección la mostraban distinta, y una cita que cambia de nombre según la
 * pantalla deja de servir para comprobar nada.
 *
 * <p>Un campo desconocido se muestra tal cual en vez de esconderse: si el
 * backend añade uno y aquí no está, es preferible una etiqueta fea a un hallazgo
 * que parece no tener origen.
 */
export function textoDeLaCita(hallazgo: HallazgoDelAnalisis): string {
  const { tipo, referencia } = hallazgo.origen;
  return tipo === 'CAMPO_DE_FICHA'
    ? (NOMBRE_DE_CAMPO[referencia] ?? referencia)
    : `Documento, bloque ${referencia}`;
}
