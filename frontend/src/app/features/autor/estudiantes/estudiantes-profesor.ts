import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { mensajeDeError } from '../../../core/data/api';
import { FiltroDeCatalogo, ProyectosService } from '../../../core/data/proyectos.service';
import { EstadoProyecto, ProyectoDeCatalogo } from '../../../core/models/modelos';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { ProyectoAutoria } from '../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

type EstadoPantalla = 'cargando' | 'error' | 'datos';

interface ChipEstado {
  readonly valor: EstadoProyecto | null;
  readonly etiqueta: string;
}

const CHIPS_ESTADO: readonly ChipEstado[] = [
  { valor: null, etiqueta: 'Todos' },
  { valor: 'enviado', etiqueta: 'Enviados' },
  { valor: 'en_revision', etiqueta: 'En revisión' },
  { valor: 'devuelto', etiqueta: 'Devueltos' },
  { valor: 'borrador', etiqueta: 'Borradores' },
  { valor: 'aprobado', etiqueta: 'Aprobados' },
  { valor: 'publicado', etiqueta: 'Publicados' },
  { valor: 'rechazado', etiqueta: 'Rechazados' },
];

/**
 * Seguimiento docente: todos los proyectos de los estudiantes asignados al
 * profesor autenticado (borradores, enviados, en revisión, devueltos, aprobados
 * o publicados), estrictamente aislados por `tutor_id` en el backend.
 */
@Component({
  selector: 'app-estudiantes-profesor',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    FormsModule,
    RouterLink,
    EstadoBadge,
    EstadoError,
    EstadoVacio,
    Icono,
    ProyectoAutoria,
    Skeleton,
  ],
  templateUrl: './estudiantes-profesor.html',
  styleUrl: './estudiantes-profesor.scss',
})
export class EstudiantesProfesor {
  private readonly proyectos = inject(ProyectosService);

  protected readonly chips = CHIPS_ESTADO;
  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly filas = signal<ProyectoDeCatalogo[]>([]);
  protected readonly total = signal(0);
  protected readonly estadoFiltro = signal<EstadoProyecto | null>(null);
  protected readonly texto = signal('');

  protected readonly pendientesDeRevision = computed(
    () =>
      this.filas().filter((fila) => fila.estado === 'enviado' || fila.estado === 'en_revision')
        .length,
  );
  protected readonly hayFiltros = computed(
    () => this.estadoFiltro() !== null || this.texto().trim().length > 0,
  );

  constructor() {
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    try {
      const estadoElegido = this.estadoFiltro();
      const consulta = this.texto().trim();
      const filtro: FiltroDeCatalogo = {
        ...(estadoElegido ? { estados: [estadoElegido] } : {}),
        ...(consulta ? { texto: consulta } : {}),
      };
      const pagina = await this.proyectos.tutorados(filtro, 0, 60);
      this.filas.set(pagina.content);
      this.total.set(pagina.page.totalElements);
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected elegirEstado(estado: EstadoProyecto | null): void {
    if (this.estadoFiltro() === estado) {
      return;
    }
    this.estadoFiltro.set(estado);
    void this.cargar();
  }

  protected buscar(): void {
    void this.cargar();
  }

  protected limpiarFiltros(): void {
    this.estadoFiltro.set(null);
    this.texto.set('');
    void this.cargar();
  }

  protected ubicacionDe(fila: ProyectoDeCatalogo): string {
    const municipio = fila.ubicacion?.municipio;
    const departamento = fila.ubicacion?.departamento;
    if (municipio && departamento) {
      return `${municipio}, ${departamento}`;
    }
    return municipio || departamento || 'Sin ubicación';
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }
}
