import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { mensajeDeError } from '../../../core/data/api';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import {
  ArbolTaxonomia,
  AsignaturaTaxonomia,
  ErrorDeCarga,
  FacultadTaxonomia,
  GrupoTaxonomia,
  MunicipioCatalogo,
  NivelTaxonomia,
  ResultadoCargaTaxonomia,
  UniversidadTaxonomia,
} from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

type EstadoPantalla = 'cargando' | 'error' | 'datos';

/** Flujo de la carga por JSON: ningún paso se puede saltar. */
type PasoDeCarga = 'archivo' | 'simulado' | 'aplicado';

/** Nodo genérico del explorador, con lo que las acciones necesitan saber. */
interface NodoSeleccionado {
  id: string;
  nombre: string;
  activa: boolean;
}

interface ModalDeEdicion {
  modo: 'crear' | 'renombrar' | 'estado';
  nivel: NivelTaxonomia;
  nodo: NodoSeleccionado | null;
}

const NIVEL_CON_ARTICULO: Record<NivelTaxonomia, string> = {
  universidad: 'la universidad',
  facultad: 'la facultad',
  asignatura: 'la asignatura',
  grupo: 'el grupo',
};

const TITULO_DE_CREACION: Record<NivelTaxonomia, string> = {
  universidad: 'Nueva universidad',
  facultad: 'Nueva facultad',
  asignatura: 'Nueva asignatura',
  grupo: 'Nuevo grupo',
};

const MAX_BYTES_ARCHIVO = 1_048_576;

/**
 * Administración de la taxonomía académica: explorador en cascada de cuatro
 * niveles, carga masiva por JSON con simulación obligatoria y edición manual.
 *
 * El rol solo decide qué se dibuja; quien autoriza cada operación es el
 * backend (la carga, además, exige reautenticación por contraseña allí).
 */
@Component({
  selector: 'app-taxonomia',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, Icono, Skeleton, EstadoError, EstadoVacio],
  templateUrl: './taxonomia.html',
  styleUrl: './taxonomia.scss',
})
export class Taxonomia {
  private readonly servicio = inject(TaxonomiaService);

  // ----- Árbol y estado general -------------------------------------------
  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly arbol = signal<ArbolTaxonomia | null>(null);
  protected readonly verInactivos = signal(false);
  protected readonly refrescando = signal(false);

  // ----- Selección del explorador -----------------------------------------
  protected readonly universidadSel = signal<string | null>(null);
  protected readonly facultadSel = signal<string | null>(null);
  protected readonly asignaturaSel = signal<string | null>(null);
  protected readonly grupoSel = signal<string | null>(null);

  protected readonly universidades = computed(() => this.arbol()?.universidades ?? []);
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
  protected readonly grupoActivo = computed(
    () => this.grupos().find((g) => g.id === this.grupoSel()) ?? null,
  );

  /** Nivel más profundo con selección; decide la columna visible en móvil. */
  protected readonly profundidad = computed(() => {
    if (this.asignaturaSel()) {
      return 3;
    }
    if (this.facultadSel()) {
      return 2;
    }
    if (this.universidadSel()) {
      return 1;
    }
    return 0;
  });

  /**
   * Nivel donde está parado el usuario ahora mismo. Los niveles por encima
   * están seleccionados pero son el camino recorrido, no el punto de trabajo,
   * y se pintan distinto para que la ruta se lea de un vistazo.
   */
  protected readonly nivelActual = computed(() => {
    if (this.grupoSel()) {
      return 4;
    }
    return this.profundidad();
  });

  // ----- Carga por JSON ----------------------------------------------------
  protected readonly pasoCarga = signal<PasoDeCarga>('archivo');
  protected readonly archivoNombre = signal('');
  protected readonly archivoError = signal('');
  protected readonly simulando = signal(false);
  protected readonly aplicando = signal(false);
  protected readonly resultadoSimulacion = signal<ResultadoCargaTaxonomia | null>(null);
  protected readonly resultadoAplicacion = signal<ResultadoCargaTaxonomia | null>(null);
  protected readonly erroresCarga = signal<ErrorDeCarga[]>([]);
  protected readonly errorDeFlujo = signal('');
  protected contrasena = '';

  private cargaJson: unknown = null;

  protected readonly totalDesactivaciones = computed(() => {
    const r = this.resultadoSimulacion();
    if (!r) {
      return 0;
    }
    return (
      r.universidades.desactivaciones +
      r.facultades.desactivaciones +
      r.asignaturas.desactivaciones +
      r.grupos.desactivaciones
    );
  });

