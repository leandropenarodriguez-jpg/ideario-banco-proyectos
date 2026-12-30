import type { Feature, FeatureCollection, MultiPolygon, Point, Polygon } from 'geojson';
import type {
  ExpressionSpecification,
  FillLayerSpecification,
  LineLayerSpecification,
} from 'maplibre-gl';

import {
  CeldaCalorMapa,
  CeldaAgregadaMapa,
  EstadoProyecto,
  RegionTerritorial,
  TramoCalorMapa,
} from '../../core/models/modelos';

/**
 * Construcción de las capas del mapa, aparte del componente y sin tocar
 * MapLibre: aquí solo se arman datos y pinturas, así que cada decisión visual
 * —la escala del calor, los límites y el encuadre territorial— se puede probar
 * sin levantar un mapa.
 */

export interface PropiedadesCelda {
  celdaId: string;
  conteo: number;
}

export interface PropiedadesCeldaAgregada {
  celdaId: string;
  proyectos: number;
  resolucion: number;
}

export interface PropiedadesRegion {
  regionId: string;
  nombre: string;
  proyectos: number;
}

export interface TramoDeCalor extends TramoCalorMapa {
  color: string;
}

/**
 * Cortes de la escala. Son **fijos**: si salieran del máximo de cada consulta,
 * filtrar por una categoría volvería intenso un municipio con tres proyectos y
 * dos mapas seguidos no se podrían comparar. Viven aquí porque el servidor
 * todavía no los declara; el sitio que les corresponde es la respuesta de
 * `/mapa/calor`, junto al lado de la celda, y entonces esta constante se borra.
 */
export const TRAMOS_DE_CALOR: readonly TramoCalorMapa[] = [
  { desde: 1, hasta: 2 },
  { desde: 3, hasta: 5 },
  { desde: 6, hasta: 10 },
  { desde: 11, hasta: 20 },
  { desde: 21, hasta: null },
];

export const FUENTE_CALOR = 'calor-ideario';
export const FUENTE_AGREGADOS = 'agregados-ideario';
export const FUENTE_LIMITES = 'limites-ideario';
export const FUENTE_DEPARTAMENTOS = 'departamentos-ideario';

export const CAPA_CALOR = 'calor-hexagonos';
export const CAPA_CALOR_BORDE = 'calor-hexagonos-borde';
export const CAPA_VELO_MUNDO = 'velo-fuera-del-pais';
export const CAPA_PAIS_BORDE = 'pais-borde';
export const CAPA_DEPARTAMENTOS = 'departamentos-caribe';
export const CAPA_DEPARTAMENTOS_BORDE = 'departamentos-caribe-borde';
export const CAPA_DEPARTAMENTOS_PULSABLE = 'departamentos-caribe-pulsable';
export const CAPA_DEPARTAMENTO_ABIERTO = 'departamento-abierto-borde';
export const CAPA_GOTAS_DEPARTAMENTOS = 'gotas-departamentos';
export const CAPA_GOTAS_HEXAGONALES = 'gotas-hexagonales';
export const CAPA_GOTAS_GRUPOS_MUNICIPALES = 'gotas-grupos-municipales';
export const CAPA_GOTAS_UBICACIONES = 'gotas-ubicaciones';
export const CAPA_GOTAS_PROYECTOS = 'gotas-proyectos';
export const FUENTE_PROYECTOS_DETALLE = 'proyectos-detalle-ideario';

/** Los relevos son exclusivos: departamento → celda → municipio. */
export const ZOOM_RELEVO_DEPARTAMENTAL = 6.5;
export const ZOOM_RELEVO_MUNICIPAL = 13;

/**
 * Convierte los centros ya resueltos por el servidor en puntos GeoJSON. La
 * cifra y la resolución viajan como propiedades para que el icono sea global
 * y el clic sepa a qué escala debe acercar la cámara.
 */
export function coleccionDeAgregados(
  celdas: readonly CeldaAgregadaMapa[],
  resolucion: number,
): FeatureCollection<Point, PropiedadesCeldaAgregada> {
  return {
    type: 'FeatureCollection',
    features: celdas.map((celda) => ({
      type: 'Feature',
      geometry: { type: 'Point', coordinates: [celda.longitud, celda.latitud] },
      properties: {
        celdaId: celda.indice,
        proyectos: celda.proyectos,
        resolucion,
      },
    })),
  };
}

