import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { Icono, NombreIcono } from '../icono/icono';

export type TonoKpi = 'azul' | 'violeta' | 'verde' | 'ambar' | 'cian' | 'teal';

/**
 * Tarjeta informativa de métrica: chip de icono con tono vivo, rótulo, cifra
 * protagonista y nota de apoyo. No navega ni simula interacción en hover.
 */
@Component({
  selector: 'app-kpi-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Icono],
  templateUrl: './kpi-card.html',
  styleUrl: './kpi-card.scss',
  host: {
    '[attr.data-tono]': 'tono()',
  },
})
export class KpiCard {
  readonly etiqueta = input.required<string>();
  readonly valor = input.required<number>();
  readonly nota = input('');
  readonly icono = input<NombreIcono>('panel');
  readonly tono = input<TonoKpi>('azul');
}
