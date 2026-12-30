import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { ETIQUETA_ESTADO, EstadoProyecto } from '../../../core/models/modelos';

/**
 * Estado del proyecto: punto ordinal y texto dentro de un recuadro con relleno,
 * canto y tinta propios.
 *
 * <p>El texto sigue portando el significado y el color solo lo refuerza —el
 * rótulo va siempre, nunca se sustituye por el color—. Lo que aporta el
 * recuadro es **encontrarlo**: en una rejilla de treinta tarjetas o en una tabla
 * de validación, el estado es el dato por el que se decide, y sin contenedor
 * pesaba lo mismo que la fecha de al lado.
 *
 * <p>Es el único sitio donde se pinta un estado. Cada pantalla que se dibujaba
 * el suyo acababa con una versión distinta —y una de ellas se quedó sin estilo
 * al mudar la tarjeta a componente compartido: el punto existía en el HTML y no
 * se veía en pantalla, porque su color vivía en el SCSS del panel—.
 */
@Component({
  selector: 'app-estado-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './estado-badge.html',
  styleUrl: './estado-badge.scss',
})
export class EstadoBadge {
  readonly estado = input.required<EstadoProyecto>();

  protected readonly etiqueta = computed(() => ETIQUETA_ESTADO[this.estado()]);
  protected readonly clases = computed(() => `badge estado-${this.estado()}`);
}