/** Zoom del siguiente nivel de detalle al pulsar una celda agregada. */
export function siguienteZoomHexagonal(resolucion: number): number {
  return [8, 10, 12, ZOOM_RELEVO_MUNICIPAL][Math.min(Math.max(resolucion, 0), 3)];
}

/**
 * El mundo entero como anillo exterior. Las latitudes se quedan en ±85 porque
 * es el límite de la proyección Web Mercator; ±90 no existe en el plano.
 */
const ANILLO_DEL_MUNDO: Array<[number, number]> = [
  [-180, -85],
  [180, -85],
  [180, 85],
  [-180, 85],
  [-180, -85],
];

/**
 * Los vértices llegan del servidor como latitud-longitud y sin repetir el
 * primero. GeoJSON exige el orden inverso y el anillo cerrado, así que eso es
 * lo único que se hace aquí: invertir el par y cerrar. La trigonometría —el
 * centro, el lado, la retícula— vive en el servidor y no se replica.
 */
export function coleccionDeHexagonos(
  celdas: readonly CeldaCalorMapa[],
): FeatureCollection<Polygon, PropiedadesCelda> {
  return {
    type: 'FeatureCollection',
    features: celdas
      .filter((celda) => celda.vertices.length >= 3)
      .map((celda) => {
        const anillo = celda.vertices.map(
          ([latitud, longitud]) => [longitud, latitud] as [number, number],
        );
        anillo.push(anillo[0]);
        return {
          type: 'Feature' as const,
          geometry: { type: 'Polygon' as const, coordinates: [anillo] },
          properties: { celdaId: celda.indice, conteo: celda.proyectos },
        };
      }),
  };
}

/**
 * Un solo matiz que se satura con el conteo. La rampa `--dato-cat-*` ya está
 * ordenada por volumen y es monocroma, que es justo lo que pide una magnitud:
 * repartir estados por el círculo cromático produce la paleta arcoíris que
 * `DISENO.md` §3 prohíbe, y además obliga a leer la leyenda para saber si más
 * rojo es más o menos.
 */
export function escalaDeCalor(
  tramos: readonly TramoCalorMapa[],
  rampa: readonly string[],
): TramoDeCalor[] {
  if (tramos.length === 0 || rampa.length === 0) {
    return [];
  }
  const ordenados = [...tramos].sort((a, b) => a.desde - b.desde);
  return ordenados.map((tramo, indice) => ({
    ...tramo,
    color: colorDeLaRampa(indice, ordenados.length, rampa),
  }));
}

/**
 * El corte de cada tramo lo decide el servidor y es fijo. Si la escala se
 * recalculara contra el máximo de cada consulta, filtrar por una categoría
 * volvería intenso un municipio con tres proyectos.
 */
export function pinturaDeHexagonos(
  escala: readonly TramoDeCalor[],
): FillLayerSpecification['paint'] {
  if (escala.length === 0) {
    return {};
  }
  const pasos = escala.slice(1).flatMap((tramo) => [tramo.desde, tramo.color]);
  const color =
    escala.length === 1
      ? escala[0].color
      : (['step', ['get', 'conteo'], escala[0].color, ...pasos] as ExpressionSpecification);
  return {
    'fill-color': color,
    // Translúcido a propósito: el hexágono informa de cuántos hay, no sustituye
    // al territorio que hay debajo.
    'fill-opacity': 0.72,
  };
}

export function pinturaDeBordeHexagonos(color: string): LineLayerSpecification['paint'] {
  return { 'line-color': color, 'line-width': 0.6, 'line-opacity': 0.5 };
}

/**
 * Todo lo que no es el país, en gris apagado: un anillo del mundo con el
 * contorno del país recortado. Es una sola capa, así que no hay forma de que
 * el velo y el territorio se desincronicen al mover el mapa.
 */
export function veloFueraDelPais(pais: RegionTerritorial): Feature<Polygon | MultiPolygon> {
  const recortes = pais.poligonos
    .map((poligono) => poligono[0])
    .filter((anillo) => anillo && anillo.length > 3);
  return {
    type: 'Feature',
    geometry: { type: 'Polygon', coordinates: [ANILLO_DEL_MUNDO, ...recortes] },
    properties: {},
  };
}

