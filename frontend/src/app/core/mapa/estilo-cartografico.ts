import type { StyleSpecification } from 'maplibre-gl';

import { LimitesMapa } from '../models/modelos';

/** Encuadre por defecto del Caribe colombiano cuando el servidor no envía uno. */
export const LIMITES_CARIBE_POR_DEFECTO: LimitesMapa = {
  oeste: -76.5,
  sur: 7.4,
  este: -71.0,
  norte: 12.6,
};

/**
 * Cartografía base local sin dependencias externas.
 *
 * <p>Cuando el proveedor de teselas externas (OpenFreeMap) tarda demasiado o
 * queda bloqueado por la red institucional, MapLibre cambia a este lienzo
 * limpio para que los polígonos DANE del país y del Caribe, las celdas de calor
 * y los pines de proyectos sigan funcionando al 100% sin bloquear la vista.
 */
export function estiloCartograficoRespaldo(): StyleSpecification {
  return {
    version: 8,
    name: 'Ideario Cartografía Simplificada',
    sources: {},
    layers: [
      {
        id: 'ideario-fondo-respaldo',
        type: 'background',
        paint: {
          'background-color': '#eef3f7',
        },
      },
    ],
  };
}
