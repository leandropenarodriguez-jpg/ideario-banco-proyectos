import {
  CeldaAgregadaMapa,
  CeldaCalorMapa,
  EstadoProyecto,
  RegionTerritorial,
  TramoCalorMapa,
} from '../../core/models/modelos';
import {
  coleccionDeAgregados,
  coleccionDeDepartamentos,
  coleccionDeHexagonos,
  desgloseDeEstados,
  encuadreDeRegion,
  escalaDeCalor,
  pinturaDeDepartamentoPulsable,
  pinturaDeHexagonos,
  siguienteZoomHexagonal,
  veloFueraDelPais,
} from './capas-mapa';

const RAMPA = ['#c9defb', '#a9caf9', '#86b4f7', '#5f9bf4', '#3b7ef0', '#1e5ad0'];

const TRAMOS: TramoCalorMapa[] = [
  { desde: 1, hasta: 2 },
  { desde: 3, hasta: 5 },
  { desde: 6, hasta: 10 },
  { desde: 11, hasta: null },
];

// Como los manda el servidor: pares latitud-longitud y sin repetir el primero.
const celda = (indice: string, proyectos: number): CeldaCalorMapa => ({
  indice,
  proyectos,
  vertices: [
    [11.2, -74.2],
    [11.25, -74.1],
    [11.2, -74.0],
    [11.1, -74.0],
    [11.05, -74.1],
    [11.1, -74.2],
  ],
});

describe('marcadores hexagonales progresivos', () => {
  it('ubica cada gota en el centro recibido y conserva el conteo completo', () => {
    const celdas: CeldaAgregadaMapa[] = [
      { indice: '1:4:8', proyectos: 7, latitud: 11.24, longitud: -74.2 },
      { indice: '1:5:8', proyectos: 2, latitud: 10.98, longitud: -74.1 },
    ];

    const coleccion = coleccionDeAgregados(celdas, 1);

    expect(coleccion.features).toHaveLength(2);
    expect(coleccion.features[0].geometry.coordinates).toEqual([-74.2, 11.24]);
    expect(coleccion.features.map((rasgo) => rasgo.properties.proyectos)).toEqual([7, 2]);
    expect(coleccion.features.every((rasgo) => rasgo.properties.resolucion === 1)).toBe(true);
  });

  it('avanza por los cuatro tamaños hasta entregar el relevo al municipio', () => {
    expect([0, 1, 2, 3].map(siguienteZoomHexagonal)).toEqual([8, 10, 12, 13]);
  });
});

describe('capa de calor hexagonal', () => {
  it('pinta una celda por hexágono conservando el conteo del servidor', () => {
    const coleccion = coleccionDeHexagonos([celda('3:1:2', 4), celda('3:2:2', 12)]);

    expect(coleccion.features).toHaveLength(2);
    expect(coleccion.features[0].geometry.type).toBe('Polygon');
    expect(coleccion.features.map((rasgo) => rasgo.properties.conteo)).toEqual([4, 12]);
  });

  it('invierte el par a longitud-latitud y cierra el anillo', () => {
    const [anillo] = coleccionDeHexagonos([celda('3:1:2', 4)]).features[0].geometry.coordinates;

    expect(anillo[0]).toEqual([-74.2, 11.2]);
    expect(anillo).toHaveLength(7);
    expect(anillo[6]).toEqual(anillo[0]);
  });

  it('usa un solo matiz que se satura, del más claro al más oscuro', () => {
    const escala = escalaDeCalor(TRAMOS, RAMPA);

    expect(escala.map((tramo) => tramo.color)).toEqual([RAMPA[0], RAMPA[2], RAMPA[3], RAMPA[5]]);
    expect(new Set(escala.map((tramo) => tramo.color)).size).toBe(escala.length);
  });

  it('ordena los tramos aunque el servidor los mande desordenados', () => {
    const escala = escalaDeCalor([TRAMOS[2], TRAMOS[0], TRAMOS[1]], RAMPA);

    expect(escala.map((tramo) => tramo.desde)).toEqual([1, 3, 6]);
  });

  it('corta en los umbrales del servidor y no en el máximo de la consulta', () => {
    const pintura = pinturaDeHexagonos(escalaDeCalor(TRAMOS, RAMPA)) ?? {};

    expect(pintura['fill-color']).toEqual([
      'step',
      ['get', 'conteo'],
      RAMPA[0],
      3,
      RAMPA[2],
      6,
      RAMPA[3],
      11,
      RAMPA[5],
    ]);
  });

  it('no pinta nada cuando el servidor no entrega escala', () => {
    expect(escalaDeCalor([], RAMPA)).toEqual([]);
    expect(pinturaDeHexagonos([])).toEqual({});
  });
});

