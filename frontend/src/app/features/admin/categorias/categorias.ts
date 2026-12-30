import {
  ChangeDetectionStrategy,
  Component,
  HostListener,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { mensajeDeError } from '../../../core/data/api';
import {
  CategoriaCatalogo,
  CatalogosService,
  TipoProyectoCatalogo,
} from '../../../core/data/catalogos.service';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

type EstadoPantalla = 'cargando' | 'datos' | 'error';
type RecursoCatalogo = 'categoria' | 'tipo';
type ModoEdicion = 'crear' | 'renombrar' | 'estado';
type ElementoCatalogo = CategoriaCatalogo | TipoProyectoCatalogo;

interface EdicionCatalogo {
  readonly recurso: RecursoCatalogo;
  readonly modo: ModoEdicion;
  readonly elemento: ElementoCatalogo | null;
}

@Component({
  selector: 'app-categorias',
  standalone: true,
  imports: [ReactiveFormsModule, EstadoError, EstadoVacio, Icono, Skeleton],
  templateUrl: './categorias.html',
  styleUrl: './categorias.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Categorias {
  private readonly servicio = inject(CatalogosService);
  private origenDeEdicion: HTMLElement | null = null;

  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly mensajeOperacion = signal('');
  protected readonly categorias = signal<CategoriaCatalogo[]>([]);
  protected readonly tipos = signal<TipoProyectoCatalogo[]>([]);
  protected readonly incluirInactivos = signal(false);
  protected readonly texto = signal('');
  protected readonly edicion = signal<EdicionCatalogo | null>(null);
  protected readonly guardando = signal(false);
  protected readonly errorEdicion = signal('');

  protected readonly formulario = new FormGroup({
    nombre: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(100)],
    }),
    clave: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{0,31}$/)],
    }),
  });

  protected readonly categoriasVisibles = computed(() =>
    this.filtrar(this.categorias()).filter(
      (categoria) => this.incluirInactivos() || categoria.activa,
    ),
  );

  protected readonly tiposVisibles = computed(() =>
    this.filtrar(this.tipos()).filter((tipo) => this.incluirInactivos() || tipo.activo),
  );

  protected readonly categoriasActivas = computed(
    () => this.categorias().filter((categoria) => categoria.activa).length,
  );

  protected readonly tiposActivos = computed(
    () => this.tipos().filter((tipo) => tipo.activo).length,
  );

  constructor() {
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    this.mensajeError.set('');
    try {
      const incluirInactivos = this.incluirInactivos();
      const [categorias, tipos] = await Promise.all([
        this.servicio.categoriasAdministrables(incluirInactivos),
        this.servicio.tiposAdministrables(incluirInactivos),
      ]);
      this.categorias.set(categorias);
      this.tipos.set(tipos);
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected alternarInactivos(): void {
    this.incluirInactivos.update((valor) => !valor);
    void this.cargar();
  }

  protected escribir(texto: string): void {
    this.texto.set(texto);
  }

  protected abrirCreacion(recurso: RecursoCatalogo): void {
    this.prepararEdicion({ recurso, modo: 'crear', elemento: null });
  }

  protected abrirRenombrar(recurso: RecursoCatalogo, elemento: ElementoCatalogo): void {
    this.prepararEdicion({ recurso, modo: 'renombrar', elemento });
    this.formulario.controls.nombre.setValue(elemento.nombre);
  }

  protected abrirCambioDeEstado(recurso: RecursoCatalogo, elemento: ElementoCatalogo): void {
    this.prepararEdicion({ recurso, modo: 'estado', elemento });
  }

  protected cerrarEdicion(): void {
    if (!this.guardando()) {
      this.cerrarYDevolverFoco();
    }
  }

  @HostListener('document:keydown.escape')
  protected cerrarConEscape(): void {
    if (this.edicion()) {
      this.cerrarEdicion();
    }
  }

  protected tituloEdicion(edicion: EdicionCatalogo): string {
    const nombre = edicion.recurso === 'categoria' ? 'categoría' : 'tipo de proyecto';
    if (edicion.modo === 'crear') {
      return `Crear ${nombre}`;
    }
    if (edicion.modo === 'renombrar') {
      return `Renombrar ${nombre}`;
    }
    return `${this.estaActivo(edicion.elemento!) ? 'Desactivar' : 'Activar'} ${nombre}`;
  }

  protected textoConfirmacion(edicion: EdicionCatalogo): string {
    if (edicion.modo === 'crear') {
      return 'Crear';
    }
    if (edicion.modo === 'renombrar') {
      return 'Guardar nombre';
    }
    return this.estaActivo(edicion.elemento!) ? 'Desactivar' : 'Activar';
  }

  protected puedeGuardar(edicion: EdicionCatalogo): boolean {
    if (edicion.modo === 'estado') {
      return true;
    }
    if (edicion.recurso === 'tipo' || edicion.modo === 'renombrar') {
      return this.formulario.controls.nombre.valid;
    }
    return this.formulario.valid;
  }

  protected estaActivo(elemento: ElementoCatalogo): boolean {
    return 'activa' in elemento ? elemento.activa : elemento.activo;
  }

  /** Concordancia: la categoría queda «activa», el tipo de proyecto «activo». */
  private adjetivo(recurso: RecursoCatalogo, activo: boolean): string {
    if (recurso === 'categoria') {
      return activo ? 'activa' : 'inactiva';
    }
    return activo ? 'activo' : 'inactivo';
  }

  private pronombre(recurso: RecursoCatalogo): string {
    return recurso === 'categoria' ? 'la' : 'lo';
  }

  /**
   * Lo que va a pasar, dicho entero antes de pulsar. Incluye dónde queda el
   * elemento: el miedo que produce desactivar no es perder la clasificación,
   * es no saber si se puede volver atrás.
   */
  protected textoDeEstado(edicion: EdicionCatalogo): string {
    const elemento = edicion.elemento!;
    const nombre = elemento.nombre;
    if (!this.estaActivo(elemento)) {
      return `Vas a activar «${nombre}». Volverá a ofrecerse al registrar un proyecto.`;
    }
    const adjetivo = this.adjetivo(edicion.recurso, false);
    const pronombre = this.pronombre(edicion.recurso);
    return (
      `Vas a desactivar «${nombre}». Los proyectos que ya ${pronombre} usan conservan su ` +
      `clasificación y no se ofrecerá en registros nuevos. Sigue en esta lista como ` +
      `${adjetivo}: puedes volver a activar${pronombre} cuando quieras.`
    );
  }

  /** El aviso nombra el elemento y su estado nuevo, no la operación interna. */
  private avisoDeGuardado(edicion: EdicionCatalogo, nombre: string, activoAhora: boolean): string {
    if (edicion.modo === 'crear') {
      return `«${nombre}» se creó y ya se ofrece al registrar un proyecto.`;
    }
    if (edicion.modo === 'renombrar') {
      return `El nombre quedó como «${nombre}».`;
    }
    const adjetivo = this.adjetivo(edicion.recurso, activoAhora);
    const pronombre = this.pronombre(edicion.recurso);
    return activoAhora
      ? `«${nombre}» vuelve a estar ${adjetivo} y se ofrece al registrar un proyecto.`
      : `«${nombre}» quedó ${adjetivo}. Sigue en esta lista y puedes volver a activar${pronombre} cuando quieras.`;
  }

  protected async guardar(): Promise<void> {
    const edicion = this.edicion();
    if (!edicion || this.guardando() || !this.puedeGuardar(edicion)) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.guardando.set(true);
    this.errorEdicion.set('');
    try {
      const nombre = this.formulario.controls.nombre.value.trim();
      const nombreDelAviso = edicion.modo === 'estado' ? edicion.elemento!.nombre : nombre;
      let activoAhora = true;
      if (edicion.modo === 'crear') {
        if (edicion.recurso === 'categoria') {
          await this.servicio.crearCategoria(nombre, this.formulario.controls.clave.value.trim());
        } else {
          await this.servicio.crearTipo(nombre);
        }
      } else if (edicion.modo === 'renombrar' && edicion.elemento) {
        if (edicion.recurso === 'categoria') {
          await this.servicio.renombrarCategoria(edicion.elemento.id, nombre);
        } else {
          await this.servicio.renombrarTipo(edicion.elemento.id, nombre);
        }
      } else if (edicion.elemento) {
        const nuevoEstado = !this.estaActivo(edicion.elemento);
        if (edicion.recurso === 'categoria') {
          await this.servicio.cambiarEstadoDeCategoria(edicion.elemento.id, nuevoEstado);
        } else {
          await this.servicio.cambiarEstadoDeTipo(edicion.elemento.id, nuevoEstado);
        }
        // Desactivar no es borrar. Con los inactivos ocultos la fila se iría de
        // la pantalla justo al pulsar, que es exactamente lo que se lee como
        // «lo he borrado»; así se queda donde estaba, marcada y con «Activar»
        // a un clic. Lo que el usuario apaga a propósito no se le esconde.
        if (!nuevoEstado) {
          this.incluirInactivos.set(true);
        }
        activoAhora = nuevoEstado;
      }

      this.mensajeOperacion.set(this.avisoDeGuardado(edicion, nombreDelAviso, activoAhora));
      this.cerrarYDevolverFoco();
      await this.cargar();
    } catch (error) {
      this.errorEdicion.set(mensajeDeError(error));
    } finally {
      this.guardando.set(false);
    }
  }

  private prepararEdicion(edicion: EdicionCatalogo): void {
    this.origenDeEdicion =
      document.activeElement instanceof HTMLElement ? document.activeElement : null;
    this.formulario.reset({ nombre: '', clave: '' });
    this.errorEdicion.set('');
    this.mensajeOperacion.set('');
    this.edicion.set(edicion);
  }

  private cerrarYDevolverFoco(): void {
    this.edicion.set(null);
    const origen = this.origenDeEdicion;
    this.origenDeEdicion = null;
    queueMicrotask(() => origen?.focus());
  }

  private filtrar<T extends ElementoCatalogo>(elementos: readonly T[]): T[] {
    const consulta = this.normalizar(this.texto());
    if (!consulta) {
      return [...elementos];
    }
    return elementos.filter((elemento) => {
      const clave = 'clave' in elemento ? elemento.clave : '';
      return this.normalizar(`${elemento.nombre} ${clave}`).includes(consulta);
    });
  }

  private normalizar(valor: string): string {
    return valor
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .trim()
      .toLowerCase();
  }
}
