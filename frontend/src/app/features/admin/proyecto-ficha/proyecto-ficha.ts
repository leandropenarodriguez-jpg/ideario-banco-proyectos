import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';

import { mensajeDeError } from '../../../core/data/api';
import { AdjuntosService } from '../../../core/data/adjuntos.service';
import {
  AdjuntoProyecto,
  ObservacionProyecto,
  PasoHistorial,
  ProyectoDetalle,
} from '../../../core/models/modelos';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { Icono } from '../../../shared/ui/icono/icono';
import { PanelAnalisis } from '../analisis/panel-analisis';

/**
 * Ficha del proyecto tal como la lee quien revisa: texto largo jerarquizado,
 * documentos, observaciones e historial.
 *
 * <p>Vive aparte porque la usan dos pantallas —la revisión y la consulta desde
 * Proyectos— y son la misma lectura: duplicarla garantizaría
 * que una de las dos se quedase atrás.
 */
@Component({
  selector: 'app-proyecto-ficha',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, Icono, EstadoBadge, PanelAnalisis],
  templateUrl: './proyecto-ficha.html',
  styleUrl: './proyecto-ficha.scss',
})
export class ProyectoFicha {
  private readonly adjuntos = inject(AdjuntosService);

  readonly ficha = input.required<ProyectoDetalle>();
  readonly documentos = input.required<AdjuntoProyecto[]>();
  readonly historial = input.required<PasoHistorial[]>();
  readonly observaciones = input.required<ObservacionProyecto[]>();

  /**
   * El análisis es una ayuda de la revisión y no forma parte de la consulta
   * privada abierta desde Proyectos.
   */
  readonly conAnalisis = input(false);

  protected readonly descargando = signal<string | null>(null);
  protected readonly errorDescarga = signal('');

  protected async descargar(adjunto: AdjuntoProyecto): Promise<void> {
    this.descargando.set(adjunto.id);
    this.errorDescarga.set('');
    try {
      await this.adjuntos.descargar(adjunto);
    } catch (error) {
      this.errorDescarga.set(mensajeDeError(error));
    } finally {
      this.descargando.set(null);
    }
  }

  protected peso(bytes: number): string {
    return bytes < 1024 * 1024
      ? `${Math.max(1, Math.round(bytes / 1024))} kB`
      : `${(bytes / 1024 / 1024).toFixed(1)} MB`;
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }
}
