import { describe, expect, it } from 'vitest';

import type { MunicipioCatalogo } from '../../core/models/modelos';
import { buscarMunicipios } from './busqueda-municipios';

const municipios: MunicipioCatalogo[] = [
  { id: '1', nombre: 'Santa Marta', codigoDane: '47001', latitud: 11.2408, longitud: -74.199 },
  { id: '2', nombre: 'Ciénaga', codigoDane: '47189', latitud: 11.0064, longitud: -74.2464 },
  { id: '3', nombre: 'Valledupar', codigoDane: '20001', latitud: 10.4631, longitud: -73.2532 },
];

describe('buscarMunicipios', () => {
  it('conserva el catálogo completo cuando todavía no hay búsqueda', () => {
    const resultado = buscarMunicipios(municipios, '');

    expect(resultado.map((municipio) => municipio.id)).toEqual(['1', '2', '3']);
  });

  it('busca por nombre sin exigir tildes', () => {
    expect(buscarMunicipios(municipios, 'cienaga')[0]?.id).toBe('2');
  });

  it('reduce las opciones conforme se escribe el nombre', () => {
    expect(buscarMunicipios(municipios, 'valle').map((municipio) => municipio.nombre)).toEqual([
      'Valledupar',
    ]);
  });
});
