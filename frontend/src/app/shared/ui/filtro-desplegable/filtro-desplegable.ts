import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  output,
} from '@angular/core';

import { Icono, NombreIcono } from '../icono/icono';

/**
 * Hacia qué lado crece el panel. Un panel siempre anclado a la izquierda se sale
 * de la pantalla cuando el filtro está al final de la fila.
 */
export type LadoDelPanel = 'inicio' | 'fin';

/**
 * Un filtro que se abre: la ficha que se pulsa y el panel que aparece debajo.
 *
 * <p>Esta pieza <strong>no sabe qué se filtra</strong>. Pone la ficha, el estado
 * abierto/cerrado, el cierre con Escape y con un clic fuera, y proyecta dentro
 * lo que le pasen. Así el filtro de zona, el de entidad y el de periodo son el
 * mismo control con distinto contenido, y ninguno puede quedarse con un
 * comportamiento propio que los otros no tengan.
 *
 * <p><strong>Por qué un panel y no un {@code <select>}.</strong> Un desplegable
 * nativo solo admite una lista plana de textos: no caben ni la jerarquía, ni el
 * buscador interno, ni el motivo por el que una región está apagada. Y su
 * apariencia la pone el sistema operativo, así que en una pantalla cuidada
 * siempre se ve como una pieza prestada.
 *
 * <p><strong>Quién manda sobre abierto/cerrado.</strong> El padre, mediante
 * {@link abierto}. Es lo que garantiza que solo haya un panel abierto a la vez:
 * si cada ficha guardara su propio estado, dos paneles solapados taparían el
 * catálogo y no habría forma de impedirlo desde fuera.
 */
@Component({
  selector: 'app-filtro-desplegable',
  standalone: true,
  imports: [Icono],
  templateUrl: './filtro-desplegable.html',
  styleUrl: './filtro-desplegable.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'filtro-desplegable',
    // `pointerdown` y no `click`: se dispara antes, así que al pulsar la ficha
    // de otro filtro este ya está cerrado cuando el otro se abre. Con `click`
    // los dos eventos llegan en el mismo instante y el orden decide quién gana.
    '(document:pointerdown)': 'alPulsarEnElDocumento($event)',
    '(document:keydown.escape)': 'cerrarSiEstaAbierto()',
  },
})
export class FiltroDesplegable {
  private readonly anfitrion = inject<ElementRef<HTMLElement>>(ElementRef);

  readonly etiqueta = input.required<string>();
  /** Lo que se lee en la ficha cuando el panel está cerrado. */
  readonly resumen = input.required<string>();
  readonly icono = input<NombreIcono | null>(null);
  /** Hay algo elegido: la ficha se pinta como activa. */
  readonly activo = input(false);
  readonly abierto = input(false);
  readonly lado = input<LadoDelPanel>('inicio');
  /** Ancho del panel. Un árbol necesita más que dos desplegables de fecha. */
  readonly ancho = input('300px');

  readonly alternar = output<void>();
  readonly cerrar = output<void>();

  protected readonly idDelPanel = computed(
    () => `panel-${this.etiqueta().toLowerCase().replace(/\s+/g, '-')}`,
  );

  protected alPulsarEnElDocumento(evento: Event): void {
    if (!this.abierto()) {
      return;
    }
    const destino = evento.target;
    if (destino instanceof Node && this.anfitrion.nativeElement.contains(destino)) {
      return;
    }
    this.cerrar.emit();
  }

  protected cerrarSiEstaAbierto(): void {
    if (this.abierto()) {
      this.cerrar.emit();
    }
  }
}
