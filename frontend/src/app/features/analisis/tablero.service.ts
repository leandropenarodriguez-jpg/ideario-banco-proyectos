import { Injectable, signal } from '@angular/core';

import { Recorte, SIN_RECORTE } from '../../shared/filtros/recorte-en-url';

/**
 * El estado que comparten el armazón y sus páginas.
 *
 * <p>Existe por tres cosas que no pueden vivir en una sola página: **cuándo se
 * actualizó** lo que se está mirando —que es de todo el tablero y va arriba, con
 * los filtros—, **la orden de recargar**, que se pulsa arriba y la obedece la
 * página que esté montada, y desde D2 **el recorte**.
 *
 * <p>El recorte lo escribe el armazón —que es quien lo lee de la URL y quien lo
 * devuelve a la URL— y lo leen las páginas. Al revés no: si cada página pudiera
 * cambiarlo, deslizar de una a otra podría cambiar el recorte sin que nadie lo
 * pidiera, y entonces las cifras de la anterior ya no serían las que se leyeron.
 *
 * <p>Se provee en el armazón y no en la raíz: dos tableros abiertos en dos
 * pestañas son dos estados distintos, y un servicio global los mezclaría.
 */
@Injectable()
export class TableroService {
  private readonly actualizado = signal<Date | null>(null);
  private readonly ordenes = signal(0);
  private readonly recortado = signal<Recorte>(SIN_RECORTE);

  /** El recorte con el que se pintan todas las páginas. */
  readonly recorte = this.recortado.asReadonly();

  /** Solo el armazón: es el único que sabe lo que dice la URL. */
  fijarRecorte(recorte: Recorte): void {
    this.recortado.set(recorte);
  }

  /** Cuándo terminó de llegar el último dato que se está viendo. */
  readonly ultimaActualizacion = this.actualizado.asReadonly();

  /** Cambia cada vez que se pide recargar; las páginas lo observan. */
  readonly ordenDeRecarga = this.ordenes.asReadonly();

  /**
   * Lo llama la página cuando termina de cargar.
   *
   * La marca la pone quien recibió la respuesta y no quien la pidió: si se
   * pusiera al lanzar la consulta, el tablero diría «actualizado ahora» mientras
   * la petición todavía viaja.
   */
  marcarActualizado(): void {
    this.actualizado.set(new Date());
  }

  recargar(): void {
    this.ordenes.update((valor) => valor + 1);
  }
}
