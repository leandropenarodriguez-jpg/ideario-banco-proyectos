import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { SesionService } from '../../../core/auth/sesion.service';
import { mensajeDeError } from '../../../core/data/api';
import { CatalogosService, OpcionCatalogo } from '../../../core/data/catalogos.service';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { ValidacionService } from '../../../core/data/validacion.service';
import { EstadoPendiente, FilaBandeja, FiltroBandeja } from '../../../core/models/modelos';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { ProyectoAutoria } from '../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

type EstadoPantalla = 'cargando' | 'error' | 'datos';

/**
 * Tramos de espera, en días corridos: no hay calendario de festivos con el que
 * contar días hábiles, y contarlos mal sería peor que no contarlos.
 *
 * Hasta 7 la revisión va en plazo; de 8 a 15 se ha pasado; por encima de 15 el
 * proyecto lleva parado más que el ciclo entero. El color solo refuerza: la
 * cifra en días va escrita en la fila y es quien porta el dato.
 */
const DIAS_EN_PLAZO = 7;
const DIAS_FUERA_DE_PLAZO = 15;

type Urgencia = 'normal' | 'atencion' | 'falla';

@Component({
  selector: 'app-validacion',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, Icono, Skeleton, EstadoBadge, EstadoError, EstadoVacio, ProyectoAutoria],
  templateUrl: './validacion.html',
  styleUrl: './validacion.scss',
})
export class Validacion {
  private readonly servicio = inject(ValidacionService);
  private readonly catalogos = inject(CatalogosService);
  private readonly taxonomia = inject(TaxonomiaService);
  private readonly sesion = inject(SesionService, { optional: true });

  protected readonly esProfesor = computed(() => this.sesion?.usuario()?.rol === 'profesor');
  protected readonly rutaBase = computed(() =>
    this.esProfesor() ? '/autor/validacion' : '/admin/validacion',
  );

  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly filas = signal<FilaBandeja[]>([]);
  protected readonly filtroEstado = signal<EstadoPendiente | null>(null);
  protected readonly filtroCategoria = signal<string | null>(null);
  protected readonly filtroFacultad = signal<string | null>(null);

  /**
   * Opciones de los desplegables. Se piden aparte de la cola y su fallo no
   * rompe la pantalla: quedarse sin poder filtrar es molesto, pero quedarse sin
   * bandeja porque el catálogo no respondió es no poder trabajar.
   */
  protected readonly categorias = signal<OpcionCatalogo[]>([]);
  protected readonly facultades = signal<OpcionCatalogo[]>([]);

  protected readonly hayFiltros = computed(
    () =>
      this.filtroEstado() !== null ||
      this.filtroCategoria() !== null ||
      this.filtroFacultad() !== null,
  );
  protected readonly total = computed(() => this.filas().length);

  /** Cuántas superan el plazo; alimenta el aviso de cabecera, si lo hay. */
  protected readonly fueraDePlazo = computed(
    () => this.filas().filter((f) => this.urgencia(f) !== 'normal').length,
  );

  constructor() {
    void this.cargar();
    void this.cargarOpciones();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    try {
      const filtro: FiltroBandeja = {};
      const soloEstado = this.filtroEstado();
      if (soloEstado) {
        filtro.estado = soloEstado;
      }
      const categoria = this.filtroCategoria();
      if (categoria) {
        filtro.categoriaId = categoria;
      }
      const facultad = this.filtroFacultad();
      if (facultad) {
        filtro.facultadId = facultad;
      }
      // Los filtros se aplican en la consulta y no sobre la lista ya traída: la
      // bandeja está paginada, y filtrar una página es filtrar lo que cupo.
      this.filas.set(await this.servicio.bandeja(filtro));
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected alternarEstado(estado: EstadoPendiente): void {
    this.filtroEstado.update((actual) => (actual === estado ? null : estado));
    void this.cargar();
  }

  protected filtroActivo(estado: EstadoPendiente): boolean {
    return this.filtroEstado() === estado;
  }

  protected cambiarCategoria(valor: string): void {
    this.filtroCategoria.set(valor || null);
    void this.cargar();
  }

  protected cambiarFacultad(valor: string): void {
    this.filtroFacultad.set(valor || null);
    void this.cargar();
  }

  protected limpiarFiltros(): void {
    this.filtroEstado.set(null);
    this.filtroCategoria.set(null);
    this.filtroFacultad.set(null);
    void this.cargar();
  }

  /**
   * Categorías y facultades para los desplegables.
   *
   * <p>Solo se ofrecen las facultades <strong>activas</strong>: filtrar por una
   * desactivada devolvería siempre cero y parecería un fallo de la bandeja.
   *
   * <p>No se ofrece filtro por grupo aunque el backend lo acepte. En una
   * pantalla de triaje el grupo es demasiado fino —hay decenas por facultad— y
   * llegar hasta él obliga a encadenar universidad, facultad y asignatura, que
   * son cuatro desplegables para acotar una cola que rara vez pasa de veinte
   * filas. Quien necesite ese detalle lo tiene en la ficha del proyecto.
   */
  private async cargarOpciones(): Promise<void> {
    try {
      this.categorias.set(await this.catalogos.categorias());
    } catch {
      // Sin categorías se sigue pudiendo trabajar; el desplegable no aparece.
      this.categorias.set([]);
    }
    try {
      const arbol = await this.taxonomia.obtenerArbol(false);
      this.facultades.set(
        arbol.universidades
          .filter((universidad) => universidad.activa)
          .flatMap((universidad) =>
            universidad.facultades
              .filter((facultad) => facultad.activa)
              .map((facultad) => ({ id: facultad.id, nombre: facultad.nombre })),
          ),
      );
    } catch {
      this.facultades.set([]);
    }
  }

  // ----- Espera -------------------------------------------------------------

  protected diasEsperando(fila: FilaBandeja): number {
    const transcurrido = Date.now() - new Date(fila.recibidoEl).getTime();
    return Math.max(0, Math.floor(transcurrido / 86_400_000));
  }

  protected urgencia(fila: FilaBandeja): Urgencia {
    const dias = this.diasEsperando(fila);
    if (dias > DIAS_FUERA_DE_PLAZO) {
      return 'falla';
    }
    return dias > DIAS_EN_PLAZO ? 'atencion' : 'normal';
  }

  /** «hoy», «1 día», «23 días»: concordado, nunca «1 días». */
  protected espera(fila: FilaBandeja): string {
    const dias = this.diasEsperando(fila);
    if (dias === 0) {
      return 'hoy';
    }
    return this.plural(dias, 'día', 'días');
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }
}
