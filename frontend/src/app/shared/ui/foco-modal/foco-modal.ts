import {
  Directive,
  ElementRef,
  OnDestroy,
  afterNextRender,
  inject,
  output,
} from '@angular/core';

const FOCALIZABLES = [
  'a[href]',
  'button:not([disabled])',
  'input:not([disabled]):not([type="hidden"])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(',');

/**
 * Comportamiento de teclado de un modal: foco atrapado dentro, cierre con
 * Escape y foco devuelto a quien lo abrió (DISENO.md §10).
 *
 * <p>Es una directiva y no parte de cada pantalla porque el comportamiento es
 * idéntico en todas y equivocarse en él deja a quien navega con teclado
 * atrapado fuera del diálogo, sin forma de volver.
 */
@Directive({
  selector: '[appFocoModal]',
  host: {
    '(keydown)': 'alPulsarTecla($event)',
  },
})
export class FocoModal implements OnDestroy {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Escape o cualquier otra vía de cierre que decida la pantalla. */
  readonly cerrar = output<void>();

  /** Quien tenía el foco antes de abrir; ahí vuelve al cerrarse. */
  private readonly origen = document.activeElement as HTMLElement | null;

  constructor() {
    afterNextRender(() => this.focalizables()[0]?.focus());
  }

  ngOnDestroy(): void {
    this.origen?.focus();
  }

  protected alPulsarTecla(evento: KeyboardEvent): void {
    if (evento.key === 'Escape') {
      evento.preventDefault();
      this.cerrar.emit();
      return;
    }
    if (evento.key !== 'Tab') {
      return;
    }

    const focalizables = this.focalizables();
    if (!focalizables.length) {
      return;
    }
    const primero = focalizables[0];
    const ultimo = focalizables[focalizables.length - 1];
    const activo = document.activeElement;

    // El ciclo se cierra a mano: sin esto el tabulador sale al fondo de la
    // página, que sigue ahí aunque el velo la tape.
    if (evento.shiftKey && activo === primero) {
      evento.preventDefault();
      ultimo.focus();
    } else if (!evento.shiftKey && activo === ultimo) {
      evento.preventDefault();
      primero.focus();
    }
  }

  private focalizables(): HTMLElement[] {
    return Array.from(this.host.nativeElement.querySelectorAll<HTMLElement>(FOCALIZABLES))
      .filter((elemento) => elemento.offsetParent !== null);
  }
}
