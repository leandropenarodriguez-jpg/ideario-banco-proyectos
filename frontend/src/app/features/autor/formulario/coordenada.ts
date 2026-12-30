import { UbicacionDeFicha } from '../../../core/models/modelos';

/**
 * Lo que hace falta para situar un proyecto, sin nada de mapa.
 *
 * <p>Vive aparte del componente a propósito: leer lo que el autor escribe,
 * decidir si un punto es creíble y reemplazar un elemento de la lista son
 * decisiones que se pueden probar sin montar MapLibre, y una prueba que no
 * necesita un lienzo WebGL es la que sigue corriendo dentro de cinco años.
 */

/**
 * Caja que envuelve a Colombia continental **y** al archipiélago de San Andrés,
 * Providencia y Santa Catalina, con los cayos del norte incluidos.
 *
 * <p>No pretende ser la frontera: es un filtro de disparates. Su trabajo real es
 * cazar el error más frecuente con coordenadas —cambiar latitud por longitud—,
 * que aquí se detecta solo: una longitud colombiana ronda los −73, y −73 nunca
 * es una latitud válida en este país. Sin esta comprobación, ese punto acaba en
 * mitad del océano Índico y nadie lo nota hasta verlo en el mapa.
 *
 * <p>La frontera de verdad —punto dentro del polígono del municipio— es una
 * comprobación más cara que exige la geometría oficial en el servidor. Se deja
 * anotada, no fingida: aquí solo se avisa de la distancia al centroide.
 */
export const COLOMBIA = {
  latitudMinima: -4.5,
  latitudMaxima: 16,
  longitudMinima: -82.5,
  longitudMaxima: -66.5,
} as const;

export function dentroDeColombia(latitud: number, longitud: number): boolean {
  return (
    latitud >= COLOMBIA.latitudMinima &&
    latitud <= COLOMBIA.latitudMaxima &&
    longitud >= COLOMBIA.longitudMinima &&
    longitud <= COLOMBIA.longitudMaxima
  );
}

/** Un punto con sus dos números, o nada. Nunca la mitad. */
export interface Punto {
  readonly latitud: number;
  readonly longitud: number;
}

/**
 * Lee lo que el autor escribió en un campo de coordenada.
 *
 * <p>Acepta la coma decimal porque el teclado de aquí escribe `11,5448` y
 * rechazarlo sería castigar al usuario por usar su propio idioma. Acepta
 * también el par entero pegado de un tirón —`11,5448, -72,9072` o
 * `11.5448, -72.9072`—, que es exactamente lo que se copia de Google Maps: si
 * el sistema obliga a partirlo a mano en dos campos, la mitad de las veces se
 * pega mal y el proyecto acaba en otro sitio.
 *
 * <p>Devuelve `null` cuando no hay nada que leer, y nunca un número a medias.
 */
export function leerCoordenada(texto: string): number | null {
  const limpio = texto.trim().replace(',', '.');
  if (!limpio || !/^[+-]?\d+(\.\d+)?$/.test(limpio)) {
    return null;
  }
  const valor = Number(limpio);
  return Number.isFinite(valor) ? valor : null;
}

/**
 * Reconoce un par completo pegado en un solo campo.
 *
 * <p>La dificultad está en que la coma hace dos trabajos incompatibles: separa
 * los dos números en `11.5448, -72.9072` y es el decimal en `11,5448`. Tratarla
 * siempre como separador parte por la mitad el número que el autor acaba de
 * escribir y lo deja en un `11` que parece correcto; por eso solo se acepta el
 * par cuando el separador es inequívoco —punto y coma, o un espacio— o cuando
 * los decimales van con punto y la coma no puede ser otra cosa.
 *
 * <p>Devuelve `null` ante cualquier duda, y entonces el texto se lee como un
 * solo número. Es la respuesta correcta: adivinar mal reparte una coordenada
 * entre dos campos y sitúa el proyecto en otro sitio sin avisar.
 */
