import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

import { Icono } from '../icono/icono';

/**
 * Estado de error accionable: qué pasó + cómo continuar, sin culpar al
 * usuario. Distingue el fallo del sistema de un error de validación.
 */
@Component({
  selector: 'app-estado-error',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Icono],
  template: `
    <div class="error" role="alert">
      <span class="error-icono">
        <app-icono nombre="alerta" [tamano]="20" />
      </span>
      <h3>{{ titulo() }}</h3>
      <p>{{ detalle() }}</p>
      <button type="button" class="btn btn-secondary btn-sm" (click)="reintentar.emit()">
        <app-icono nombre="recargar" [tamano]="14" />
        Reintentar
      </button>
    </div>
  `,
  styles: `
    .error {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: var(--sp-2);
      padding: var(--sp-6) var(--sp-4);
      text-align: center;
    }

    .error-icono {
      display: grid;
      place-items: center;
      width: 40px;
      height: 40px;
      margin-bottom: var(--sp-1);
      background: var(--rojo-100);
      border: 1px solid transparent;
      border-radius: var(--radius-2);
      color: var(--rojo-600);
    }

    h3 {
      font-size: var(--text-base);
      font-weight: 600;
      color: var(--ink-700);
    }

    p {
      max-width: 44ch;
      font-size: var(--text-sm);
      color: var(--ink-500);
    }

    .btn {
      margin-top: var(--sp-2);
    }
  `,
})
export class EstadoError {
  readonly titulo = input('No se pudo cargar la información');
  readonly detalle = input(
    'Ocurrió un problema al consultar el servidor. Verifica tu conexión e inténtalo de nuevo.',
  );
  readonly reintentar = output<void>();
}
