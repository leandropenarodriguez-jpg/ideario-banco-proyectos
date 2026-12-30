import { Injectable, signal } from '@angular/core';

import { Recorte, SIN_RECORTE } from '../../shared/filtros/recorte-en-url';

/** Un recorte con nombre, para volver a él sin rearmarlo. */
export interface VistaGuardada {
  readonly nombre: string;
  readonly recorte: Recorte;
  /** ISO. Se enseña para distinguir dos vistas parecidas. */
  readonly guardadaEl: string;
}

/**
 * Dónde viven. El nombre lleva versión porque la forma del recorte puede cambiar
 * y una vista de una versión anterior restituiría un recorte distinto del que se
 * guardó, que es peor que perderla.
 */
const LLAVE = 'ideario.analisis.vistas.v1';

/**
 * Tope de vistas guardadas.
 *
 * <p>No es una restricción técnica: veinte recortes con nombre en una lista sin
 * jerarquía no se recorren, se sufren. Al llegar al tope hay que borrar una, que
 * es lo que fuerza a decidir cuáles se usan de verdad.
 */
export const TOPE_DE_VISTAS = 8;

/**
 * Las vistas guardadas del tablero.
 *
 * <p><strong>Por qué existen.</strong> Vienen de la referencia de Triskell, y lo
 * que resuelven es esto: quien mira el mismo recorte cada lunes lo reconstruye a
 * mano cada lunes. Con seis ejes y dos jerarquías profundas, rearmarlo son ocho
 * gestos, y a la tercera semana se deja de mirar.
 *
 * <p><strong>Viven en este navegador y en ningún otro sitio.</strong> No hay
 * endpoint que las guarde: la pantalla lo dice en voz alta, porque una vista que
 * se pierde al cambiar de ordenador y no avisó de que podía perderse se lee como
 * un fallo del programa. La alternativa —no entregarlas— dejaría el tablero sin
 * lo único que lo hace usable dos semanas seguidas.
 *
 * <p><strong>Y no sustituyen a la URL.</strong> Compartir un recorte se hace con
 * la dirección, que sí viaja. Estas son para uno mismo.
 */
@Injectable({ providedIn: 'root' })
export class VistasGuardadas {
  private readonly guardadas = signal<readonly VistaGuardada[]>(leer());

  readonly vistas = this.guardadas.asReadonly();

  /**
   * Guarda o reemplaza por nombre.
   *
   * <p>Reemplazar y no duplicar: dos vistas llamadas «Salud del Magdalena» con
   * recortes distintos es la manera más rápida de que ninguna de las dos se
   * vuelva a usar. Se avisa desde la pantalla antes de sobrescribir.
   *
   * @returns `false` si no cabe una más y el nombre es nuevo
   */
  guardar(nombre: string, recorte: Recorte): boolean {
    const limpio = nombre.trim();
    if (!limpio) {
      return false;
    }
    const actuales = this.guardadas();
    const yaEsta = actuales.some((vista) => vista.nombre === limpio);
    if (!yaEsta && actuales.length >= TOPE_DE_VISTAS) {
      return false;
    }

    const nueva: VistaGuardada = {
      nombre: limpio,
      recorte,
      guardadaEl: new Date().toISOString(),
    };
    this.escribir(
      yaEsta
        ? actuales.map((vista) => (vista.nombre === limpio ? nueva : vista))
        : [...actuales, nueva],
    );
    return true;
  }

  borrar(nombre: string): void {
    this.escribir(this.guardadas().filter((vista) => vista.nombre !== nombre));
  }

  existe(nombre: string): boolean {
    return this.guardadas().some((vista) => vista.nombre === nombre.trim());
  }

  hayHueco(): boolean {
    return this.guardadas().length < TOPE_DE_VISTAS;
  }

  private escribir(vistas: readonly VistaGuardada[]): void {
    this.guardadas.set(vistas);
    try {
      localStorage.setItem(LLAVE, JSON.stringify(vistas));
    } catch {
      // El almacenamiento puede estar lleno o negado —navegación privada, una
      // política del navegador—. La vista sigue puesta en esta sesión; lo que se
      // pierde es que sobreviva a recargar, y eso no justifica tumbar la
      // pantalla con una excepción.
    }
  }
}

/**
 * Lee lo guardado y **descarta lo que no encaja**, en vez de confiar.
 *
 * <p>Es texto que puede haber escrito otra versión de la aplicación, otra
 * pestaña, o cualquiera con la consola abierta. Un recorte a medio leer haría
 * que el tablero pintara cifras de un filtro que no es el que dice el rótulo.
 */
function leer(): readonly VistaGuardada[] {
  let crudo: string | null = null;
  try {
    crudo = localStorage.getItem(LLAVE);
  } catch {
    return [];
  }
  if (!crudo) {
    return [];
  }

  try {
    const leido: unknown = JSON.parse(crudo);
    return Array.isArray(leido)
      ? leido.filter(esVista).map(sanear).slice(0, TOPE_DE_VISTAS)
      : [];
  } catch {
    return [];
  }
}

function esVista(candidata: unknown): candidata is VistaGuardada {
  if (typeof candidata !== 'object' || candidata === null) {
    return false;
  }
  const posible = candidata as Partial<VistaGuardada>;
  return (
    typeof posible.nombre === 'string' &&
    posible.nombre.trim() !== '' &&
    typeof posible.recorte === 'object' &&
    posible.recorte !== null
  );
}

/**
 * Completa el recorte con los ejes que falten.
 *
 * <p>Sin esto, una vista guardada por una versión anterior devolvería un recorte
 * al que le falta una lista, y la primera lectura de `.length` reventaría en un
 * `computed` que nadie relaciona con haber guardado una vista hace un mes.
 */
function sanear(vista: VistaGuardada): VistaGuardada {
  return {
    nombre: vista.nombre.trim(),
    guardadaEl: typeof vista.guardadaEl === 'string' ? vista.guardadaEl : '',
    recorte: {
      ...SIN_RECORTE,
      ...vista.recorte,
      estados: Array.isArray(vista.recorte.estados) ? vista.recorte.estados : [],
      zona: Array.isArray(vista.recorte.zona) ? vista.recorte.zona : [],
      entidad: Array.isArray(vista.recorte.entidad) ? vista.recorte.entidad : [],
      proyectos: Array.isArray(vista.recorte.proyectos) ? vista.recorte.proyectos : [],
    },
  };
}
