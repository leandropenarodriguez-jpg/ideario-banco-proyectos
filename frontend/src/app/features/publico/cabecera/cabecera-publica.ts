import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { SesionService } from '../../../core/auth/sesion.service';
import { Icono } from '../../../shared/ui/icono/icono';
import { Marca } from '../../../shared/ui/marca/marca';

/**
 * Encabezado de la cara pública de Ideario.
 *
 * La consulta es pública, pero no anónima por obligación: si ya existe una
 * sesión, la conservamos y ofrecemos el regreso al espacio de trabajo del rol.
 * En pantalla estrecha se replantea la navegación mediante un panel desplegable
 * accesible (DISENO.md §10) en lugar de ocultar los enlaces sin salida.
 */
@Component({
  selector: 'app-cabecera-publica',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, RouterLinkActive, Icono, Marca],
  host: {
    '(document:keydown.escape)': 'cerrarMenu()',
  },
  template: `
    <header class="cabecera-publica">
      <div class="cabecera-interior">
        <app-marca [destino]="destino()" />

        <div class="acciones-cabecera">
          <nav class="navegacion-publica" aria-label="Navegación pública">
            <a
              routerLink="/inicio"
              routerLinkActive="activo"
              [routerLinkActiveOptions]="{ exact: true }"
            >
              Inicio
            </a>
            <a routerLink="/repositorio" routerLinkActive="activo">Repositorio</a>
            <a routerLink="/mapa" routerLinkActive="activo">Mapa territorial</a>
            <a routerLink="/ods" routerLinkActive="activo">Guía ODS</a>
            <a routerLink="/inicio" fragment="contacto">Contacto</a>
          </nav>

          @if (autenticado()) {
            <div class="sesion-activa">
              <span class="sesion-nombre">{{ usuario()?.nombre }}</span>
              <a class="panel-link" [routerLink]="destinoSesion()">Ir al panel</a>
            </div>
          } @else {
            <a class="acceder" routerLink="/acceso">Acceder</a>
          }

          <button
            type="button"
            class="menu-toggle"
            [attr.aria-expanded]="menuAbierto()"
            aria-controls="menu-movil-publico"
            [attr.aria-label]="menuAbierto() ? 'Cerrar menú de navegación' : 'Abrir menú de navegación'"
            (click)="alternarMenu()"
          >
            <app-icono [nombre]="menuAbierto() ? 'cerrar' : 'menu'" [tamano]="20" />
          </button>
        </div>
      </div>

      @if (menuAbierto()) {
        <nav
          id="menu-movil-publico"
          class="menu-movil"
          aria-label="Navegación pública móvil"
        >
          <a
            routerLink="/inicio"
            routerLinkActive="activo"
            [routerLinkActiveOptions]="{ exact: true }"
            (click)="cerrarMenu()"
          >
            Inicio
          </a>
          <a routerLink="/repositorio" routerLinkActive="activo" (click)="cerrarMenu()">
            Repositorio
          </a>
          <a routerLink="/mapa" routerLinkActive="activo" (click)="cerrarMenu()">
            Mapa territorial
          </a>
          <a routerLink="/ods" routerLinkActive="activo" (click)="cerrarMenu()">
            Guía ODS
          </a>
          <a routerLink="/inicio" fragment="contacto" (click)="cerrarMenu()">
            Contacto
          </a>
          @if (!autenticado()) {
            <a class="menu-movil-registro" routerLink="/registro" (click)="cerrarMenu()">
              Crear una cuenta
            </a>
          }
        </nav>
      }
    </header>
  `,
  styles: `
    :host {
      display: block;
      position: sticky;
      top: 0;
      z-index: 40;
    }

    .cabecera-publica {
      background: color-mix(in srgb, var(--paper) 94%, var(--bg));
      backdrop-filter: blur(8px);
      border-bottom: var(--border);
    }

    .cabecera-interior {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: var(--sp-4);
      max-width: var(--content-max);
      height: var(--header-h);
      margin: 0 auto;
      padding: 0 var(--sp-5);
    }

    .acciones-cabecera {
      display: flex;
      align-items: center;
      gap: var(--sp-4);
    }

    .navegacion-publica {
      display: flex;
      align-items: center;
      gap: var(--sp-1);

      a {
        display: inline-flex;
        align-items: center;
        min-height: 36px;
        padding: 0 var(--sp-3);
        border-radius: var(--radius-1);
        color: var(--ink-700);
        font-size: var(--text-sm);
        font-weight: 600;
        text-decoration: none;
        white-space: nowrap;
        transition:
          background-color var(--dur-1) var(--ease),
          color var(--dur-1) var(--ease);

        &:hover,
        &:focus-visible {
          background: var(--ink-50);
          color: var(--ink-900);
          text-decoration: none;
        }

        &.activo {
          background: var(--azul-100);
          color: var(--azul-800);
        }
      }
    }

    .sesion-activa {
      display: flex;
      align-items: center;
      gap: var(--sp-3);
    }

    .sesion-nombre {
      color: var(--ink-700);
      font-size: var(--text-sm);
      font-weight: 500;
    }

    .panel-link,
    .acceder {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-height: 38px;
      padding: 0 var(--sp-4);
      border: var(--border-strong);
      border-radius: var(--radius-1);
      color: var(--ink-700);
      font-size: var(--text-sm);
      font-weight: 600;
      text-decoration: none;
      white-space: nowrap;
      transition:
        background-color var(--dur-1) var(--ease),
        border-color var(--dur-1) var(--ease),
        color var(--dur-1) var(--ease);

      &:hover,
      &:focus-visible {
        border-color: var(--azul-300);
        color: var(--azul-700);
        text-decoration: none;
      }
    }

    .acceder {
      border-color: var(--azul-600);
      background: var(--azul-600);
      color: var(--paper);
      box-shadow: var(--shadow-1);

      &:hover,
      &:focus-visible {
        border-color: var(--azul-700);
        background: var(--azul-700);
        color: var(--paper);
      }
    }

    .panel-link {
      border-color: var(--azul-300);
      background: var(--azul-50);
      color: var(--azul-700);

      &:hover,
      &:focus-visible {
        background: var(--azul-100);
        color: var(--azul-800);
      }
    }

    .menu-toggle {
      display: none;
      align-items: center;
      justify-content: center;
      width: var(--area-tactil);
      height: var(--area-tactil);
      padding: 0;
      border: var(--border);
      border-radius: var(--radius-1);
      background: var(--paper);
      color: var(--ink-700);
      cursor: pointer;

      &:hover {
        background: var(--ink-50);
        color: var(--ink-900);
      }
    }

    .menu-movil {
      display: none;
      flex-direction: column;
      gap: var(--sp-1);
      padding: var(--sp-3) var(--sp-4) var(--sp-4);
      background: var(--paper);
      border-top: var(--border);

      a {
        display: flex;
        align-items: center;
        min-height: var(--area-tactil);
        padding: 0 var(--sp-3);
        border-radius: var(--radius-1);
        color: var(--ink-700);
        font-size: var(--text-base);
        font-weight: 600;
        text-decoration: none;

        &:hover {
          background: var(--ink-50);
          color: var(--ink-900);
          text-decoration: none;
        }

        &.activo {
          background: var(--azul-100);
          color: var(--azul-800);
        }
      }

      .menu-movil-registro {
        margin-top: var(--sp-2);
        padding-top: var(--sp-2);
        border-top: var(--border);
        color: var(--azul-700);
      }
    }

    @media (max-width: 900px) {
      .navegacion-publica {
        display: none;
      }

      .menu-toggle {
        display: inline-flex;
      }

      .menu-movil {
        display: flex;
      }
    }

    @media (max-width: 640px) {
      .cabecera-interior {
        padding-inline: var(--sp-3);
      }

      .acciones-cabecera {
        gap: var(--sp-2);
      }

      .sesion-nombre {
        display: none;
      }
    }
  `,
})
export class CabeceraPublica {
  readonly destino = input('/');
  readonly mostrarPortada = input(true);
  private readonly sesion = inject(SesionService);

  protected readonly menuAbierto = signal(false);
  protected readonly usuario = this.sesion.usuario;
  protected readonly autenticado = this.sesion.autenticado;
  protected readonly destinoSesion = computed(() =>
    this.usuario()?.rol === 'administrador' ? '/admin/panel' : '/autor/panel',
  );

  protected alternarMenu(): void {
    this.menuAbierto.update((abierto) => !abierto);
  }

  protected cerrarMenu(): void {
    this.menuAbierto.set(false);
  }
}
