import { Injectable } from '@angular/core';

import { FichaEnviada } from '../models/modelos';

/** Lo guardado en el navegador, con la marca de cuándo se escribió. */
export interface BorradorGuardado {
  readonly ficha: FichaEnviada;
  readonly grupoId: string | null;
  readonly guardadoEl: string;
  readonly baseActualizadoEl: string | null;
}

const PREFIJO = 'ideario.borrador.';

/**
 * Copia local de la ficha en curso.
 *
 * <p>El borrador de verdad vive en el servidor; esto es la red por debajo: si
 * la petición de guardado falla —sin conexión, sesión caducada— el trabajo
 * sigue en la máquina del autor y se recupera al volver. Perder una ficha larga
 * por cerrar la pestaña es lo único que esta pantalla no puede permitirse.
 *
 * <p>Va en `localStorage` y no en `sessionStorage` a propósito: tiene que
 * sobrevivir a cerrar la pestaña. No contiene credenciales ni el token.
 */
@Injectable({ providedIn: 'root' })
export class BorradorLocal {
  guardar(
    autorId: string,
    clave: string,
    ficha: FichaEnviada,
    grupoId: string | null,
    baseActualizadoEl: string | null,
  ): string | null {
    const guardadoEl = new Date().toISOString();
    try {
      localStorage.setItem(
        this.claveDe(autorId, clave),
        JSON.stringify({
          ficha,
          grupoId,
          guardadoEl,
          baseActualizadoEl,
        } satisfies BorradorGuardado),
      );
      return guardadoEl;
    } catch {
      // Cuota llena o almacenamiento bloqueado: el guardado en servidor manda,
      // así que esto no puede tumbar el formulario.
      return null;
    }
  }

  leer(autorId: string, clave: string): BorradorGuardado | null {
    try {
      // Las claves antiguas no tenían dueño. Conservarlas permitiría que la
      // siguiente cuenta del navegador leyera datos que no le pertenecen.
      localStorage.removeItem(PREFIJO + clave);
      const crudo = localStorage.getItem(this.claveDe(autorId, clave));
      return crudo ? (JSON.parse(crudo) as BorradorGuardado) : null;
    } catch {
      return null;
    }
  }

  descartar(autorId: string, clave: string): void {
    try {
      localStorage.removeItem(this.claveDe(autorId, clave));
    } catch {
      // Nada que hacer: no hay estado que reparar.
    }
  }

  private claveDe(autorId: string, clave: string): string {
    return `${PREFIJO}${autorId}.${clave}`;
  }
}
