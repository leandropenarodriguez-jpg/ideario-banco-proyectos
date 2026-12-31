import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';

import { mensajeDeError } from '../../../core/data/api';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import {
  AsignaturaTaxonomia,
  FacultadTaxonomia,
  GrupoTaxonomia,
  UniversidadTaxonomia,
} from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

/**
 * Elección del grupo académico por cascada.
 *
 * <p>Solo se pide el árbol de nodos activos: un grupo desactivado no admite
 * proyectos nuevos y el backend lo rechaza, así que ofrecerlo sería enseñar un
 * camino cerrado.
 *
 * <p>Dos grados de selección (DISENO.md §4): los niveles ya recorridos quedan
 * en gris como ruta y el nivel donde trabaja el usuario en azul. Con cuatro
 * columnas encendidas por igual no se sabría dónde está parado.
 */
@Component({
  selector: 'app-selector-grupo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [EstadoError, EstadoVacio, Icono, Skeleton],
  templateUrl: './selector-grupo.html',
  styleUrl: './selector-grupo.scss',
})
export class SelectorGrupo {
  private readonly taxonomia = inject(TaxonomiaService);

  /** Grupo ya elegido, para reponer la ruta al volver a la pantalla. */
  readonly grupoSeleccionado = input<string | null>(null);
  /** Bloquea la elección cuando el proyecto ya no admite cambio de procedencia. */
  readonly bloqueado = input(false);
  readonly elegido = output<GrupoTaxonomia & { ruta: string }>();
  readonly rutaResuelta = output<string>();

  protected readonly cargando = signal(true);
  protected readonly error = signal('');
  protected readonly universidades = signal<UniversidadTaxonomia[]>([]);

  protected readonly universidadSel = signal<string | null>(null);
  protected readonly facultadSel = signal<string | null>(null);
  protected readonly asignaturaSel = signal<string | null>(null);

  protected readonly universidadActiva = computed(
    () => this.universidades().find((u) => u.id === this.universidadSel()) ?? null,
  );
  protected readonly facultades = computed(() => this.universidadActiva()?.facultades ?? []);
  protected readonly facultadActiva = computed(
    () => this.facultades().find((f) => f.id === this.facultadSel()) ?? null,
  );
  protected readonly asignaturas = computed(() => this.facultadActiva()?.asignaturas ?? []);
  protected readonly asignaturaActiva = computed(
    () => this.asignaturas().find((a) => a.id === this.asignaturaSel()) ?? null,
  );
  protected readonly grupos = computed(() => this.asignaturaActiva()?.grupos ?? []);

  /** Nivel más profundo elegido; decide cuál columna lleva el azul. */
  protected readonly nivelActual = computed(() => {
    if (this.asignaturaSel()) return 3;
    if (this.facultadSel()) return 2;
    if (this.universidadSel()) return 1;
    return 0;
  });

  constructor() {
    effect(() => {
      this.grupoSeleccionado();
      this.universidades();
      this.reponerRuta();
    });
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.cargando.set(true);
    this.error.set('');
    try {
      const arbol = await this.taxonomia.obtenerArbol(false);
      this.universidades.set(arbol.universidades);
      this.reponerRuta();
    } catch (error) {
      this.error.set(mensajeDeError(error));
    } finally {
      this.cargando.set(false);
    }
  }

  /** Si ya había grupo elegido, se reabre su rama; si solo existe una universidad, se preselecciona. */
  private reponerRuta(): void {
    const buscado = this.grupoSeleccionado();
    const listaUniversidades = this.universidades();
    if (buscado) {
      for (const universidad of listaUniversidades) {
        for (const facultad of universidad.facultades) {
          for (const asignatura of facultad.asignaturas) {
            const grupo = asignatura.grupos.find((actual) => actual.id === buscado);
            if (grupo) {
              this.universidadSel.set(universidad.id);
              this.facultadSel.set(facultad.id);
              this.asignaturaSel.set(asignatura.id);
              this.rutaResuelta.emit(this.rutaDe(universidad, facultad, asignatura, grupo));
              return;
            }
          }
        }
      }
    }
    if (!this.universidadSel() && listaUniversidades.length === 1) {
      const unica = listaUniversidades[0];
      this.universidadSel.set(unica.id);
      if (unica.facultades.length === 1) {
        this.elegirFacultad(unica.facultades[0]);
      }
    }
  }

  protected elegirUniversidad(universidad: UniversidadTaxonomia): void {
    this.universidadSel.set(universidad.id);
    this.facultadSel.set(null);
    this.asignaturaSel.set(null);
    if (universidad.facultades.length === 1) {
      this.elegirFacultad(universidad.facultades[0]);
    }
  }

  protected elegirFacultad(facultad: FacultadTaxonomia): void {
    this.facultadSel.set(facultad.id);
    this.asignaturaSel.set(facultad.asignaturas.length === 1 ? facultad.asignaturas[0].id : null);
  }

  protected elegirAsignatura(asignatura: AsignaturaTaxonomia): void {
    this.asignaturaSel.set(asignatura.id);
  }

  protected elegirGrupo(grupo: GrupoTaxonomia): void {
    if (this.bloqueado()) {
      return;
    }
    const universidad = this.universidadActiva();
    const facultad = this.facultadActiva();
    const asignatura = this.asignaturaActiva();
    if (!universidad || !facultad || !asignatura) {
      return;
    }
    const ruta = this.rutaDe(universidad, facultad, asignatura, grupo);
    this.elegido.emit({ ...grupo, ruta });
  }

  private rutaDe(
    universidad: UniversidadTaxonomia,
    facultad: FacultadTaxonomia,
    asignatura: AsignaturaTaxonomia,
    grupo: GrupoTaxonomia,
  ): string {
    return [
      universidad.sigla,
      facultad.codigo,
      asignatura.codigo,
      `${grupo.codigo} · ${grupo.periodo}`,
    ]
      .filter(Boolean)
      .join(' › ');
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }
}