  // ----- Edición manual ----------------------------------------------------
  protected readonly modal = signal<ModalDeEdicion | null>(null);
  protected readonly guardando = signal(false);
  protected readonly errorModal = signal('');
  protected readonly municipios = signal<MunicipioCatalogo[]>([]);
  protected campoNombre = '';
  protected campoCodigo = '';
  protected campoPeriodo = '';
  protected campoSigla = '';
  protected campoMunicipio = '';

  constructor() {
    void this.cargar();
  }

  // ------------------------------------------------------------------ árbol

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    try {
      this.arbol.set(await this.servicio.obtenerArbol(this.verInactivos()));
      this.podarSeleccion();
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  /** Recarga en sitio tras una acción, sin volver al skeleton. */
  protected async refrescar(): Promise<void> {
    this.refrescando.set(true);
    try {
      this.arbol.set(await this.servicio.obtenerArbol(this.verInactivos()));
      this.podarSeleccion();
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    } finally {
      this.refrescando.set(false);
    }
  }

  protected alternarInactivos(): void {
    this.verInactivos.update((v) => !v);
    void this.refrescar();
  }

  /** Si un nodo seleccionado desapareció del árbol, la selección retrocede. */
  private podarSeleccion(): void {
    if (this.universidadSel() && !this.universidadActiva()) {
      this.universidadSel.set(null);
    }
    if (this.facultadSel() && !this.facultadActiva()) {
      this.facultadSel.set(null);
    }
    if (this.asignaturaSel() && !this.asignaturaActiva()) {
      this.asignaturaSel.set(null);
    }
    if (this.grupoSel() && !this.grupoActivo()) {
      this.grupoSel.set(null);
    }
  }

  protected seleccionarUniversidad(id: string): void {
    this.universidadSel.set(id === this.universidadSel() ? null : id);
    this.facultadSel.set(null);
    this.asignaturaSel.set(null);
    this.grupoSel.set(null);
  }

  protected seleccionarFacultad(id: string): void {
    this.facultadSel.set(id === this.facultadSel() ? null : id);
    this.asignaturaSel.set(null);
    this.grupoSel.set(null);
  }

  protected seleccionarAsignatura(id: string): void {
    this.asignaturaSel.set(id === this.asignaturaSel() ? null : id);
    this.grupoSel.set(null);
  }

  protected seleccionarGrupo(id: string): void {
    this.grupoSel.set(id === this.grupoSel() ? null : id);
  }

  /** Navegación por niveles en pantalla estrecha. */
  protected volverUnNivel(): void {
    if (this.asignaturaSel()) {
      this.asignaturaSel.set(null);
      this.grupoSel.set(null);
      return;
    }
    if (this.facultadSel()) {
      this.facultadSel.set(null);
      return;
    }
    this.universidadSel.set(null);
  }

  // -------------------------------------------------------------- conteos

  /** Cantidad con su sustantivo concordado: «1 grupo», «3 grupos». */
  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }

  protected proyectosDeAsignatura(asignatura: AsignaturaTaxonomia): number {
    return asignatura.grupos.reduce((total, grupo) => total + grupo.proyectos, 0);
  }

  protected proyectosDeFacultad(facultad: FacultadTaxonomia): number {
    return facultad.asignaturas.reduce(
      (total, asignatura) => total + this.proyectosDeAsignatura(asignatura),
      0,
    );
  }

  protected proyectosDeUniversidad(universidad: UniversidadTaxonomia): number {
    return universidad.facultades.reduce(
      (total, facultad) => total + this.proyectosDeFacultad(facultad),
      0,
    );
  }

  // -------------------------------------------------------- carga por JSON

