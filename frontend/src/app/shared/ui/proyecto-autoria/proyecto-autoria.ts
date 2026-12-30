import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { AnoProyectoPipe } from '../../pipes/ano-proyecto.pipe';

/** Presenta la firma humana del proyecto sin exponer su identificador técnico. */
@Component({
  selector: 'app-proyecto-autoria',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnoProyectoPipe],
  templateUrl: './proyecto-autoria.html',
  styleUrl: './proyecto-autoria.scss',
})
export class ProyectoAutoria {
  readonly autor = input<string | null | undefined>(null);
  readonly ano = input<number | string | null | undefined>(null);
  readonly autorAlternativo = input('Autoría no indicada');
}
