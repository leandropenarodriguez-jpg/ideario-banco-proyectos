import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';

import { DashboardService } from '../../../core/data/dashboard.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import {
  ProyectoDeCatalogo,
  PuntoSerieMensual,
  ResumenDashboard,
} from '../../../core/models/modelos';
import { comoFiltroDeCatalogo, estaRecortado } from '../../../shared/filtros/recorte-en-url';
import { resumenDeFilas } from '../../../shared/filtros/resumen-de-filas';
import { GraficoBarras } from '../../../shared/ui/grafico-barras/grafico-barras';
import { BarrasEtiquetadas, EstadoDeLaGrafica, FilaDeBarra } from '../graficas/barras-etiquetadas';
import { RepartoDeEspera, repartoDeEspera } from '../espera-de-validacion';
import { ORDEN_DE_ESTADOS, colorDeEstado } from '../paleta-de-datos';
import { TableroService } from '../tablero.service';

/** El estado en el que un proyecto está esperando a que alguien lo mire. */
const ESTADO_EN_ESPERA = 'enviado';

/** Tope de una consulta al catálogo; el servidor no devuelve más de cien. */
const TOPE_DE_CONSULTA = 100;

/**
 * Estado y tiempo: dónde está cada proyecto y cuánto lleva ahí.
 *
 * <p>Todo sale de datos que ya existen —el resumen del panel y el catálogo—, así
 * que <strong>no depende de ningún motor</strong>: se puede leer hoy, sin IA y
 * sin gastar nada.
 *
 * <p>Las tres gráficas cargan y fallan por separado a propósito. Si la cola de
 * validación no se puede calcular, el reparto por estado sigue siendo cierto y
 * se enseña; tumbar el tablero entero por una consulta sería perder tres datos
 * buenos por uno malo.
 *
 * <p><strong>Desde D2 obedece al recorte, y de dos maneras.</strong> Sin recorte
 * las cifras salen del resumen que agrega el servidor: son exactas y no cuestan
 * una consulta extra. Con recorte salen del catálogo, que es lo único que el
 * servidor sabe filtrar, y entonces la página **dice sobre cuántos proyectos está
 * calculada**. La alternativa era dejar dos de las tres gráficas ignorando los
 * filtros, y eso es el fallo que no da error: un número creíble y equivocado bajo
 * una barra de filtros puesta.
 */
@Component({
  selector: 'app-estado-y-tiempo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [BarrasEtiquetadas, GraficoBarras],
  templateUrl: './estado-y-tiempo.html',
  styleUrl: './estado-y-tiempo.scss',
})
export class EstadoYTiempo {
  private readonly dashboard = inject(DashboardService);
  private readonly proyectos = inject(ProyectosService);
  private readonly tablero = inject(TableroService);

  protected readonly estadoDelResumen = signal<EstadoDeLaGrafica>('cargando');
  protected readonly estadoDeLaEspera = signal<EstadoDeLaGrafica>('cargando');

  private readonly resumen = signal<ResumenDashboard | null>(null);
  protected readonly espera = signal<RepartoDeEspera | null>(null);

  /** Las filas del catálogo que cumplen el recorte, cuando hay recorte. */
  private readonly filas = signal<readonly ProyectoDeCatalogo[]>([]);
  private readonly totalDelRecorte = signal(0);

  protected readonly hayRecorte = computed(() => estaRecortado(this.tablero.recorte()));

  constructor() {
    // Se recarga cuando lo pide el armazón y cuando cambia el recorte. La primera
    // lectura entra por aquí también: el efecto corre al montarse.
    effect(() => {
      this.tablero.ordenDeRecarga();
      this.tablero.recorte();
      void this.cargar();
    });
  }

  private readonly recalculado = computed(() =>
    resumenDeFilas(this.filas(), this.totalDelRecorte(), new Map(), new Date()),
  );

  /** Si los repartos están hechos sobre todo lo que cumple el recorte. */
  protected readonly completo = computed(() => this.filas().length >= this.totalDelRecorte());

  protected readonly medidos = computed(() => this.filas().length);
  protected readonly total = computed(() => this.totalDelRecorte());

  /**
   * Por qué faltan proyectos: son dos causas distintas y culpar a la equivocada
   * es peor que callarse.
   *
   * <p>Con una selección puesta, lo que falta es que los elegidos no pasan el
   * filtro —o no aparecen en la ventana del catálogo—. Sin selección, lo que
   * falta es lo que no cupo en una consulta. Se vio en pantalla: eligiendo tres
   * borradores con el estado «publicado» puesto, el aviso decía que el catálogo
   * devuelve cien por consulta, que es cierto y no tiene nada que ver.
   */
  protected readonly porQueFaltan = computed<'seleccion' | 'tope'>(() =>
    this.tablero.recorte().proyectos.length ? 'seleccion' : 'tope',
  );

  /**
   * El estado vacío tiene que decir **cuál** vacío es.
   *
   * <p>«Todavía no hay proyectos en el sistema» bajo un filtro que deja fuera
   * cincuenta y nueve es falso, y manda a esperar algo que ya ocurrió.
   */
  protected readonly mensajeVacio = computed(() =>
    this.hayRecorte()
      ? 'Ningún proyecto cumple el recorte. Quita algún filtro de arriba para volver a ver el conjunto.'
      : 'Todavía no hay proyectos en el sistema.',
  );

