import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';

import { mensajeDeError } from '../../../core/data/api';
import { FiltroDeCatalogo, ProyectosService } from '../../../core/data/proyectos.service';
import {
  BandejaDelAutor,
  CupoDeBorradores,
  EstadoProyecto,
  ProyectoDeAutor,
} from '../../../core/models/modelos';
import { anosConocidos } from '../../../shared/ui/barra-de-filtros/anos-conocidos';
import { BarraDeFiltros, hayRecorte } from '../../../shared/ui/barra-de-filtros/barra-de-filtros';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import {
  ProyectoEnTarjeta,
  TarjetaProyecto,
} from '../../../shared/ui/tarjeta-proyecto/tarjeta-proyecto';

/** Tamaño de página. El mismo del catálogo: es la misma consulta. */
const PROYECTOS_POR_PAGINA = 60;

const SIN_RECORTE: FiltroDeCatalogo = {};

interface FiltroEstadoAutor {
  readonly clave: EstadoProyecto | null;
  readonly etiqueta: string;
}

/**
 * Recortes rápidos de estado para la bandeja de proyectos enviados.
 * «Devueltos» va primero después de «Todos» porque es lo único que requiere
 * acción inmediata del autor.
 */
const ESTADOS_BANDEJA_PROYECTOS: readonly FiltroEstadoAutor[] = [
  { clave: null, etiqueta: 'Todos' },
  { clave: 'devuelto', etiqueta: 'Devueltos' },
  { clave: 'enviado', etiqueta: 'Enviados' },
  { clave: 'en_revision', etiqueta: 'En revisión' },
  { clave: 'aprobado', etiqueta: 'Aprobados' },
  { clave: 'publicado', etiqueta: 'Publicados' },
  { clave: 'archivado', etiqueta: 'Archivados' },
  { clave: 'rechazado', etiqueta: 'Rechazados' },
];

/**
 * La bandeja del autor: el mismo catálogo del administrador, recortado a lo
 * suyo, con separación explícita entre proyectos enviados y borradores,
 * recorte rápido por estado y confirmación clara al archivar.
 */
@Component({
  selector: 'app-panel-autor',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [BarraDeFiltros, EstadoError, EstadoVacio, Icono, Skeleton, TarjetaProyecto],
  templateUrl: './panel-autor.html',
  styleUrl: './panel-autor.scss',
})
export class PanelAutor {
  private readonly servicio = inject(ProyectosService);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly estadosBandeja = ESTADOS_BANDEJA_PROYECTOS;
  protected readonly bandeja = signal<BandejaDelAutor>(this.bandejaInicial());
  protected readonly estadoSeleccionado = signal<EstadoProyecto | null>(null);
  protected readonly avisoOperativo = signal(this.leerAvisoDeNavegacion());

  private readonly recorte = signal<FiltroDeCatalogo>(SIN_RECORTE);

  protected readonly hayFiltros = computed(
    () => hayRecorte(this.recorte()) || (!this.esBorradores() && this.estadoSeleccionado() !== null),
  );

  protected readonly contenido = signal<ProyectoDeAutor[]>([]);
  protected readonly total = signal(0);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal('');

  protected readonly cupo = signal<CupoDeBorradores | null>(null);
  protected readonly cupoLleno = computed(() => {
    const actual = this.cupo();
    return actual !== null && actual.borradores >= actual.maximo;
  });

  protected readonly anosDisponibles = signal<number[]>([]);

  protected readonly tarjetas = computed<ProyectoEnTarjeta[]>(
    () => this.contenido() as unknown as ProyectoEnTarjeta[],
  );

  protected readonly esBorradores = computed(() => this.bandeja() === 'borradores');

  constructor() {
    void this.consultar(true);
    void this.cargarCupo();
  }

  protected filtrar(recorte: FiltroDeCatalogo): void {
    this.recorte.set(recorte);
    void this.consultar();
  }

  protected filtrarEstado(estado: EstadoProyecto | null): void {
    if (this.estadoSeleccionado() === estado) {
      return;
    }
    this.estadoSeleccionado.set(estado);
    void this.consultar();
  }

  protected cambiarBandeja(bandeja: BandejaDelAutor): void {
    if (this.bandeja() === bandeja) {
      return;
    }
    this.bandeja.set(bandeja);
    void this.router.navigate([], {
      relativeTo: this.ruta,
      queryParams: { bandeja },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
    void this.consultar();
  }

  protected cerrarAviso(): void {
    this.avisoOperativo.set('');
  }

  /** El formulario del propio autor, que se abre en solo lectura si no toca editar. */
  protected rutaDe(proyecto: ProyectoEnTarjeta): readonly unknown[] {
    return ['/autor/proyectos', proyecto.id, 'editar'];
  }

  protected nuevoProyecto(): void {
    void this.router.navigate(['/autor/proyectos/nuevo']);
  }

  protected reintentar(): void {
    void this.consultar();
  }

  /** Concordancia: «1 proyecto», nunca «1 proyectos». */
  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }

  private filtroActual(): FiltroDeCatalogo {
    const base = this.recorte();
    const estado = !this.esBorradores() ? this.estadoSeleccionado() : null;
    if (!estado) {
      return base;
    }
    return { ...base, estados: [estado] };
  }

  private async consultar(primera = false): Promise<void> {
    this.cargando.set(true);
    this.mensajeError.set('');

    try {
      const pagina = await this.servicio.misProyectos(
        this.bandeja(),
        this.filtroActual(),
        0,
        PROYECTOS_POR_PAGINA,
      );
      this.total.set(pagina.page.totalElements);
      this.contenido.set(pagina.content);

      this.anosDisponibles.update((conocidos) =>
        anosConocidos(primera ? [] : conocidos, pagina.content),
      );
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.contenido.set([]);
      this.total.set(0);
    } finally {
      this.cargando.set(false);
    }
  }

  private async cargarCupo(): Promise<void> {
    try {
      this.cupo.set(await this.servicio.cupoDeBorradores());
    } catch {
      this.cupo.set(null);
    }
  }

  protected verEnElMapa(): void {
    void this.router.navigate(['/autor/mapa']);
  }

  private bandejaInicial(): BandejaDelAutor {
    const parametro = this.ruta.snapshot.queryParamMap.get('bandeja');
    return parametro === 'borradores' ? 'borradores' : 'proyectos';
  }

  private leerAvisoDeNavegacion(): string {
    const nav = this.router.getCurrentNavigation()?.extras.state as
      | { avisoArchivado?: string }
      | undefined;
    if (nav?.avisoArchivado) {
      return nav.avisoArchivado;
    }
    const estadoHistorial =
      typeof history !== 'undefined'
        ? (history.state as { avisoArchivado?: string } | null)
        : null;
    return estadoHistorial?.avisoArchivado ?? '';
  }
}
