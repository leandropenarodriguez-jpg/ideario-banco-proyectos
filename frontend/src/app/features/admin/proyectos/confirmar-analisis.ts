import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

import { FocoModal } from '../../../shared/ui/foco-modal/foco-modal';
import { Icono } from '../../../shared/ui/icono/icono';

/**
 * «Vas a analizar N proyectos». Confirmación media: resumen y dos botones.
 *
 * <p><strong>Por qué se confirma algo que no destruye nada.</strong> Porque saca
 * de la pantalla. Aceptar cambia de apartado, con su propia navegación, y deja
 * atrás un catálogo con sus filtros puestos y una selección que costó armar. No
 * es irreversible —se vuelve, y la selección viaja en la dirección— pero sí es un
 * salto, y un salto que ocurre sin avisar se siente como un error del programa.
 *
 * <p><strong>Y por qué no más fricción que esta.</strong> Nada de escribir una
 * palabra para confirmar: eso es para lo que no se puede deshacer. Aquí basta con
 * decir qué va a pasar y con cuántos, y con que «Cancelar» esté a la vista y
 * funcione la tecla de escape.
 */
@Component({
  selector: 'app-confirmar-analisis',
  standalone: true,
  imports: [FocoModal, Icono],
  templateUrl: './confirmar-analisis.html',
  styleUrl: './confirmar-analisis.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfirmarAnalisis {
  readonly cuantos = input.required<number>();

  readonly aceptar = output<void>();
  readonly cancelar = output<void>();

  protected readonly cuenta = computed(() =>
    this.cuantos() === 1 ? 'un proyecto' : `${this.cuantos()} proyectos`,
  );
}