  protected readonly mensajeSinCola = computed(() =>
    this.hayRecorte()
      ? 'Ningún proyecto del recorte está esperando validación.'
      : 'No hay ningún proyecto esperando validación.',
  );

  /** Por estado, en el orden del flujo y no por tamaño: los estados son una secuencia. */
  protected readonly filasPorEstado = computed<FilaDeBarra[]>(() => {
    const porEstado = this.hayRecorte()
      ? this.recalculado().porEstado
      : (this.resumen()?.porEstado ?? []);
    const encontrado = new Map(porEstado.map((fila) => [fila.clave, fila]));

    return ORDEN_DE_ESTADOS.filter((clave) => encontrado.has(clave)).map((clave) => {
      const fila = encontrado.get(clave);
      return {
        clave,
        etiqueta: fila?.etiqueta ?? clave,
        valor: fila?.valor ?? 0,
        color: colorDeEstado(clave).token,
      };
    });
  });

  protected readonly filasDeEspera = computed<FilaDeBarra[]>(() =>
    (this.espera()?.tramos ?? []).map((tramo) => ({
      clave: tramo.clave,
      etiqueta: tramo.etiqueta,
      nota: tramo.nota,
      valor: tramo.proyectos,
      color: tramo.color,
    })),
  );

  protected readonly enviosPorMes = computed<readonly PuntoSerieMensual[]>(() =>
    this.hayRecorte() ? this.recalculado().enviosPorMes : (this.resumen()?.enviosPorMes ?? []),
  );

  protected readonly totalDeProyectos = computed(() =>
    this.filasPorEstado().reduce((suma, fila) => suma + fila.valor, 0),
  );

  /** Si el servidor tiene más de los que caben en una consulta, se dice. */
  protected readonly esperaRecortada = computed(() => {
    const espera = this.espera();
    return espera !== null && espera.total > espera.medidos;
  });

  private async cargar(): Promise<void> {
    this.estadoDelResumen.set('cargando');
    this.estadoDeLaEspera.set('cargando');

    const recorte = this.tablero.recorte();
    const recortado = estaRecortado(recorte);
    const filtro = comoFiltroDeCatalogo(recorte);

    /**
     * Los estados en espera, cruzados con el recorte. Si alguien filtra por
     * «publicado», la cola de validación de ese recorte está vacía: es cierto y
     * hay que enseñarlo vacío, no enseñar la cola entera como si el filtro no
     * existiera.
     */
    const estadosDeLaEspera =
      recorte.estados.length && !recorte.estados.includes(ESTADO_EN_ESPERA)
        ? []
        : [ESTADO_EN_ESPERA];

    const [resumen, cola, catalogo] = await Promise.allSettled([
      // Sin recorte manda el resumen agregado del servidor: exacto y gratis.
      recortado ? Promise.resolve(null) : this.dashboard.obtenerResumen(),
      estadosDeLaEspera.length
        ? this.proyectos.catalogo({ ...filtro, estados: estadosDeLaEspera }, 0, TOPE_DE_CONSULTA)
        : Promise.resolve(null),
      recortado ? this.proyectos.catalogo(filtro, 0, TOPE_DE_CONSULTA) : Promise.resolve(null),
    ]);

    if (recortado) {
      if (catalogo.status === 'fulfilled' && catalogo.value) {
        this.filas.set(this.deLaSeleccion(catalogo.value.content, recorte.proyectos));
        // Con una selección puesta, el total que importa es cuántos se
        // eligieron, no cuántos deja pasar el filtro: es lo que permite decir
        // «de los 23 elegidos, 18 están en esta ventana».
        this.totalDelRecorte.set(
          recorte.proyectos.length
            ? recorte.proyectos.length
            : catalogo.value.page.totalElements,
        );
        this.estadoDelResumen.set('datos');
      } else {
        this.estadoDelResumen.set('error');
      }
    } else if (resumen.status === 'fulfilled' && resumen.value) {
      this.resumen.set(resumen.value);
      this.estadoDelResumen.set('datos');
    } else {
      this.estadoDelResumen.set('error');
    }

    if (cola.status === 'fulfilled') {
      const filas = this.deLaSeleccion(cola.value?.content ?? [], recorte.proyectos);
      const totalDeLaCola = recorte.proyectos.length
        ? filas.length
        : (cola.value?.page.totalElements ?? 0);
      this.espera.set(repartoDeEspera(filas, totalDeLaCola));
      this.estadoDeLaEspera.set('datos');
    } else {
      this.estadoDeLaEspera.set('error');
    }

    this.tablero.marcarActualizado();
  }

  /**
   * La selección explícita, aplicada aquí y no en la consulta.
   *
   * <p>El catálogo no sabe filtrar por una lista de identificadores, así que el
   * cruce se hace sobre las filas recibidas. Con la selección puesta, lo que se
   * mide son exactamente los elegidos que aparecen en esa ventana; el total pasa
   * a ser su recuento, no el del servidor, porque el del servidor cuenta los que
   * el filtro deja pasar y no los que se eligieron.
   */
  private deLaSeleccion<T extends { readonly id: string }>(
    filas: readonly T[],
    elegidos: readonly string[],
  ): readonly T[] {
    return elegidos.length ? filas.filter((fila) => elegidos.includes(fila.id)) : filas;
  }
}
