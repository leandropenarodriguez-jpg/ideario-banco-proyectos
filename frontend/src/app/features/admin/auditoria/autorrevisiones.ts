import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { mensajeDeError } from '../../../core/data/api';
import { AuditoriaService } from '../../../core/data/auditoria.service';
import { AutorrevisionAuditoria, DecisionProyecto } from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

type EstadoCarga = 'cargando' | 'ok' | 'error';

const ETIQUETA_DECISION: Record<DecisionProyecto, string> = {
  aprobado: 'Aprobado',
  rechazado: 'Rechazado',
  devuelto: 'Devuelto al autor',
};

@Component({
  selector: 'app-autorrevisiones',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, RouterLink, EstadoError, EstadoVacio, Skeleton],
  templateUrl: './autorrevisiones.html',
  styleUrl: './autorrevisiones.scss',
})
export class Autorrevisiones {
  private readonly auditoria = inject(AuditoriaService);

  protected readonly estado = signal<EstadoCarga>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly filas = signal<AutorrevisionAuditoria[]>([]);

  constructor() {
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    try {
      this.filas.set(await this.auditoria.autorrevisiones());
      this.estado.set('ok');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected etiquetaDecision(decision: DecisionProyecto): string {
    return ETIQUETA_DECISION[decision] ?? decision;
  }
}
