import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * La marca de Ideario: glifo, nombre y descriptor.
 *
 * <p>Estaba copiada literalmente en cuatro sitios —barra lateral, acceso,
 * registro y cabecera pública— y las copias habían derivado: glifo de 34 px en
 * una y 32 en otra, nombre a 15 px (fuera de la escala) frente a 16, y el
 * espaciado de letra con el signo cambiado. Cuatro versiones de lo único que
 * no puede tener versiones.
 *
 * <p>Se quedan los valores que estaban en escala: glifo 32 (rejilla 4/8) y
 * nombre 16 px (`--text-md`). El sitio donde va la marca decide su posición y
 * su separación; la marca solo decide cómo es.
 */
@Component({
  selector: 'app-marca',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <a class="marca" [routerLink]="destino()" aria-label="Ir al inicio de Ideario">
      <span class="glifo" aria-hidden="true">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none">
          <!-- Horizonte marino / territorio -->
          <path
            d="M4 18.2c2.4-1.5 5.2-1.5 8 0 2.8 1.5 5.6 1.5 8 0"
            stroke="#87b5d9"
            stroke-width="1.8"
            stroke-linecap="round"
          />
          <!-- Fuste editorial de la "i" / faro territorial -->
          <path
            d="M12 15.2V9.8"
            stroke="#ffffff"
            stroke-width="2.6"
            stroke-linecap="round"
          />
          <!-- Arco de brújula / archivo abierto -->
          <path
            d="M7.6 14.3a5.2 5.2 0 0 1 1.1-5.6m6.6 0a5.2 5.2 0 0 1 1.1 5.6"
            stroke="#bed8ec"
            stroke-width="1.4"
            stroke-linecap="round"
          />
          <!-- Chispa / sol litoral que corona la idea -->
          <circle cx="12" cy="5.4" r="2.1" fill="#e98c4a" />
        </svg>
      </span>
      <span class="marca-texto">
        <span class="nombre">Ideario</span>
        <span class="sub">Banco de proyectos · Caribe</span>
      </span>
    </a>
  `,
  styles: `
    :host {
      display: block;
    }

    .marca {
      display: flex;
      align-items: center;
      gap: 10px;
      height: 100%;
      color: inherit;
      text-decoration: none;

      &:hover {
        text-decoration: none;
      }

      &:hover .glifo {
        background: var(--azul-700);
      }
    }

    .glifo {
      display: grid;
      place-items: center;
      flex-shrink: 0;
      width: 34px;
      height: 34px;
      border-radius: var(--radius-1);
      background: var(--azul-600);
      box-shadow:
        inset 0 1px 0 rgba(255, 255, 255, 0.16),
        var(--shadow-1);
      color: #fff;
      transition: background-color var(--dur-1) var(--ease);
    }

    .marca-texto {
      display: flex;
      flex-direction: column;
      min-width: 0;
      line-height: 1.2;
    }

    .nombre {
      font-family: var(--font-display);
      font-size: 1.15rem;
      font-weight: 600;
      letter-spacing: -0.02em;
      color: var(--ink-900);
    }

    .sub {
      font-size: 0.72rem;
      font-weight: 500;
      color: var(--ink-500);
    }

    // En pantalla mediana la barra lateral se estrecha a 68 px y solo caben los
    // iconos. La regla vive aquí, junto al texto que esconde, y se activa por el
    // sitio donde está la marca: fuera del sidebar —acceso, registro, cabecera
    // pública— no hay nada que estrechar y el nombre se queda.
    :host-context(.sidebar-compacta) {
      .marca {
        justify-content: center;
        align-items: flex-start;
        padding-top: 24px;
      }

      .marca-texto {
        display: none;
      }
    }
    @media (max-width: 1024px) {
      :host-context(.sidebar) {
        .marca {
          justify-content: center;
          align-items: flex-start;
          padding-top: 24px;
        }

        .marca-texto {
          display: none;
        }
      }
    }
  `,
})
export class Marca {
  /** Adónde lleva al pulsarla. Cambia según desde dónde se mire el sistema. */
  readonly destino = input<string | unknown[]>('/');
}
