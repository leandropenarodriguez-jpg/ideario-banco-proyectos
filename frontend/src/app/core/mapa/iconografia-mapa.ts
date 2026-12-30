import { Injectable } from '@angular/core';
import type {
  ExpressionSpecification,
  FilterSpecification,
  Map as MapLibreMap,
  SymbolLayerSpecification,
} from 'maplibre-gl';

import { prepararMapLibre } from '../data/arranque-maplibre';

export const IMAGEN_GOTA_TERRITORIAL = 'gota-territorial-ideario';

/**
 * La gota del proyecto elegido. Misma forma, otro color.
 *
 * <p>Es otra imagen y no una variación de pintura porque el pin es un sprite
 * dibujado en lienzo: su color vive en los píxeles, no en una propiedad que se
 * pueda cambiar por expresión. Dos imágenes registradas es lo que permite que
 * una sola capa elija entre las dos según el dato.
 */
export const IMAGEN_GOTA_ELEGIDA = 'gota-territorial-elegida';

export interface ColoresGotaTerritorial {
  papel: string;
  borde: string;
  texto: string;
  /**
   * El color de la gota elegida. Ver {@link IMAGEN_GOTA_ELEGIDA}.
   *
   * <p>Opcional: hay mapas sin selección —la portada, sin ir más lejos— y
   * obligarlos a inventarse un color para algo que nunca van a dibujar sería
   * pedirles que mientan. Sin él, la gota elegida se pinta como las demás.
   */
  elegida?: string;
}

/**
 * La única propiedad que una gota escribe dentro.
 *
 * <p>Está aquí y no repetida en cada mapa porque es un **contrato entre la
 * fuente y la capa**: la fuente tiene que traer este nombre y la capa lo lee.
 * Escrito en dos sitios, el día que uno cambie el otro pintará `undefined` sin
 * avisar.
 */
export const CONTEO_DE_GOTA = 'proyectos';

export interface CapaDeGotas {
  id: string;
  source: string;
  visibility: 'visible' | 'none';
  minzoom?: number;
  maxzoom?: number;
  filter?: FilterSpecification;
  /**
   * Qué gotas están elegidas, por su código. Las que estén cambian de imagen y
   * se levantan unos píxeles; el resto se quedan como están.
   *
   * <p>Es una LISTA y no un código porque la selección dejó de tener un solo
   * hueco: se pueden comparar varios proyectos a la vez y los pines de todos
   * ellos tienen que verse marcados, no solo el último.
   *
   * <p>Va como expresión sobre el dato y no como una segunda capa filtrada
   * porque dos capas sobre la misma fuente se pisan el orden de dibujo al hacer
   * zoom, y la elegida acababa a veces por debajo de sus vecinas.
   */
  elegidas?: readonly string[];
  /**
   * Y qué GRUPOS están enteros en la selección, para las gotas que juntan
   * varios. Plural: dos gotas juntadas pueden estar elegidas a la vez —once
   * proyectos de un sitio más dos de otro—, y una bandera de un solo hueco no
   * puede decir dos cosas.
   */
  clavesAbiertas?: readonly string[];
}

/**
 * El bloque `layout` de una capa de símbolos, sin el `undefined`.
 *
 * <p>Se nombra una vez para que las dos funciones de abajo declaren el tipo
 * EXACTO que MapLibre espera en cada propiedad, en vez de un `unknown` con
 * conversión a ciegas. Las expresiones sí se convierten —el tipo de una
 * expresión de MapLibre es recursivo y TypeScript no lo infiere desde un
 * literal—, pero se convierten al tipo real de la propiedad, así que un error de
 * nombre de propiedad sigue saltando en compilación.
 */
type LayoutDeSimbolo = NonNullable<SymbolLayerSpecification['layout']>;

/**
 * Qué imagen usa cada gota según la selección.
 *
 * <p>Está fuera de {@link IconografiaMapa#capa} porque hacen falta las mismas
 * dos expresiones en dos momentos distintos: al construir la capa y al cambiar
 * la selección sobre una capa ya montada —que es lo normal, porque reconstruir
 * las dieciséis capas con cada clic sería absurdo—. Escritas dos veces, un día
 * el pin del mapa y el de la lista dirían cosas distintas.
 */