/**
 * El archivo del DANE trae los nombres en mayúscula sostenida —«LA GUAJIRA»—,
 * pero la API los devuelve ya con su capitalización normal porque los toma de
 * `departments`. Comprobado contra el servidor: «Atlántico», «La Guajira».
 * Se pueden pintar tal cual; lo que no se debe es leerlos del archivo.
 */
export function coleccionDeDepartamentos(
  departamentos: readonly RegionTerritorial[],
  conteos: ReadonlyMap<string, number> = new Map(),
): FeatureCollection<MultiPolygon, PropiedadesRegion> {
  return {
    type: 'FeatureCollection',
    features: departamentos.map((departamento) => ({
      type: 'Feature',
      geometry: { type: 'MultiPolygon', coordinates: departamento.poligonos },
      properties: {
        regionId: departamento.id,
        nombre: departamento.nombre,
        proyectos: conteos.get(departamento.id) ?? 0,
      },
    })),
  };
}

/**
 * Los ocho departamentos van del mismo color. Repartirles ocho matices los
 * convertiría en ocho categorías y el mapa diría que se están comparando entre
 * sí; lo que dice es «este es el territorio del que trata la plataforma». Quien
 * separa uno de otro es el filete, no el relleno.
 */
export function pinturaDeDepartamentos(color: string): FillLayerSpecification['paint'] {
  return { 'fill-color': color, 'fill-opacity': 0.55 };
}

export function pinturaDeBordeDepartamentos(color: string): LineLayerSpecification['paint'] {
  return { 'line-color': color, 'line-width': 1.2, 'line-opacity': 0.85 };
}

/**
 * La superficie que se pulsa para entrar en un departamento.
 *
 * <p>Es invisible salvo bajo el cursor, y va en su propia capa por dos motivos:
 * está disponible en los tres modos —el mapa se abre liso y aun así hay que
 * poder entrar— y así el resalte no depende del relleno naranja, que solo
 * existe en el modo departamental.
 *
 * <p>Opacidad cero sigue recibiendo el clic: MapLibre resuelve el impacto por
 * la geometría y la visibilidad, no por lo que se llegue a ver.
 */
export function pinturaDeDepartamentoPulsable(
  color: string,
  regionResaltada: string | null,
): FillLayerSpecification['paint'] {
  return {
    'fill-color': color,
    'fill-opacity': [
      'case',
      ['==', ['get', 'regionId'], regionResaltada ?? ''],
      0.14,
      0,
    ] as ExpressionSpecification,
  };
}

/**
 * El contorno del departamento abierto. Va en el azul de marca, que en esta
 * pantalla significa «lo que has elegido», y no en el naranja de la densidad:
 * son dos lecturas distintas y compartir matiz haría pensar que el
 * departamento abierto es además el más denso.
 */
export function pinturaDeDepartamentoAbierto(color: string): LineLayerSpecification['paint'] {
  return { 'line-color': color, 'line-width': 2.4, 'line-opacity': 1 };
}

/**
 * El rectángulo que encierra a un departamento, para encuadrarlo al entrar.
 *
 * <p>Las coordenadas llegan ya en orden GeoJSON —longitud primero— porque es
 * como se sirven y como se pintan; aquí no se invierte nada, solo se recorren.
 * Devuelve `null` si la región llega sin geometría: es preferible dejar la
 * cámara donde está a saltar a un encuadre inventado.
 */
export function encuadreDeRegion(
  region: RegionTerritorial,
): [[number, number], [number, number]] | null {
  let oeste = Number.POSITIVE_INFINITY;
  let sur = Number.POSITIVE_INFINITY;
  let este = Number.NEGATIVE_INFINITY;
  let norte = Number.NEGATIVE_INFINITY;

  for (const poligono of region.poligonos) {
    for (const anillo of poligono) {
      for (const [longitud, latitud] of anillo) {
        oeste = Math.min(oeste, longitud);
        este = Math.max(este, longitud);
        sur = Math.min(sur, latitud);
        norte = Math.max(norte, latitud);
      }
    }
  }

  return Number.isFinite(oeste) && Number.isFinite(sur)
    ? [
        [oeste, sur],
        [este, norte],
      ]
    : null;
}

