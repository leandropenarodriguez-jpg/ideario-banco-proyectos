import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { Icono } from '../icono/icono';

/** Imagen del proyecto tal y como la manda el servidor, ya resuelta. */
export interface ImagenDeProyecto {
  readonly url: string;
  readonly descripcion: string;
}

/**
 * Estampa de un proyecto a la izquierda de su fila: la imagen cuando existe y
 * un hueco neutro con el icono del sistema cuando no.
 *
 * <p>El hueco es <strong>gris y del sistema</strong>, no un color derivado de la
 * categoría: en esta interfaz un recuadro con matiz significa estado
 * (`EstadoBadge`), y una categoría teñida al lado de una insignia se leería como
 * un estado más. Las categorías ya tienen su rampa monocroma y va en los datos,
 * no en las filas (DISENO.md §3).
 *
 * <p>Sin imagen no dice nada que el título no diga, así que se retira del árbol
 * accesible; con imagen, su descripción la manda quien la subió.
 *
 * <p><strong>Hoy ninguna pantalla le pasa una imagen</strong>: el sistema no
 * tiene todavía una portada de proyecto. El hueco está para que el día que la
 * tenga se rellene aquí y aparezca a la vez en todas las listas, en vez de
 * repetir la decisión en cada una.
 */
@Component({
  selector: 'app-miniatura-proyecto',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Icono],
  template: `
    @if (imagen(); as foto) {
      <img
        class="miniatura"
        [src]="foto.url"
        [alt]="foto.descripcion"
        [style.width.px]="tamano()"
        [style.height.px]="tamano()"
        loading="lazy"
        decoding="async"
      />
    } @else {
      <span
        class="miniatura miniatura--vacia"
        [style.width.px]="tamano()"
        [style.height.px]="tamano()"
        aria-hidden="true"
      >
        <app-icono nombre="proyectos" [tamano]="glifo()" />
      </span>
    }
  `,
  styles: `
    :host {
      display: inline-flex;
      flex-shrink: 0;
      line-height: 0;
    }

    .miniatura {
      border-radius: var(--radius-1);
      object-fit: cover;
    }

    .miniatura--vacia {
      display: grid;
      place-items: center;
      background: var(--ink-50);
      border: 1px solid var(--ink-200);
      color: var(--ink-400);
    }
  `,
})
export class MiniaturaProyecto {
  readonly imagen = input<ImagenDeProyecto | null>(null);
  readonly tamano = input(40);

  /** El glifo ocupa poco menos de la mitad: es un hueco, no un icono grande. */
  protected readonly glifo = computed(() => Math.round(this.tamano() * 0.45));
}
