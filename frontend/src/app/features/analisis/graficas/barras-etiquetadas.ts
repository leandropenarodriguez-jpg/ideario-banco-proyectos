import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

export interface FilaDeBarra {
  readonly clave: string;
  readonly etiqueta: string;
  /** Qué significa la fila, cuando el rótulo no basta. */
  readonly nota?: string;
  readonly valor: number;
  /** Token CSS del color. El color acompaña; nunca es lo que distingue. */
  readonly color: string;
}

export type EstadoDeLaGrafica = 'cargando' | 'datos' | 'error';

/**
 * Barras horizontales con etiqueta directa.
 *
 * <p><strong>El color nunca distingue solo.</strong> Cada barra lleva su nombre
 * escrito a la izquierda y su cifra a la derecha, así que quien no separa el
 * rojo del verde —uno de cada doce hombres— lee exactamente lo mismo. Hace falta
 * de verdad aquí: medidos con el validador de `dataviz`, los colores de
 * «aprobado» y «publicado» del sistema están a ΔE 10 en visión normal, por
 * debajo del suelo de 15, porque se diseñaron para un punto de estado y no para
 * dos barras vecinas.
 *
 * <p>Horizontales y no verticales porque los rótulos son palabras —«En
 * revisión», «Más de 15 días»— y en vertical habría que girarlas o recortarlas.
 *
 * <p>En HTML y no en SVG: son rectángulos con texto, se reflujan solos en
 * móvil, heredan los tokens y un lector de pantalla los recorre como lo que
 * son. El SVG se reserva para lo que tiene geometría de verdad.
 */
@Component({
  selector: 'app-barras-etiquetadas',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Skeleton],
  template: `
    @switch (estado()) {
      @case ('cargando') {
        <div class="cargando" aria-hidden="true">
          @for (hueco of huecos(); track hueco) {
            <app-skeleton alto="22px" />
          }
        </div>
        <p class="visually-hidden" role="status">Cargando {{ titulo() }}.</p>
      }

      @case ('error') {
        <p class="vacio" role="status">
          No se pudo calcular {{ titulo() }}. El resto del tablero sigue siendo válido.
        </p>
      }

      @default {
        @if (hayDatos()) {
          <ul class="filas">
            @for (fila of filas(); track fila.clave) {
              <li>
                <span class="fila-etiqueta">
                  <span class="fila-nombre">{{ fila.etiqueta }}</span>
                  @if (fila.nota) {
                    <span class="fila-nota">{{ fila.nota }}</span>
                  }
                </span>
                <span class="fila-pista">
                  <span
                    class="fila-barra"
                    [style.width.%]="anchura(fila.valor)"
                    [style.background]="fila.color"
                  ></span>
                </span>
                <span class="fila-valor tnum">{{ fila.valor }}</span>
              </li>
            }
          </ul>

          <!--
            La tabla no es un extra: es el respaldo que exige una gráfica cuyo
            color no llega a 3:1 contra el papel, y de paso lo que copia quien
            necesita los números.
          -->
          <details class="tabla-alterna">
            <summary>Ver los datos en tabla</summary>
            <table class="tabla">
              <caption class="visually-hidden">
                {{
                  titulo()
                }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">{{ rotuloDeCategoria() }}</th>
                  <th scope="col" class="num">{{ unidad() }}</th>
                </tr>
              </thead>
              <tbody>
                @for (fila of filas(); track fila.clave) {
                  <tr>
                    <th scope="row">{{ fila.etiqueta }}</th>
                    <td class="num tnum">{{ fila.valor }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </details>
        } @else {
          <p class="vacio" role="status">{{ mensajeVacio() }}</p>
        }
      }
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .cargando {
      display: flex;
      flex-direction: column;
      gap: 10px;
    }

    .filas {
      display: flex;
      flex-direction: column;
      gap: 2px;
      padding: 0;
      list-style: none;

      li {
        display: grid;
        align-items: center;
        gap: var(--sp-3);
        grid-template-columns: minmax(120px, 1.1fr) minmax(0, 2fr) auto;
        padding: 5px 0;
      }
    }

    .fila-etiqueta {
      display: flex;
      min-width: 0;
      flex-direction: column;
    }

    .fila-nombre {
      font-size: var(--text-sm);
      color: var(--ink-900);
    }

    .fila-nota {
      font-size: var(--text-xs);
      line-height: 1.35;
      color: var(--ink-500);
    }

    /* La pista deja ver la escala: sin ella, una barra corta no se distingue de
       una barra que empieza tarde. */
    .fila-pista {
      display: block;
      overflow: hidden;
      height: 12px;
      border-radius: var(--radius-0);
      background: var(--ink-50);
    }

    .fila-barra {
      display: block;
      height: 100%;
      min-width: 2px;
      border-radius: var(--radius-0);
    }

    .fila-valor {
      font-size: var(--text-base);
      font-weight: 600;
      font-variant-numeric: tabular-nums;
      color: var(--ink-900);
    }

    .vacio {
      padding: var(--sp-5) 0;
      font-size: var(--text-sm);
      color: var(--ink-500);
      text-align: center;
    }

    .tabla-alterna {
      margin-top: var(--sp-3);

      summary {
        font-size: var(--text-xs);
        color: var(--ink-500);
        cursor: pointer;

        &:focus-visible {
          outline: 2px solid var(--ring-color);
          outline-offset: 2px;
        }
      }

      table {
        margin-top: var(--sp-2);
      }

      th[scope='row'] {
        background: var(--paper);
        font-weight: 400;
        white-space: normal;
      }
    }

    @media (max-width: 620px) {
      .filas li {
        grid-template-columns: 1fr auto;
      }

      .fila-pista {
        grid-column: 1 / -1;
      }
    }
  `,
})
export class BarrasEtiquetadas {
  readonly filas = input.required<readonly FilaDeBarra[]>();
  readonly titulo = input.required<string>();
  readonly estado = input<EstadoDeLaGrafica>('datos');
  readonly unidad = input('Proyectos');
  readonly rotuloDeCategoria = input('Categoría');
  readonly mensajeVacio = input('Todavía no hay nada que contar aquí.');

  protected readonly huecos = computed(() =>
    Array.from({ length: Math.max(3, this.filas().length || 4) }, (_, indice) => indice),
  );

  /** Vacío no es «sin filas»: también lo es que todas valgan cero. */
  protected readonly hayDatos = computed(
    () => this.filas().length > 0 && this.filas().some((fila) => fila.valor > 0),
  );

  private readonly maximo = computed(() => Math.max(1, ...this.filas().map((fila) => fila.valor)));

  protected anchura(valor: number): number {
    return (valor / this.maximo()) * 100;
  }
}