/**
 * El rectángulo que encierra a varias regiones a la vez.
 *
 * <p>Sirve para encuadrar el Caribe sin escribir sus coordenadas en ninguna
 * parte: la región **es** la unión de sus ocho departamentos, así que el
 * encuadre sale del mismo archivo que los dibuja. Si mañana entra o sale un
 * departamento del catálogo, el encuadre lo sigue solo.
 */
export function encuadreDeRegiones(
  regiones: readonly RegionTerritorial[],
): [[number, number], [number, number]] | null {
  const encuadres = regiones
    .map((region) => encuadreDeRegion(region))
    .filter((encuadre): encuadre is [[number, number], [number, number]] => encuadre !== null);
  if (encuadres.length === 0) {
    return null;
  }
  return [
    [
      Math.min(...encuadres.map(([[oeste]]) => oeste)),
      Math.min(...encuadres.map(([[, sur]]) => sur)),
    ],
    [
      Math.max(...encuadres.map(([, [este]]) => este)),
      Math.max(...encuadres.map(([, [, norte]]) => norte)),
    ],
  ];
}

/**
 * Los estados en su secuencia real, de borrador a archivado. El orden es
 * información: son las etapas por las que pasa un proyecto, así que ordenarlos
 * por cantidad —lo que haría un gráfico cualquiera— borraría lo único que la
 * barra puede contar bien.
 */
export const ORDEN_DE_ESTADOS: readonly EstadoProyecto[] = [
  'borrador',
  'enviado',
  'en_revision',
  'devuelto',
  'aprobado',
  'publicado',
  'rechazado',
  'archivado',
];

export interface TramoDeEstado {
  estado: EstadoProyecto;
  proyectos: number;
  /** Porcentaje del total, para el ancho del segmento. */
  porcentaje: number;
}

/**
 * Reparto por estado de un conjunto de proyectos.
 *
 * <p>Sustituye a los puntos de color que rodeaban cada marcador. Aquellos no
 * respondían nada: no decían cuántos proyectos había ni cuántos de cada estado,
 * y obligaban a consultar una leyenda para descubrirlo. Aquí la cifra va al
 * lado del color, que es lo que hace legible un reparto.
 *
 * <p>Los estados sin ningún proyecto no aparecen: un segmento de ancho cero es
 * ruido, y su ausencia ya dice que no hay ninguno.
 */
export function desgloseDeEstados(
  proyectos: readonly { estado: EstadoProyecto }[],
): TramoDeEstado[] {
  if (proyectos.length === 0) {
    return [];
  }
  const conteo = new Map<EstadoProyecto, number>();
  for (const proyecto of proyectos) {
    conteo.set(proyecto.estado, (conteo.get(proyecto.estado) ?? 0) + 1);
  }
  return ORDEN_DE_ESTADOS.filter((estado) => conteo.has(estado)).map((estado) => {
    const total = conteo.get(estado) ?? 0;
    return { estado, proyectos: total, porcentaje: (total / proyectos.length) * 100 };
  });
}

/**
 * El contorno del país, en el azul del sistema. Es el marco: dice hasta dónde
 * llega lo que la plataforma cubre. La región de la que trata se destaca
 * dentro, y por eso va en otro matiz —dos naranjas sobre el azul se leen como
 * «esto es el país, y esto de aquí es lo nuestro»—.
 */
export function pinturaDeBordePais(color: string): LineLayerSpecification['paint'] {
  return { 'line-color': color, 'line-width': 1.6, 'line-opacity': 0.9 };
}

/** Gris apagado y opaco: no se ha perdido nada, es que no nos compete. */
export function pinturaDelVelo(color: string): FillLayerSpecification['paint'] {
  return { 'fill-color': color, 'fill-opacity': 0.92 };
}

function colorDeLaRampa(indice: number, total: number, rampa: readonly string[]): string {
  if (total === 1) {
    return rampa[rampa.length - 1];
  }
  const posicion = Math.round((indice / (total - 1)) * (rampa.length - 1));
  return rampa[Math.min(Math.max(posicion, 0), rampa.length - 1)];
}
