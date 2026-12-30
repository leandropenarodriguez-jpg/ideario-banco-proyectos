import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { mensajeDeError } from '../../../core/data/api';
import { AdjuntosService } from '../../../core/data/adjuntos.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { ValidacionService } from '../../../core/data/validacion.service';
import {
  AdjuntoProyecto,
  ObservacionProyecto,
  PasoHistorial,
  ProyectoDetalle as Detalle,
} from '../../../core/models/modelos';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { Icono } from '../../../shared/ui/icono/icono';
import { ProyectoAutoria } from '../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { ProyectoFicha } from '../proyecto-ficha/proyecto-ficha';

type EstadoPantalla = 'cargando' | 'error' | 'datos';

/**
 * Consulta de un proyecto sin ánimo de decidir.
 *
 * <p>Es la misma ficha que ve quien revisa, en página completa y sin acciones:
 * quien entra aquí viene a leer, no a resolver. Decidir se hace desde la
 * bandeja, que es donde está el trabajo pendiente.
 */
@Component({
  selector: 'app-proyecto-detalle',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, Icono, Skeleton, EstadoBadge, EstadoError, ProyectoFicha, ProyectoAutoria],
  templateUrl: './proyecto-detalle.html',
  styleUrl: './proyecto-detalle.scss',
})
export class ProyectoDetalle {
  private readonly proyectos = inject(ProyectosService);
  private readonly validacion = inject(ValidacionService);
  private readonly adjuntos = inject(AdjuntosService);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly ficha = signal<Detalle | null>(null);
  protected readonly documentos = signal<AdjuntoProyecto[]>([]);
  protected readonly historial = signal<PasoHistorial[]>([]);
  protected readonly observaciones = signal<ObservacionProyecto[]>([]);
  constructor() {
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    const id = this.ruta.snapshot.paramMap.get('id');
    if (!id) {
      this.mensajeError.set('La dirección no indica ningún proyecto.');
      this.estado.set('error');
      return;
    }
    try {
      const [ficha, documentos, historial, observaciones] = await Promise.all([
        this.proyectos.detalle(id),
        this.adjuntos.listar(id),
        this.validacion.historial(id),
        this.validacion.observaciones(id),
      ]);
      this.ficha.set(ficha);
      this.documentos.set(documentos);
      this.historial.set(historial);
      this.observaciones.set(observaciones);
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }
}
