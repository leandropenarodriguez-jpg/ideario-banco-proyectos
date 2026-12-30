import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { FiltroDeCatalogo, ProyectosService } from '../../../core/data/proyectos.service';
import { mensajeDeError } from '../../../core/data/api';
import { SIN_RECORTE, comoParametros } from '../../../shared/filtros/recorte-en-url';
import { anosConocidos } from '../../../shared/ui/barra-de-filtros/anos-conocidos';
import { BarraDeFiltros, hayRecorte } from '../../../shared/ui/barra-de-filtros/barra-de-filtros';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import {
  ProyectoEnTarjeta,
  TarjetaProyecto,
} from '../../../shared/ui/tarjeta-proyecto/tarjeta-proyecto';
import { RepositorioPublico } from '../../publico/repositorio/repositorio';
import { BarraDeSeleccion } from './barra-de-seleccion';
import { ConfirmarAnalisis } from './confirmar-analisis';

/** Tamaño de página del catálogo. */
const PROYECTOS_POR_PAGINA = 60;

/** Un recorte sin nada puesto. Es con lo que arranca la pantalla. */
const CATALOGO_SIN_RECORTE: FiltroDeCatalogo = {};

/**
 * Esta pantalla es el catálogo de **lo ya validado**, no el inventario de todo
 * lo que hay en el sistema.
 *
 * <p>`aprobado` es lo que pasó las dos validaciones y espera publicación;
 * `publicado` es lo que ya es accesible. Lo anterior —borradores, envíos, lo que
 * está en revisión o volvió al autor— vive en Validación, que es donde se
 * trabaja sobre ello. Enseñarlo aquí mezclaría dos oficios: consultar el
 * catálogo y despachar una cola.
 *
 * <p>El recorte va en la petición y no como un filtro más de la pantalla a
 * propósito: no es una preferencia de quien mira, es qué pantalla es esta.
 */
const ESTADOS_DEL_CATALOGO = ['aprobado', 'publicado'] as const;

/**
 * El catálogo de proyectos de la plataforma.
 *
 * <p>Una sola columna de rejilla. La ficha del análisis que ocupaba el tercio
 * derecho **se retiró**: no hay motor ni tabla detrás, y un panel rotulado «en
 * construcción» que se abre al elegir una tarjeta cobra un clic por no enseñar
 * nada. El sitio del análisis es la ficha completa del proyecto, que ya lo
 * tiene, y ahí se llega pulsando la tarjeta.
 *
 * <p>La barra de búsqueda y filtros ya no vive aquí: es
 * `app-barra-de-filtros`, compartida con la bandeja del autor, que usa
 * exactamente la misma. Esta pantalla solo decide **qué consulta** lanza con el
 * recorte que recibe, y proyecta dentro de la barra lo único que es suyo: el
 * conmutador de cara.
 *
 * <p>La ficha de consulta se abre desde la tarjeta completa. ODS, análisis por
 * IA y decisiones no se anticipan aquí: pertenecen al recorrido de Validación.
 */
