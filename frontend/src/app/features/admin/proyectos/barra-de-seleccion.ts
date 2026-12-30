import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

import { Icono } from '../../../shared/ui/icono/icono';

/**
 * La barra que aparece al haber proyectos elegidos.
 *
 * <p><strong>Dice cuántos hay.</strong> «Analizar proyectos» sin número obliga a
 * contar las tarjetas marcadas para saber qué se va a hacer, y a partir de cinco
 * ya nadie cuenta: se pulsa y se espera lo mejor.
 *
 * <p><strong>Y no tapa contenido.</strong> Va fija al fondo, pero la pantalla se
 * hace más corta mientras está puesta —el catálogo reserva su alto— así que la
 * última fila de tarjetas sigue alcanzándose. Una barra flotante sobre el
 * contenido esconde justo la fila que se estaba mirando para decidir.
 *
 * <p><strong>Deshacer sale antes que hacer.</strong> «Quitar la selección» está
 * a la izquierda de «Analizar» y no escondida detrás de un icono: elegir
 * veintitrés proyectos y no encontrar cómo empezar de nuevo es lo que hace que la
 * gente recargue la página.
 */
@Component({
  selector: 'app-barra-de-seleccion',
  standalone: true,
  imports: [Icono],
  templateUrl: './barra-de-seleccion.html',
  styleUrl: './barra-de-seleccion.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BarraDeSeleccion {
  readonly cuantos = input.required<number>();

  readonly analizar = output<void>();
  readonly vaciar = output<void>();

  protected readonly rotulo = computed(() =>
    this.cuantos() === 1 ? '1 proyecto elegido' : `${this.cuantos()} proyectos elegidos`,
  );
}
