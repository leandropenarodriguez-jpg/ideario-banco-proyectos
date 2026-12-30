import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
} from '@angular/core';
import { FormArray, FormBuilder, FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';

import {
  ConfianzaDelAnalisis,
  DimensionDeRubrica,
  HallazgoDelAnalisis,
  ResultadoDelAnalisis,
  ValoracionDeDimension,
} from '../../../core/models/modelos';
import { Icono } from '../../../shared/ui/icono/icono';
import { TITULO_DIMENSION, textoDeLaCita } from './titulos-de-rubrica';

type FormularioDimension = FormGroup<{
  dimension: FormControl<DimensionDeRubrica>;
  estado: FormControl<'VALORADA' | 'AUSENTE'>;
  valoracion: FormControl<string>;
  confianza: FormControl<ConfianzaDelAnalisis>;
  /** Una por línea. Un FormArray aquí sería ceremonia para un campo de texto. */
  recomendaciones: FormControl<string>;
}>;

/**
 * Edición humana del análisis (modo semiautomático, bloque 2.A).
 *
 * <p><strong>Los hallazgos no se escriben a mano.</strong> Cada uno lleva la
 * cita que permite rastrearlo hasta un campo de la ficha o un bloque del
 * documento, y esa cita es lo único que hace auditable el análisis. Dejar que
 * una persona invente un hallazgo obligaría a inventar también su origen, y la
 * cita dejaría de significar «esto se puede comprobar».
 *
 * <p>Sí se pueden <em>quitar</em>: retirar un hallazgo dice «esta evidencia no
 * se sostiene», que es una corrección legítima y no una invención. La asimetría
 * es deliberada, la misma que hace que la máquina pueda devolver pero no
 * rechazar.
 *
 * <p>Lo que se edita es la lectura: la valoración, la confianza, si la dimensión
 * tiene material y qué recomendarle al autor.
 */
@Component({
  selector: 'app-edicion-del-analisis',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, Icono],
  templateUrl: './edicion-del-analisis.html',
  styleUrl: './edicion-del-analisis.scss',
})
export class EdicionDelAnalisis implements OnInit {
  private readonly fb = inject(FormBuilder);

  readonly rubrica = input.required<ResultadoDelAnalisis>();
  readonly guardando = input(false);
  readonly errorAlGuardar = input('');

  readonly guardar = output<ResultadoDelAnalisis>();
  readonly cancelar = output<void>();

  /** Los hallazgos viven fuera del formulario: no se editan, solo se retiran. */
  private readonly hallazgosPorDimension = new Map<DimensionDeRubrica, HallazgoDelAnalisis[]>();

  protected readonly formulario = this.fb.nonNullable.group({
    dimensiones: this.fb.array<FormularioDimension>([]),
  });

  protected readonly confianzas: ConfianzaDelAnalisis[] = ['ALTA', 'MEDIA', 'BAJA'];

  protected readonly hayCambios = computed(() => this.formulario.dirty);

  /**
   * En `ngOnInit` y no en el constructor: una entrada obligatoria todavía no
   * tiene valor cuando se construye el componente, y leerla ahí revienta. Ya
   * pasó una vez con el modal de revisión.
   *
   * <p>Se siembra una sola vez. Reconstruir el formulario ante cada cambio de la
   * entrada borraría lo que la persona está escribiendo.
   */
  ngOnInit(): void {
    this.sembrar();
  }

  protected get filas(): FormArray<FormularioDimension> {
    return this.formulario.controls.dimensiones;
  }

  protected titulo(dimension: DimensionDeRubrica): string {
    return TITULO_DIMENSION[dimension] ?? dimension;
  }

  protected hallazgos(dimension: DimensionDeRubrica): HallazgoDelAnalisis[] {
    return this.hallazgosPorDimension.get(dimension) ?? [];
  }

  /** La misma cita que en la lectura: si cambiara de nombre entre pantallas,
   *  dejaría de servir para comprobar nada. */
  protected cita(hallazgo: HallazgoDelAnalisis): string {
    return textoDeLaCita(hallazgo);
  }

  protected quitarHallazgo(dimension: DimensionDeRubrica, indice: number): void {
    const restantes = [...this.hallazgos(dimension)];
    restantes.splice(indice, 1);
    this.hallazgosPorDimension.set(dimension, restantes);
    this.formulario.markAsDirty();
  }

  /** Una dimensión valorada sin texto no es una valoración: es un hueco. */
  protected faltaLaValoracion(fila: FormularioDimension): boolean {
    return (
      fila.controls.estado.value === 'VALORADA' && fila.controls.valoracion.value.trim().length === 0
    );
  }

  protected get huecos(): number {
    return this.filas.controls.filter((fila) => this.faltaLaValoracion(fila)).length;
  }

  protected enviar(): void {
    if (this.huecos > 0) {
      this.formulario.markAllAsTouched();
      return;
    }
    this.guardar.emit({
      versionDelPrompt: this.rubrica().versionDelPrompt,
      modelo: this.rubrica().modelo,
      dimensiones: this.filas.controls.map((fila) => this.dimensionDe(fila)),
    });
  }

  private dimensionDe(fila: FormularioDimension): ValoracionDeDimension {
    const valores = fila.getRawValue();
    const ausente = valores.estado === 'AUSENTE';
    return {
      dimension: valores.dimension,
      estado: valores.estado,
      // Marcar una dimensión como sin material no puede dejar detrás la
      // valoración que tuviera: quedaría un texto contradiciendo su estado.
      valoracion: ausente ? '' : valores.valoracion.trim(),
      hallazgos: ausente ? [] : this.hallazgos(valores.dimension),
      recomendaciones: valores.recomendaciones
        .split('\n')
        .map((linea) => linea.trim())
        .filter((linea) => linea.length > 0),
      confianza: valores.confianza,
    };
  }

  private sembrar(): void {
    for (const d of this.rubrica().dimensiones) {
      this.hallazgosPorDimension.set(d.dimension, [...d.hallazgos]);
      this.filas.push(
        this.fb.nonNullable.group({
          dimension: this.fb.nonNullable.control(d.dimension),
          estado: this.fb.nonNullable.control(d.estado),
          valoracion: this.fb.nonNullable.control(d.valoracion ?? ''),
          confianza: this.fb.nonNullable.control(d.confianza),
          recomendaciones: this.fb.nonNullable.control(d.recomendaciones.join('\n')),
        }) as FormularioDimension,
      );
    }
  }
}