@Component({
  selector: 'app-proyectos-admin',
  standalone: true,
  imports: [
    NgTemplateOutlet,
    RouterLink,
    BarraDeFiltros,
    BarraDeSeleccion,
    ConfirmarAnalisis,
    EstadoError,
    EstadoVacio,
    RepositorioPublico,
    Skeleton,
    TarjetaProyecto,
  ],
  templateUrl: './proyectos-admin.html',
  styleUrl: './proyectos-admin.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProyectosAdmin {
  private readonly proyectos = inject(ProyectosService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);

  /**
   * Los años se capturan de la primera carga, sin filtros, y ya no se recalculan.
   *
   * <p>Derivarlos del catálogo visible sería circular: al filtrar por 2025 el
   * catálogo se queda solo con 2025, la lista de años se queda con un año, y
   * entonces no hay forma de volver a 2026 desde el propio desplegable.
   *
   * <p>Salen de la primera página, así que un año que solo tenga proyectos más
   * allá del proyecto número sesenta no aparece. Es deuda conocida: la respuesta
   * buena es que el servidor devuelva los años distintos, y no se hace ahora
   * porque son proyectos de demostración y el catálogo real todavía no existe.
   */
  protected readonly anosDisponibles = signal<number[]>([]);

  /** Lo que la barra ha recortado. Vacío al arrancar. */
  private readonly recorte = signal<FiltroDeCatalogo>(CATALOGO_SIN_RECORTE);

  protected readonly hayFiltros = computed(() => hayRecorte(this.recorte()));

  /**
   * Las dos caras del mismo repositorio: la privada, que es este catálogo de
   * gestión, y la pública, que es lo que ve cualquiera desde fuera.
   *
   * <p>Van en un interruptor dentro de la pantalla y ya no en un elemento del
   * menú. Aquel llevaba a la web pública, con su banner y sin barra lateral: era
   * la única entrada del panel que **salía del panel**, y volver obligaba a
   * retroceder. Comparar las dos caras es una tarea de administración, y las
   * tareas de administración no deberían echarte del panel.
   */
  protected readonly vista = signal<'privada' | 'publica'>('privada');

  protected readonly contenido = signal<ProyectoEnTarjeta[]>([]);
  protected readonly total = signal(0);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal('');

  // ----- Elegir proyectos para analizar --------------------------------------

  /**
   * Los identificadores elegidos, en el orden en que se eligieron.
   *
   * <p>Una lista y no un conjunto: el orden es lo que hace que la dirección que
   * se comparte sea estable. Con un `Set` el mismo grupo de proyectos daba una
   * URL distinta cada vez, y dos enlaces que se ven distintos y llevan al mismo
   * sitio hacen dudar de si llevan al mismo sitio.
   *
   * <p><strong>No sobrevive al recorte.</strong> Cambiar los filtros no vacía la
   * selección a propósito: se eligen tres proyectos de Educación, se cambia a
   * Salud y se eligen dos más. Vaciarla al filtrar obligaría a hacer una sola
   * búsqueda por análisis.
   */
  protected readonly elegidos = signal<readonly string[]>([]);
  protected readonly confirmando = signal(false);

  constructor() {
    // El buscador de la cabecera navega aquí con `?texto=`. La barra lee ese
    // mismo parámetro para enseñarlo escrito y para reaccionar a las búsquedas
    // siguientes; esta pantalla lo lee para que la **primera** consulta salga ya
    // con el texto puesto. Sin esto habría dos peticiones: una en blanco y otra
    // cuando la barra, que se construye después, avisara del recorte.
    const texto = this.ruta.snapshot.queryParamMap.get('texto')?.trim() ?? '';
    if (texto) {
      this.recorte.set({ texto });
    }
    void this.consultar(true);
  }

  protected filtrar(recorte: FiltroDeCatalogo): void {
    this.recorte.set(recorte);
    void this.consultar();
  }

  /**
   * <p>No se vuelve a consultar el catálogo privado: sigue en memoria y al
   * regresar aparece tal como se dejó, con sus filtros puestos.
   */
  protected cambiarVista(vista: 'privada' | 'publica'): void {
    if (this.vista() === vista) {
      return;
    }
    this.vista.set(vista);
  }

  protected reintentar(): void {
    void this.consultar();
  }

  protected estaElegido(id: string): boolean {
    return this.elegidos().includes(id);
  }

  protected alternarElegido(id: string): void {
    this.elegidos.update((actuales) =>
      actuales.includes(id) ? actuales.filter((elegido) => elegido !== id) : [...actuales, id],
    );
  }

  /** Quitar es tan fácil como poner, y está a la vista en la barra. */
  protected vaciarSeleccion(): void {
    this.elegidos.set([]);
  }

  protected pedirConfirmacion(): void {
    this.confirmando.set(true);
  }

  protected cerrarConfirmacion(): void {
    this.confirmando.set(false);
  }

  /**
   * Al análisis, con la selección en la dirección.
   *
   * <p>Va en la URL y no en un servicio compartido porque el apartado de análisis
   * vive **fuera de este armazón**: un servicio a nivel de aplicación sobreviviría
   * a la navegación pero no a recargar ni a compartir el enlace, y compartir un
   * análisis es la mitad de para qué existe el apartado.
   */
  protected abrirElAnalisis(): void {
    const proyectos = this.elegidos();
    this.confirmando.set(false);
    void this.router.navigate(['/analisis'], {
      queryParams: comoParametros({ ...SIN_RECORTE, proyectos }),
    });
  }

  /**
   * @param primera si es la carga inicial, de la que salen los años que se
   *                ofrecen. Solo entonces el catálogo viene sin recortar.
   */
  private async consultar(primera = false): Promise<void> {
    this.cargando.set(true);
    this.mensajeError.set('');

    const filtro: FiltroDeCatalogo = {
      ...this.recorte(),
      estados: ESTADOS_DEL_CATALOGO,
    };

    try {
      const pagina = await this.proyectos.catalogo(filtro, 0, PROYECTOS_POR_PAGINA);
      const contenido = pagina.content as ProyectoEnTarjeta[];
      this.total.set(pagina.page.totalElements);
      this.contenido.set(contenido);

      // Los años se acumulan y no se reducen. La carga inicial los siembra sin
      // recortar, y las siguientes solo pueden añadir: si la lista saliera del
      // resultado ya filtrado, elegir 2025 la dejaría con un único año y no
      // habría forma de saltar a 2024 sin quitar el filtro.
      this.anosDisponibles.update((conocidos) =>
        anosConocidos(primera ? [] : conocidos, contenido),
      );
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.contenido.set([]);
      this.total.set(0);
    } finally {
      this.cargando.set(false);
    }
  }
}
