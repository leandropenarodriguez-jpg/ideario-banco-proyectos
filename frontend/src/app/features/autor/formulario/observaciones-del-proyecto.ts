import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';

import { mensajeDeError } from '../../../core/data/api';
import { ValidacionService } from '../../../core/data/validacion.service';
import {
  EstadoProyecto,
  ObservacionProyecto,
  PasoHistorial,
} from '../../../core/models/modelos';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

/**
 * Observaciones del revisor e historial de estados dentro de la vista del autor.
 *
 * <p>Cierra el hueco del bloque 9.A: antes, un autor con un proyecto devuelto o
 * rechazado abría su ficha sin ver el motivo registrado por el administrador.
 * Aquí la observación más reciente sale al frente (con opción de desplegar
 * anteriores), y el historial de estados se consulta bajo demanda para no cargar
 * peticiones extra cuando no se abre.
 */
@Component({
  selector: 'app-observaciones-del-proyecto',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, EstadoBadge, Icono, Skeleton],
  templateUrl: './observaciones-del-proyecto.html',
  styleUrl: './observaciones-del-proyecto.scss',
})
export class ObservacionesDelProyecto {
  private readonly validacion = inject(ValidacionService);

  readonly proyectoId = input.required<string>();
  readonly estado = input.required<EstadoProyecto>();

  protected readonly cargando = signal(false);
  protected readonly error = signal('');
  protected readonly observaciones = signal<ObservacionProyecto[]>([]);
  protected readonly mostrarAnteriores = signal(false);

  protected readonly historialAbierto = signal(false);
  protected readonly cargandoHistorial = signal(false);
  protected readonly errorHistorial = signal('');
  protected readonly historial = signal<PasoHistorial[]>([]);
  private historialCargadoPara: string | null = null;

  protected readonly esDevuelto = computed(() => this.estado() === 'devuelto');
  protected readonly esRechazado = computed(() => this.estado() === 'rechazado');

  /** Orden descendente para que la observación que provocó la devolución salga primera. */
  protected readonly ordenadas = computed(() =>
    [...this.observaciones()].sort((a, b) => b.fecha.localeCompare(a.fecha)),
  );

  protected readonly ultima = computed(() => this.ordenadas()[0] ?? null);
  protected readonly anteriores = computed(() => this.ordenadas().slice(1));

  /** En borrador solo se muestra el panel si el docente ya dejó observaciones de acompañamiento. */
  protected readonly debeMostrarPanel = computed(() => {
    if (this.estado() === 'borrador') {
      return this.observaciones().length > 0;
    }
    return (
      this.esDevuelto() ||
      this.esRechazado() ||
      this.cargando() ||
      this.error().length > 0 ||
      this.observaciones().length > 0 ||
      this.estado() !== 'borrador'
    );
  });

  constructor() {
    effect(() => {
      const id = this.proyectoId();
      this.estado();
      this.mostrarAnteriores.set(false);
      this.historialAbierto.set(false);
      this.historialCargadoPara = null;
      this.historial.set([]);
      this.errorHistorial.set('');

      if (!id) {
        this.observaciones.set([]);
        this.error.set('');
        this.cargando.set(false);
        return;
      }
      void this.cargarObservaciones(id);
    });
  }

  protected async cargarObservaciones(id = this.proyectoId()): Promise<void> {
    if (!id) {
      return;
    }
    this.cargando.set(true);
    this.error.set('');
    try {
      this.observaciones.set(await this.validacion.observaciones(id));
    } catch (error) {
      this.error.set(mensajeDeError(error));
      this.observaciones.set([]);
    } finally {
      this.cargando.set(false);
    }
  }

  protected async alternarHistorial(): Promise<void> {
    const abrir = !this.historialAbierto();
    this.historialAbierto.set(abrir);
    if (!abrir) {
      return;
    }
    const id = this.proyectoId();
    if (this.historialCargadoPara === id && !this.errorHistorial()) {
      return;
    }
    await this.cargarHistorial(id);
  }

  protected async cargarHistorial(id = this.proyectoId()): Promise<void> {
    this.cargandoHistorial.set(true);
    this.errorHistorial.set('');
    try {
      const pasos = await this.validacion.historial(id);
      this.historial.set([...pasos].sort((a, b) => b.fecha.localeCompare(a.fecha)));
      this.historialCargadoPara = id;
    } catch (error) {
      this.errorHistorial.set(mensajeDeError(error));
    } finally {
      this.cargandoHistorial.set(false);
    }
  }

  protected etiquetaConteo(cantidad: number): string {
    return `${cantidad} ${cantidad === 1 ? 'observación' : 'observaciones'}`;
  }
}
