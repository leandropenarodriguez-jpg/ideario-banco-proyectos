import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  model,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, debounceTime, distinctUntilChanged } from 'rxjs';

import { mensajeDeError } from '../../../core/data/api';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import {
  ProyectoEnTarjeta,
  TarjetaProyecto,
} from '../../../shared/ui/tarjeta-proyecto/tarjeta-proyecto';

const POR_PAGINA = 24;

/** Lo que espera el usuario mientras escribe antes de que salga la consulta. */
const ESPERA_DEL_BUSCADOR = 250;

/**
 * Elegir qué proyectos entran en el análisis.
 *
 * <p><strong>No es el listado de proyectos otra vez.</strong> Aquí solo hay lo
 * que sirve para decidir si un proyecto entra o sale: buscarlo, verlo y
 * añadirlo. La gestión —validar, editar, publicar— vive en su apartado, y
 * repetirla aquí obligaría a mantener dos sitios donde se hace lo mismo y a
 * explicar en cuál manda.
 *
 * <p><strong>Su buscador es suyo y no recorta el tablero.</strong> Escribir aquí
 * sirve para encontrar el proyecto que se quiere añadir; si además moviera las
 * gráficas, buscar «agua» para añadir un proyecto cambiaría todas las cifras de
 * la página de al lado sin haber pedido nada de eso.
 *
 * <p><strong>Añadir y quitar funcionan sin cursor.</strong> El botón de cada
 * tarjeta va siempre visible: en una pantalla táctil no existe «pasar por
 * encima», y una tarjeta que solo se añade con el ratón encima no se puede
 * añadir desde un móvil.
 */
@Component({
  selector: 'app-seleccion-de-proyectos',
  standalone: true,
  imports: [FormsModule, EstadoError, EstadoVacio, Icono, Skeleton, TarjetaProyecto],
  templateUrl: './seleccion-de-proyectos.html',
  styleUrl: './seleccion-de-proyectos.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SeleccionDeProyectos {
  private readonly proyectos = inject(ProyectosService);

  /** Los identificadores elegidos. Los escribe el armazón en la URL. */
  readonly elegidos = model.required<readonly string[]>();

  protected readonly texto = signal('');
  protected readonly filas = signal<readonly ProyectoEnTarjeta[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected readonly cargando = signal(true);
  protected readonly cargandoMas = signal(false);
  protected readonly mensajeError = signal('');

  private readonly tecleado = new Subject<void>();

  protected readonly hayMas = computed(() => this.filas().length < this.total());

  /** Cuántos de los elegidos se están viendo ahora mismo en la lista. */
  protected readonly elegidosALaVista = computed(() => {
    const elegidos = this.elegidos();
    return this.filas().filter((fila) => elegidos.includes(fila.id)).length;
  });

  protected readonly rotuloDeElegidos = computed(() => {
    const cuantos = this.elegidos().length;
    return cuantos === 1 ? '1 proyecto en el análisis' : `${cuantos} proyectos en el análisis`;
  });

  constructor() {
    this.tecleado
      .pipe(debounceTime(ESPERA_DEL_BUSCADOR), takeUntilDestroyed())
      .subscribe(() => void this.consultar());

    void this.consultar();
  }

  protected escribir(valor: string): void {
    this.texto.set(valor);
    this.tecleado.next();
  }

  protected limpiarTexto(): void {
    this.texto.set('');
    void this.consultar();
  }

  protected estaElegido(id: string): boolean {
    return this.elegidos().includes(id);
  }

  protected alternar(id: string): void {
    const actuales = this.elegidos();
    this.elegidos.set(
      actuales.includes(id) ? actuales.filter((elegido) => elegido !== id) : [...actuales, id],
    );
  }

  /**
   * Vaciar la selección entera.
   *
   * <p>Sin confirmación: es reversible sin coste —se vuelven a elegir, y no se ha
   * perdido ningún dato— y confirmar cada acción reversible enseña a descartar
   * los diálogos sin leerlos, que es lo que hace que se pierda el que sí
   * importaba.
   */
  protected vaciar(): void {
    this.elegidos.set([]);
  }

  protected reintentar(): void {
    void this.consultar();
  }

  protected async siguientePagina(): Promise<void> {
    if (this.cargandoMas() || !this.hayMas()) {
      return;
    }
    this.cargandoMas.set(true);
    try {
      const siguiente = this.pagina() + 1;
      const respuesta = await this.proyectos.catalogo(
        { texto: this.texto().trim() || null },
        siguiente,
        POR_PAGINA,
      );
      this.pagina.set(siguiente);
      this.filas.update((actuales) => [
        ...actuales,
        ...(respuesta.content as ProyectoEnTarjeta[]),
      ]);
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
    } finally {
      this.cargandoMas.set(false);
    }
  }

  /**
   * El catálogo completo, **sin recortar por estado**: un análisis puede querer
   * mirar borradores igual que publicados, y este panel no es el catálogo de lo
   * validado.
   */
  private async consultar(): Promise<void> {
    this.cargando.set(true);
    this.mensajeError.set('');
    try {
      const respuesta = await this.proyectos.catalogo(
        { texto: this.texto().trim() || null },
        0,
        POR_PAGINA,
      );
      this.pagina.set(0);
      this.filas.set(respuesta.content as ProyectoEnTarjeta[]);
      this.total.set(respuesta.page.totalElements);
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.filas.set([]);
      this.total.set(0);
    } finally {
      this.cargando.set(false);
    }
  }
}
