import { LimitesMapa } from '../models/modelos';

export type LimitesParaMapa = [[number, number], [number, number]];

interface PuntoTerritorial {
  longitud: number;
  latitud: number;
}

/**
 * Traduce el contrato territorial del backend al orden que espera MapLibre.
 * El mapa completo y sus vistas resumidas deben pasar siempre por aquí para
 * no mantener encuadres distintos del mismo territorio.
 */
export function limitesParaMapa(limites: LimitesMapa): LimitesParaMapa {
  return [
    [limites.oeste, limites.sur],
    [limites.este, limites.norte],
  ];
}

/** Respaldo para servidores anteriores que aún no publican límites oficiales. */
export function limitesDePuntos(puntos: readonly PuntoTerritorial[]): LimitesParaMapa | undefined {
  if (puntos.length < 2) {
    return undefined;
  }
  const longitudes = puntos.map((punto) => punto.longitud);
  const latitudes = puntos.map((punto) => punto.latitud);
  return [
    [Math.min(...longitudes), Math.min(...latitudes)],
    [Math.max(...longitudes), Math.max(...latitudes)],
  ];
}