export function leerParPegado(texto: string): Punto | null {
  const limpio = texto.trim();
  const troceado = limpio.includes(';')
    ? limpio.split(';')
    : /\s/.test(limpio)
      ? limpio.split(/\s+/)
      : limpio.includes('.') && limpio.includes(',')
        ? limpio.split(',')
        : null;
  if (!troceado) {
    return null;
  }
  const partes = troceado
    .map((parte) => parte.trim().replace(/[,;]$/, ''))
    .filter((parte) => parte.length > 0);
  if (partes.length !== 2) {
    return null;
  }
  const latitud = leerCoordenada(partes[0]);
  const longitud = leerCoordenada(partes[1]);
  if (latitud === null || longitud === null) {
    return null;
  }
  return { latitud, longitud };
}

const RADIO_TERRESTRE_KM = 6371;

/**
 * Distancia sobre la esfera. Es la fórmula del haversine, suficiente y de
 * sobra: aquí se usa para decir «tu punto está a 40 km de la cabecera», no para
 * navegar, y a esa escala el achatamiento de la Tierra no cambia el aviso.
 */
export function distanciaEnKm(origen: Punto, destino: Punto): number {
  const aRadianes = (grados: number) => (grados * Math.PI) / 180;
  const deltaLatitud = aRadianes(destino.latitud - origen.latitud);
  const deltaLongitud = aRadianes(destino.longitud - origen.longitud);
  const a =
    Math.sin(deltaLatitud / 2) ** 2 +
    Math.cos(aRadianes(origen.latitud)) *
      Math.cos(aRadianes(destino.latitud)) *
      Math.sin(deltaLongitud / 2) ** 2;
  return 2 * RADIO_TERRESTRE_KM * Math.asin(Math.min(1, Math.sqrt(a)));
}

/**
 * A partir de esta distancia al centroide del municipio se avisa. No se
 * bloquea: un resguardo o una vereda pueden estar lejísimos de la cabecera y el
 * autor sabe dónde trabaja mejor que el sistema. Bloquearlo convertiría un aviso
 * útil en un muro contra el caso legítimo.
 */
export const DISTANCIA_QUE_EXTRAÑA_KM = 60;

/**
 * Seis decimales, que es la precisión con la que se guarda: unos 11 cm en el
 * ecuador. Más decimales son ruido —el clic del ratón no distingue milímetros—
 * y además el servidor los recortaría, dejando la pantalla diciendo un número
 * distinto del guardado.
 */
export const DECIMALES = 6;

export function redondear(valor: number): number {
  return Number(valor.toFixed(DECIMALES));
}

/** El punto de una ubicación, o nada si aún no se ha situado. */
export function puntoDe(ubicacion: UbicacionDeFicha): Punto | null {
  return ubicacion.latitud !== null && ubicacion.longitud !== null
    ? { latitud: ubicacion.latitud, longitud: ubicacion.longitud }
    : null;
}

/**
 * Reemplaza una ubicación de la lista sin tocar las demás. Devuelve una lista
 * nueva porque la ficha es un `signal` y una mutación en sitio no dispara ni el
 * repintado ni el autoguardado: el autor vería su punto puesto y el servidor no
 * se enteraría nunca.
 */
export function conUbicacion(
  lista: readonly UbicacionDeFicha[],
  indice: number,
  cambio: Partial<UbicacionDeFicha>,
): UbicacionDeFicha[] {
  return lista.map((ubicacion, posicion) =>
    posicion === indice ? { ...ubicacion, ...cambio } : ubicacion,
  );
}

/** Una ubicación recién declarada: municipio elegido y sin punto todavía. */
export function ubicacionNueva(municipioId: string): UbicacionDeFicha {
  return {
    municipioId,
    centroPoblado: null,
    resguardo: null,
    poblacionAfectada: false,
    poblacionObjetivo: false,
    latitud: null,
    longitud: null,
  };
}