  protected async alSeleccionarArchivo(evento: Event): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0];
    entrada.value = '';
    if (!archivo) {
      return;
    }
    this.reiniciarCarga();

    if (!archivo.name.toLowerCase().endsWith('.json')) {
      this.archivoError.set('El archivo debe ser un .json con el formato oficial.');
      return;
    }
    if (archivo.size > MAX_BYTES_ARCHIVO) {
      this.archivoError.set('El archivo supera el tamaño máximo de 1 MB.');
      return;
    }

    try {
      this.cargaJson = JSON.parse(await archivo.text()) as unknown;
      this.archivoNombre.set(archivo.name);
    } catch {
      this.archivoError.set('El archivo no contiene JSON válido; revísalo antes de continuar.');
    }
  }

  protected async simular(): Promise<void> {
    if (!this.cargaJson || this.simulando()) {
      return;
    }
    this.simulando.set(true);
    this.erroresCarga.set([]);
    this.errorDeFlujo.set('');
    try {
      this.resultadoSimulacion.set(await this.servicio.simularCarga(this.cargaJson));
      this.pasoCarga.set('simulado');
    } catch (error) {
      this.registrarErrorDeCarga(error);
    } finally {
      this.simulando.set(false);
    }
  }

  protected async aplicar(): Promise<void> {
    if (this.pasoCarga() !== 'simulado' || !this.contrasena || this.aplicando()) {
      return;
    }
    this.aplicando.set(true);
    this.erroresCarga.set([]);
    this.errorDeFlujo.set('');
    try {
      this.resultadoAplicacion.set(
        await this.servicio.aplicarCarga(this.contrasena, this.cargaJson),
      );
      this.pasoCarga.set('aplicado');
      await this.refrescar();
    } catch (error) {
      this.registrarErrorDeCarga(error);
    } finally {
      this.contrasena = '';
      this.aplicando.set(false);
    }
  }

  protected reiniciarCarga(): void {
    this.pasoCarga.set('archivo');
    this.cargaJson = null;
    this.archivoNombre.set('');
    this.archivoError.set('');
    this.resultadoSimulacion.set(null);
    this.resultadoAplicacion.set(null);
    this.erroresCarga.set([]);
    this.errorDeFlujo.set('');
    this.contrasena = '';
  }

  /** El 422 trae todos los errores con su ruta en el JSON; el resto, mensaje. */
  private registrarErrorDeCarga(error: unknown): void {
    if (error instanceof HttpErrorResponse && Array.isArray(error.error?.errors)
        && error.error.errors.length) {
      this.erroresCarga.set(error.error.errors as ErrorDeCarga[]);
      return;
    }
    this.errorDeFlujo.set(mensajeDeError(error));
  }

  // -------------------------------------------------------- edición manual

  protected abrirCrear(nivel: NivelTaxonomia): void {
    this.prepararModal({ modo: 'crear', nivel, nodo: null });
    if (nivel === 'universidad' && !this.municipios().length) {
      void this.cargarMunicipios();
    }
  }

  protected abrirRenombrar(nivel: NivelTaxonomia, nodo: NodoSeleccionado): void {
    this.prepararModal({ modo: 'renombrar', nivel, nodo });
    this.campoNombre = nodo.nombre;
  }

  protected abrirCambioDeEstado(nivel: NivelTaxonomia, nodo: NodoSeleccionado): void {
    this.prepararModal({ modo: 'estado', nivel, nodo });
  }

  protected cerrarModal(): void {
    if (!this.guardando()) {
      this.modal.set(null);
    }
  }

  private prepararModal(modal: ModalDeEdicion): void {
    this.campoNombre = '';
    this.campoCodigo = '';
    this.campoPeriodo = '';
    this.campoSigla = '';
    this.campoMunicipio = '';
    this.errorModal.set('');
    this.modal.set(modal);
  }

  private async cargarMunicipios(): Promise<void> {
    try {
      this.municipios.set(await this.servicio.obtenerMunicipios());
    } catch (error) {
      this.errorModal.set(mensajeDeError(error));
    }
  }

  protected nivelConArticulo(nivel: NivelTaxonomia): string {
    return NIVEL_CON_ARTICULO[nivel];
  }

  protected tituloModal(modal: ModalDeEdicion): string {
    if (modal.modo === 'crear') {
      return TITULO_DE_CREACION[modal.nivel];
    }
    if (modal.modo === 'renombrar') {
      return 'Renombrar ' + NIVEL_CON_ARTICULO[modal.nivel];
    }
    return (modal.nodo?.activa ? 'Desactivar ' : 'Activar ') + NIVEL_CON_ARTICULO[modal.nivel];
  }

  protected textoConfirmacion(modal: ModalDeEdicion): string {
    if (modal.modo === 'crear') {
      return 'Crear';
    }
    if (modal.modo === 'renombrar') {
      return 'Guardar nombre';
    }
    return modal.nodo?.activa ? 'Desactivar' : 'Activar';
  }

  /**
   * Impacto de desactivar el nodo del modal: cuántos descendientes y cuántos
   * proyectos cuelgan de él. Se calcula del árbol ya cargado.
   */
  protected readonly impacto = computed(() => {
    const modal = this.modal();
    if (!modal || modal.modo !== 'estado' || !modal.nodo) {
      return { hijos: 0, proyectos: 0 };
    }
    switch (modal.nivel) {
      case 'universidad': {
        const u = this.universidades().find((x) => x.id === modal.nodo!.id);
        if (!u) {
          return { hijos: 0, proyectos: 0 };
        }
        const asignaturas = u.facultades.flatMap((f) => f.asignaturas);
        const grupos = asignaturas.flatMap((a) => a.grupos);
        return {
          hijos: u.facultades.length + asignaturas.length + grupos.length,
          proyectos: this.proyectosDeUniversidad(u),
        };
      }
      case 'facultad': {
        const f = this.facultades().find((x) => x.id === modal.nodo!.id);
        if (!f) {
          return { hijos: 0, proyectos: 0 };
        }
        const grupos = f.asignaturas.flatMap((a) => a.grupos);
        return {
          hijos: f.asignaturas.length + grupos.length,
          proyectos: this.proyectosDeFacultad(f),
        };
      }
      case 'asignatura': {
        const a = this.asignaturas().find((x) => x.id === modal.nodo!.id);
        return a
          ? { hijos: a.grupos.length, proyectos: this.proyectosDeAsignatura(a) }
          : { hijos: 0, proyectos: 0 };
      }
      case 'grupo': {
        const g = this.grupos().find((x) => x.id === modal.nodo!.id);
        return g ? { hijos: 0, proyectos: g.proyectos } : { hijos: 0, proyectos: 0 };
      }
    }
  });

  protected async confirmarModal(): Promise<void> {
    const modal = this.modal();
    if (!modal || this.guardando()) {
      return;
    }
    this.guardando.set(true);
    this.errorModal.set('');
    try {
      if (modal.modo === 'crear') {
        await this.crearSegunNivel(modal.nivel);
      } else if (modal.modo === 'renombrar' && modal.nodo) {
        await this.servicio.renombrar(modal.nivel, modal.nodo.id, this.campoNombre.trim());
      } else if (modal.modo === 'estado' && modal.nodo) {
        await this.servicio.cambiarEstado(modal.nivel, modal.nodo.id, !modal.nodo.activa);
      }
      this.modal.set(null);
      await this.refrescar();
    } catch (error) {
      this.errorModal.set(mensajeDeError(error));
    } finally {
      this.guardando.set(false);
    }
  }

  private crearSegunNivel(nivel: NivelTaxonomia): Promise<void> {
    const nombre = this.campoNombre.trim();
    const codigo = this.campoCodigo.trim();
    switch (nivel) {
      case 'universidad':
        return this.servicio.crearUniversidad({
          nombre,
          sigla: this.campoSigla.trim(),
          codigoMunicipioDane: this.campoMunicipio,
        });
      case 'facultad':
        return this.servicio.crearFacultad(this.universidadSel()!, { nombre, codigo });
      case 'asignatura':
        return this.servicio.crearAsignatura(this.facultadSel()!, { nombre, codigo });
      case 'grupo':
        return this.servicio.crearGrupo(this.asignaturaSel()!, {
          nombre,
          codigo,
          periodo: this.campoPeriodo.trim(),
        });
    }
  }

  /**
   * Validez mínima del formulario del modal; el backend valida de verdad.
   * Es un método y no un `computed` a propósito: depende de campos `ngModel`
   * que no son señales, y debe reevaluarse en cada render.
   */
  protected modalEsValido(): boolean {
    const modal = this.modal();
    if (!modal) {
      return false;
    }
    if (modal.modo === 'estado') {
      return true;
    }
    if (modal.modo === 'renombrar') {
      return this.campoNombre.trim().length > 0;
    }
    if (modal.nivel === 'universidad') {
      return (
        this.campoNombre.trim().length > 0 &&
        this.campoSigla.trim().length > 0 &&
        this.campoMunicipio.length > 0
      );
    }
    if (modal.nivel === 'grupo') {
      return (
        this.campoNombre.trim().length > 0 &&
        this.campoCodigo.trim().length > 0 &&
        this.campoPeriodo.trim().length > 0
      );
    }
    return this.campoNombre.trim().length > 0 && this.campoCodigo.trim().length > 0;
  }
}