export function imagenDeGotaSegunSeleccion(
  elegidas: readonly string[],
  gruposAbiertos: readonly string[] = [],
): LayoutDeSimbolo['icon-image'] {
  const condicion = condicionDeGotaElegida(elegidas, gruposAbiertos);
  return condicion
    ? (['case', condicion, IMAGEN_GOTA_ELEGIDA, IMAGEN_GOTA_TERRITORIAL] as unknown as
        LayoutDeSimbolo['icon-image'])
    : IMAGEN_GOTA_TERRITORIAL;
}

/**
 * Cuándo una gota está elegida: **por su código o por su grupo**.
 *
 * <p>Lo segundo hace falta porque la gota que junta varios proyectos no tiene
 * código —no hay uno que la represente—, así que la condición por código no la
 * alcanzaba nunca: se abría su lista y el pin se quedaba igual que los demás, sin
 * decir dónde se estaba. La clave del grupo sí la identifica.
 */
function condicionDeGotaElegida(
  elegidas: readonly string[],
  gruposAbiertos: readonly string[],
): ExpressionSpecification | null {
  const porCodigo: ExpressionSpecification | null = elegidas.length
    ? ['in', ['get', 'codigo'], ['literal', [...elegidas]]]
    : null;
  const porGrupo: ExpressionSpecification | null = gruposAbiertos.length
    ? ['in', ['get', 'clave'], ['literal', [...gruposAbiertos]]]
    : null;
  if (porCodigo && porGrupo) {
    return ['any', porCodigo, porGrupo];
  }
  return porCodigo ?? porGrupo;
}

/**
 * El salto de las gotas elegidas: seis píxeles hacia arriba.
 *
 * <p>Va en {@code icon-offset} y NO en {@code icon-translate}, que fue el primer
 * intento y rompía la capa entera: {@code icon-translate} solo admite
 * expresiones de ZOOM, así que una expresión por dato la deja inválida y
 * MapLibre se queda sin dibujarla, sin error ninguno en consola.
 * {@code icon-offset} sí es por dato.
 */
export function saltoDeGotaSegunSeleccion(
  elegidas: readonly string[],
  gruposAbiertos: readonly string[] = [],
): LayoutDeSimbolo['icon-offset'] {
  const condicion = condicionDeGotaElegida(elegidas, gruposAbiertos);
  return (
    condicion ? ['case', condicion, ['literal', [0, -6]], ['literal', [0, 0]]] : [0, 0]
  ) as unknown as LayoutDeSimbolo['icon-offset'];
}

/** Cuándo se juntan dos gotas. Lo decide cada mapa; cómo se cuentan, no. */
export interface AgrupacionDeGotas {
  /** Distancia en píxeles a la que dos gotas se funden en una. */
  radio: number;
  /** Zoom a partir del cual ya no se agrupa nada. */
  zoomMaximo: number;
}

/**
 * Iconografía cartográfica de Ideario.
 *
 * Cumple el mismo papel que `Icono` en el DOM: una sola clase registra la forma
 * aprobada y todas las vistas la consumen. El mapa territorial decide datos y
 * escalas; esta clase solo conoce cómo se construye el pin y cómo se compone
 * su cifra dentro del círculo central.
 */
@Injectable({ providedIn: 'root' })
export class IconografiaMapa {
  constructor() {
    // Una única frontera de arranque para todos los mapas, pero dentro del
    // bloque diferido: las rutas que no tienen cartografía no pagan MapLibre.
    prepararMapLibre();
  }

  registrar(mapa: MapLibreMap, colores: ColoresGotaTerritorial): void {
    if (mapa.hasImage(IMAGEN_GOTA_TERRITORIAL)) {
      return;
    }
    this.dibujarGota(mapa, IMAGEN_GOTA_TERRITORIAL, colores.borde, colores.papel);
    // La misma gota en el color de lo elegido. Se registra siempre, aunque no
    // haya nada seleccionado: una capa que apunta a una imagen que no existe no
    // dibuja nada y tampoco avisa.
    this.dibujarGota(mapa, IMAGEN_GOTA_ELEGIDA, colores.elegida ?? colores.borde, colores.papel);
  }

