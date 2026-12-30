import { PaginaApi, ProyectoEnMapa } from '../../core/models/modelos';

export function tienePaginaSiguiente(pagina: PaginaApi | null): boolean {
  return Boolean(pagina && pagina.number + 1 < pagina.totalPages);
}

export function agregarProyectosSinDuplicados(
  actuales: ProyectoEnMapa[],
  nuevos: ProyectoEnMapa[],
): ProyectoEnMapa[] {
  const existentes = new Set(actuales.map((proyecto) => proyecto.id));
  return [...actuales, ...nuevos.filter((proyecto) => !existentes.has(proyecto.id))];
}

/** Una posición del mapa con los proyectos que constan exactamente en ella. */
export interface UbicacionConProyectos {
  /** Identifica el grupo. Ver {@link proyectosConClave} para por qué hace falta. */
  clave: string;
  latitud: number;
  longitud: number;
  proyectos: number;
  /**
   * El proyecto que se abre al pulsar. Solo lo hay cuando la ubicación tiene
   * **uno**: con dos o más, ninguno es «el» de esa gota y elegir uno sería
   * arbitrario. Se distinguen en la lista del panel, que ya está en pantalla.
   */
  codigo: string | null;
  proyectoId: string | null;
}

/**
 * Reúne en una sola gota los proyectos que comparten coordenada.
 *
 * <p>Sustituye al abanico que los repartía en anillos con `icon-offset`. Aquel
 * separaba visualmente lo que el dato no separa: **la punta de cada gota
 * señalaba un sitio donde no había ningún proyecto**, y la punta es justo lo
 * que declara la coordenada. Un mapa que inventa posiciones es peor que uno que
 * agrega, porque el error no se ve.
 *
 * <p>Agrupa por la coordenada y no por el municipio a propósito. Hoy son lo
 * mismo —la única coordenada almacenada es el centroide municipal—, pero en
 * cuanto una ubicación tenga el punto de su centro poblado, los proyectos se
 * separarán solos sin tocar esta función: lo que decide la agrupación es dónde
 * consta cada uno, no de qué municipio es.
 *
 * <p>Se redondea a seis decimales —unos once centímetros— porque la comparación
 * exacta de dos `double` que salieron de la misma fila puede fallar por el
 * viaje a JSON y de vuelta, y dos gotas encimadas es exactamente lo que esto
 * evita.
 */
/**
 * La clave que decide si dos proyectos están «en el mismo punto».
 *
 * <p>Está en una función y no escrita en cada sitio porque la usan dos cosas que
 * tienen que coincidir SIEMPRE: la que junta las gotas del mapa y la que, al
 * pulsar una gota juntada, saca la lista de los que hay debajo. Si una redondeara
 * a seis decimales y la otra a cinco, la gota diría nueve y la lista traería
 * ocho, y no habría forma de ver por qué.
 */
export function claveDeUbicacion(latitud: number, longitud: number): string {
  return `${latitud.toFixed(6)}:${longitud.toFixed(6)}`;
}

/**
 * Los proyectos de un grupo, por su clave, en el mismo orden en que se agruparon.
 *
 * <p><strong>Por qué se busca por clave y no por coordenada.</strong> Porque la
 * coordenada que devuelve el mapa NO es la que se le dio. MapLibre tesela la
 * fuente GeoJSON y cuantiza la geometría, así que la gota del punto
 * `11.528588 / -72.911795` vuelve del clic como `11.528596 / -72.911797`.
 * Comparando esos números —a seis decimales o a los que sean— nunca casan, la
 * lista sale vacía y **pulsar la gota no hace nada**, que es exactamente el fallo
 * que se estaba arreglando.
 *
 * <p>La clave, en cambio, viaja en las **propiedades** de la gota, y esas pasan
 * intactas. No es duplicar el dato: es darle identidad al grupo, que es lo que
 * hace falta para volver a encontrarlo. La lista sigue sin viajar.
 */
export function proyectosConClave(
  proyectos: readonly ProyectoEnMapa[],
  clave: string,
): ProyectoEnMapa[] {
  return proyectos
    .filter(
      (proyecto) =>
        claveDeUbicacion(proyecto.municipio.latitud, proyecto.municipio.longitud) === clave,
    )
    .sort((a, b) => a.id.localeCompare(b.id));
}

export function agruparProyectosPorUbicacion(
  proyectos: readonly ProyectoEnMapa[],
): UbicacionConProyectos[] {
  const grupos = new Map<string, ProyectoEnMapa[]>();
  for (const proyecto of proyectos) {
    const clave = claveDeUbicacion(proyecto.municipio.latitud, proyecto.municipio.longitud);
    const grupo = grupos.get(clave) ?? [];
    grupo.push(proyecto);
    grupos.set(clave, grupo);
  }

  return [...grupos.entries()].map(([clave, grupo]) => {
    const ordenados = [...grupo].sort((a, b) => a.id.localeCompare(b.id));
    const unico = ordenados.length === 1 ? ordenados[0] : null;
    return {
      clave,
      latitud: ordenados[0].municipio.latitud,
      longitud: ordenados[0].municipio.longitud,
      proyectos: ordenados.length,
      codigo: unico?.codigo ?? null,
      proyectoId: unico?.id ?? null,
    };
  });
}
