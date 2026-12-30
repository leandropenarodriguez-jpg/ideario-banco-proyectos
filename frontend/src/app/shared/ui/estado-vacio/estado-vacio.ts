import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

import { Icono, NombreIcono } from '../icono/icono';

/** Estado vacío accionable: explica qué no hay y qué se puede hacer. */
@Component({
  selector: 'app-estado-vacio',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Icono],
  template: `
    <div class="vacio">
      <span class="vacio-icono">
        <app-icono [nombre]="icono()" [tamano]="20" />
      </span>
      <h3>{{ titulo() }}</h3>
      @if (detalle()) {
        <p>{{ detalle() }}</p>
      }
      @if (accion()) {
        <button type="button" class="btn btn-secondary btn-sm" (click)="accionar.emit()">
          {{ accion() }}
        </button>
      }
    </div>
  `,
  styles: `
    .vacio {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: var(--sp-2);
      padding: var(--sp-6) var(--sp-4);
      text-align: center;
    }

    .vacio-icono {
      display: grid;
      place-items: center;
      width: 40px;
      height: 40px;
      margin-bottom: var(--sp-1);
      background: var(--azul-50);
      border: 1px solid var(--azul-100);
      border-radius: var(--radius-2);
      color: var(--azul-700);
    }

    h3 {
      font-size: var(--text-base);
      font-weight: 600;
      color: var(--ink-700);
    }

    p {
      max-width: 40ch;
      font-size: var(--text-sm);
      color: var(--ink-500);
    }

    .btn {
      margin-top: var(--sp-2);
    }
  `,
})
export class EstadoVacio {
  readonly titulo = input.required<string>();
  readonly detalle = input('');
  readonly accion = input('');
  readonly icono = input<NombreIcono>('documento');
  readonly accionar = output<void>();
}