  private dibujarGota(mapa: MapLibreMap, nombre: string, relleno: string, centro: string): void {
    const escala = 2;
    const lienzo = document.createElement('canvas');
    lienzo.width = 36 * escala;
    lienzo.height = 46 * escala;
    const contexto = lienzo.getContext('2d');
    if (!contexto) {
      throw new Error('El navegador no pudo preparar la iconografía del mapa');
    }

    contexto.scale(escala, escala);
    contexto.beginPath();
    contexto.moveTo(18, 45);
    contexto.bezierCurveTo(15, 37, 3, 29, 3, 18);
    contexto.bezierCurveTo(3, 8.5, 9.7, 2, 18, 2);
    contexto.bezierCurveTo(26.3, 2, 33, 8.5, 33, 18);
    contexto.bezierCurveTo(33, 29, 21, 37, 18, 45);
    contexto.closePath();
    contexto.fillStyle = relleno;
    contexto.fill();

    // Centro claro del pin de referencia. No es otro marcador: forma parte de
    // la misma imagen y sirve de soporte estable para el conteo.
    contexto.beginPath();
    contexto.arc(18, 17, 7.5, 0, Math.PI * 2);
    contexto.fillStyle = centro;
    contexto.fill();

    mapa.addImage(nombre, contexto.getImageData(0, 0, lienzo.width, lienzo.height), {
      pixelRatio: escala,
    });
  }

  /**
   * Opciones de agrupación de una fuente de gotas. **Toda fuente que agrupe
   * tiene que salir de aquí.**
   *
   * <p>La pieza que faltaba es `clusterProperties`. Sin ella MapLibre solo sabe
   * contar puntos, así que la gota agrupada no tenía más remedio que escribir
   * `point_count` —cuántos municipios se juntaron— mientras la gota suelta
   * escribía proyectos. Misma forma, mismo tamaño, mismo color y **dos
   * magnitudes distintas**: por eso la cifra bailaba al hacer zoom sin que nada
   * fallara. Ahora el grupo trae la suma de los proyectos de sus gotas y las dos
   * capas dicen lo mismo.
   *
   * <p>Y por eso `capa()` ya no admite elegir qué se escribe: la opción existía
   * solo para poder configurar esa contradicción.
   */
  agrupacion(opciones: AgrupacionDeGotas) {
    return {
      cluster: true,
      clusterRadius: opciones.radio,
      clusterMaxZoom: opciones.zoomMaximo,
      clusterProperties: {
        [CONTEO_DE_GOTA]: ['+', ['get', CONTEO_DE_GOTA]],
      },
    } as const;
  }

  capa(configuracion: CapaDeGotas, colores: ColoresGotaTerritorial): SymbolLayerSpecification {
    const conteo = CONTEO_DE_GOTA;
    return {
      id: configuracion.id,
      type: 'symbol',
      source: configuracion.source,
      filter: configuracion.filter ?? ['>', ['get', conteo], 0],
      minzoom: configuracion.minzoom,
      maxzoom: configuracion.maxzoom,
      layout: {
        visibility: configuracion.visibility,
        'icon-image': imagenDeGotaSegunSeleccion(
          configuracion.elegidas ?? [],
          configuracion.clavesAbiertas ?? [],
        ),
        // Sin desplazamiento: la punta cae en la coordenada y en ninguna otra
        // parte. Separar aquí dos gotas que comparten posición las movería a un
        // sitio donde no hay nada, que es lo que hacía el abanico retirado.
        'icon-anchor': 'bottom',
        // El salto de las elegidas. El porqué de `icon-offset`, en la función.
        ...(configuracion.elegidas?.length || configuracion.clavesAbiertas?.length
          ? {
              'icon-offset': saltoDeGotaSegunSeleccion(
                configuracion.elegidas ?? [],
                configuracion.clavesAbiertas ?? [],
              ),
            }
          : {}),
        'icon-allow-overlap': true,
        'text-field': ['to-string', ['get', conteo]],
        'text-size': 12,
        'text-font': ['Noto Sans Regular'],
        'text-offset': [0, -2.35],
        'text-allow-overlap': true,
      },
      paint: {
        'text-color': colores.texto,
        'text-halo-color': colores.papel,
        'text-halo-width': 0.4,
      },
    };
  }
}