describe('mapa departamental', () => {
  const pais: RegionTerritorial = {
    id: '1',
    nombre: 'Colombia',
    codigoDane: '170',
    poligonos: [
      [
        [
          [-79, -4],
          [-66, -4],
          [-66, 13],
          [-79, 13],
          [-79, -4],
        ],
      ],
    ],
  };

  it('recorta el país del velo en vez de dibujarlo encima', () => {
    const velo = veloFueraDelPais(pais);
    const anillos = (velo.geometry as { coordinates: number[][][] }).coordinates;

    expect(anillos).toHaveLength(2);
    expect(anillos[0][0]).toEqual([-180, -85]);
    expect(anillos[1]).toEqual(pais.poligonos[0][0]);
  });

  /**
   * El contorno real del DANE llega en once trozos: el continente y diez islas,
   * y tres de ellas son San Andrés, Providencia y Santa Catalina. Si el velo
   * solo recortara el trozo grande, el archipiélago quedaría bajo el gris, y es
   * uno de los ocho departamentos de los que trata la plataforma.
   */
  it('recorta también las islas, no solo el continente', () => {
    const archipielago: RegionTerritorial = {
      ...pais,
      poligonos: [
        pais.poligonos[0],
        [
          [
            [-81.74, 12.48],
            [-81.69, 12.48],
            [-81.69, 12.59],
            [-81.74, 12.59],
            [-81.74, 12.48],
          ],
        ],
      ],
    };

    const velo = veloFueraDelPais(archipielago);
    const anillos = (velo.geometry as { coordinates: number[][][] }).coordinates;

    expect(anillos).toHaveLength(3);
    expect(anillos[2]).toEqual(archipielago.poligonos[1][0]);
  });

  it('arma un rasgo por departamento y le deja el identificador de la tabla', () => {
    const coleccion = coleccionDeDepartamentos(
      [
        { id: '6', nombre: 'Bolívar', codigoDane: '13', poligonos: pais.poligonos },
        { id: '1', nombre: 'Atlántico', codigoDane: '08', poligonos: pais.poligonos },
      ],
      new Map([['6', 14]]),
    );

    expect(coleccion.features).toHaveLength(2);
    expect(coleccion.features[0].properties.regionId).toBe('6');
    expect(coleccion.features[0].properties.proyectos).toBe(14);
    expect(coleccion.features[1].properties.proyectos).toBe(0);
    expect(coleccion.features[0].geometry.type).toBe('MultiPolygon');
  });
});

describe('entrada en un departamento', () => {
  const bolivar: RegionTerritorial = {
    id: '6',
    nombre: 'Bolívar',
    codigoDane: '13',
    poligonos: [
      [
        [
          [-75.6, 8.3],
          [-73.9, 8.3],
          [-73.9, 10.9],
          [-75.6, 10.9],
          [-75.6, 8.3],
        ],
      ],
      // Un segundo polígono más al norte: el encuadre tiene que abarcarlo.
      [
        [
          [-75.9, 10.2],
          [-75.4, 10.2],
          [-75.4, 11.3],
          [-75.9, 11.3],
          [-75.9, 10.2],
        ],
      ],
    ],
  };

  it('encierra todos los polígonos del departamento y no solo el primero', () => {
    expect(encuadreDeRegion(bolivar)).toEqual([
      [-75.9, 8.3],
      [-73.9, 11.3],
    ]);
  });

  it('no inventa encuadre cuando la región llega sin geometría', () => {
    expect(encuadreDeRegion({ ...bolivar, poligonos: [] })).toBeNull();
  });

  it('solo tiñe el departamento bajo el cursor y deja el resto invisible', () => {
    const pintura = pinturaDeDepartamentoPulsable('#1063f0', '6');

    expect(pintura?.['fill-opacity']).toEqual(['case', ['==', ['get', 'regionId'], '6'], 0.14, 0]);
  });

  it('deja la superficie pulsable sin teñir mientras no haya cursor encima', () => {
    const pintura = pinturaDeDepartamentoPulsable('#1063f0', null);

    expect(pintura?.['fill-opacity']).toEqual(['case', ['==', ['get', 'regionId'], ''], 0.14, 0]);
  });
});

describe('reparto por estado del departamento', () => {
  const proyecto = (estado: EstadoProyecto) => ({ estado });

  it('cuenta cada estado y lo deja en su secuencia, no por cantidad', () => {
    const reparto = desgloseDeEstados([
      proyecto('publicado'),
      proyecto('enviado'),
      proyecto('publicado'),
      proyecto('devuelto'),
      proyecto('publicado'),
      proyecto('enviado'),
    ]);

    expect(reparto.map((tramo) => tramo.estado)).toEqual(['enviado', 'devuelto', 'publicado']);
    expect(reparto.map((tramo) => tramo.proyectos)).toEqual([2, 1, 3]);
  });

  it('reparte el ancho en porcentaje del total', () => {
    const reparto = desgloseDeEstados([
      proyecto('aprobado'),
      proyecto('aprobado'),
      proyecto('rechazado'),
      proyecto('rechazado'),
    ]);

    expect(reparto.map((tramo) => tramo.porcentaje)).toEqual([50, 50]);
  });

  it('omite los estados sin ningún proyecto en vez de dibujarlos a cero', () => {
    const reparto = desgloseDeEstados([proyecto('borrador')]);

    expect(reparto).toEqual([{ estado: 'borrador', proyectos: 1, porcentaje: 100 }]);
  });

  it('no reparte nada cuando el departamento no tiene proyectos visibles', () => {
    expect(desgloseDeEstados([])).toEqual([]);
  });
});
