import { ProyectoEnMapa } from '../../core/models/modelos';
import {
  agregarProyectosSinDuplicados,
  agruparProyectosPorUbicacion,
  tienePaginaSiguiente,
  claveDeUbicacion,
  proyectosConClave,
} from './mapa-territorial.logic';

const proyecto = (
  id: string,
  municipio = { id: '47', nombre: 'Santa Marta', latitud: 11.24, longitud: -74.21 },
): ProyectoEnMapa => ({
  id,
  codigo: `IDE-${id}`,
  titulo: `Proyecto ${id}`,
  estado: 'publicado',
  categoria: null,
  municipio,
  departamento: 'Magdalena',
  resumen: null,
  autor: null,
  tipo: null,
  ano: null,
});

const CIENAGA = { id: '48', nombre: 'Ciénaga', latitud: 11.0, longitud: -74.25 };

describe('presentación territorial', () => {
  it('ofrece cargar más solo cuando existe una página posterior', () => {
    expect(tienePaginaSiguiente({ number: 0, size: 100, totalElements: 101, totalPages: 2 })).toBe(
      true,
    );
    expect(tienePaginaSiguiente({ number: 1, size: 100, totalElements: 101, totalPages: 2 })).toBe(
      false,
    );
  });

  it('concatena páginas sin repetir proyectos', () => {
    expect(agregarProyectosSinDuplicados([proyecto('1')], [proyecto('1'), proyecto('2')])).toEqual([
      proyecto('1'),
      proyecto('2'),
    ]);
  });

  /**
   * Lo que sustituye al abanico. Siete proyectos en la misma coordenada son
   * **una** gota que dice siete, no siete gotas repartidas en un anillo
   * alrededor de un punto donde no hay ninguno.
   */
  it('reúne en una sola gota los proyectos que comparten coordenada', () => {
    const ubicaciones = agruparProyectosPorUbicacion(
      Array.from({ length: 7 }, (_, indice) => proyecto(String(indice + 1))),
    );

    expect(ubicaciones).toHaveLength(1);
    expect(ubicaciones[0].proyectos).toBe(7);
    expect(ubicaciones[0].latitud).toBe(11.24);
    expect(ubicaciones[0].longitud).toBe(-74.21);
  });

  /** Con uno solo la gota lo abre; con varios ninguno es «el» de esa posición. */
  it('solo ofrece proyecto que abrir cuando la ubicación tiene uno', () => {
    const [sola] = agruparProyectosPorUbicacion([proyecto('1')]);
    expect(sola.codigo).toBe('IDE-1');
    expect(sola.proyectoId).toBe('1');

    const [compartida] = agruparProyectosPorUbicacion([proyecto('1'), proyecto('2')]);
    expect(compartida.codigo).toBeNull();
    expect(compartida.proyectoId).toBeNull();
  });

  /**
   * Es la propiedad que hace que esto siga sirviendo cuando cada ubicación
   * tenga el punto de su centro poblado: lo que separa las gotas es la
   * coordenada, no el municipio.
   */
  it('separa las ubicaciones que no comparten coordenada', () => {
    const ubicaciones = agruparProyectosPorUbicacion([
      proyecto('1'),
      proyecto('2', CIENAGA),
      proyecto('3', CIENAGA),
    ]);

    expect(ubicaciones).toHaveLength(2);
    expect(ubicaciones.map(({ proyectos }) => proyectos).sort()).toEqual([1, 2]);
  });
});

/**
 * La gota que junta varios proyectos no lleva código, así que al pulsarla hay que
 * volver a sacar de la lista cargada los que están en esa coordenada. Lo que se
 * defiende aquí es que las dos operaciones usen la MISMA clave: si una redondeara
 * distinto, la gota diría nueve y la lista traería ocho.
 */
describe('proyectosConClave', () => {
  const enPunto = (id: string, latitud: number, longitud: number) =>
    ({
      id,
      codigo: id,
      titulo: `Proyecto ${id}`,
      estado: 'publicado',
      municipio: { id: 'm', nombre: 'Valledupar', latitud, longitud },
      departamento: 'Cesar',
    }) as unknown as ProyectoEnMapa;

  it('trae solo los del grupo que se pide, y ordenados', () => {
    const proyectos = [
      enPunto('C', 10.46, -73.25),
      enPunto('A', 10.46, -73.25),
      enPunto('B', 10.47, -73.25),
    ];

    const enElPunto = proyectosConClave(proyectos, claveDeUbicacion(10.46, -73.25));

    expect(enElPunto.map((proyecto) => proyecto.id)).toEqual(['A', 'C']);
  });

  /**
   * La gota lleva la clave puesta, y ese es el contrato: la que sale de agrupar
   * tiene que servir para volver a encontrar el grupo. Buscar por coordenada NO
   * vale —MapLibre cuantiza la geometría al teselar— y por eso la clave viaja en
   * las propiedades.
   */
  it('y la clave que pone la gota encuentra exactamente su grupo', () => {
    const proyectos = [
      enPunto('A', 10.46, -73.25),
      enPunto('B', 10.46, -73.25),
      enPunto('C', 10.46, -73.25),
      enPunto('D', 3.1, -76.5),
    ];

    const gotas = agruparProyectosPorUbicacion(proyectos);
    const juntada = gotas.find((gota) => gota.proyectos > 1)!;

    expect(juntada.codigo).toBeNull();
    expect(juntada.clave).toBe(claveDeUbicacion(10.46, -73.25));
    expect(proyectosConClave(proyectos, juntada.clave)).toHaveLength(juntada.proyectos);
  });
});
