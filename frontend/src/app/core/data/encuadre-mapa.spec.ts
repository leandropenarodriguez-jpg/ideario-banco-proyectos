import { describe, expect, it } from 'vitest';

import { limitesDePuntos, limitesParaMapa } from './encuadre-mapa';

describe('encuadre compartido del mapa', () => {
  it('conserva oeste-sur y este-norte en el orden de MapLibre', () => {
    expect(
      limitesParaMapa({
        oeste: -77.2,
        sur: 7.1,
        este: -71.9,
        norte: 13.6,
      }),
    ).toEqual([
      [-77.2, 7.1],
      [-71.9, 13.6],
    ]);
  });

  it('obtiene un encuadre de respaldo a partir de los municipios', () => {
    expect(
      limitesDePuntos([
        { longitud: -74.2, latitud: 11.2 },
        { longitud: -72.9, latitud: 10.4 },
        { longitud: -75.5, latitud: 9.8 },
      ]),
    ).toEqual([
      [-75.5, 9.8],
      [-72.9, 11.2],
    ]);
  });
});
