import { ChangeDetectionStrategy, Component, computed, effect, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { mensajeDeError } from '../../../core/data/api';
import { DashboardService } from '../../../core/data/dashboard.service';
import { ExportacionService } from '../../../core/data/exportacion.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { ValidacionService } from '../../../core/data/validacion.service';
import { SesionService } from '../../../core/auth/sesion.service';
import {
  ESTADOS_DEL_FLUJO,
  ETIQUETA_ESTADO,
  EstadoProyecto,
  FilaBandeja,
  ProyectoDeCatalogo,
  ResumenDashboard,
  TipoActividad,
} from '../../../core/models/modelos';
import { hace as tiempoRelativo } from '../../../shared/formato/tiempo-relativo';
import { Avatar } from '../../../shared/ui/avatar/avatar';
import { MiniaturaProyecto } from '../../../shared/ui/miniatura-proyecto/miniatura-proyecto';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { GraficoBarras } from '../../../shared/ui/grafico-barras/grafico-barras';
import { Icono, NombreIcono } from '../../../shared/ui/icono/icono';
import { KpiCard, TonoKpi } from '../../../shared/ui/kpi-card/kpi-card';
import { ProyectoAutoria } from '../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { FiltrosDelPanel } from './filtros-del-panel';
import { resumenDeFilas } from '../../../shared/filtros/resumen-de-filas';

type EstadoCarga = 'cargando' | 'ok' | 'error';

/** Icono y tono de cada indicador de la banda, en el orden del servicio. */
const MAXIMO_PROYECTOS_PANEL = 4;
const MAXIMO_ACTIVIDAD_PANEL = 3;

/**
 * Lo que cabe en una consulta al catálogo: el servidor no devuelve más de cien
 * por página (`TAMANO_MAXIMO_DE_PAGINA` en `ProyectoController`).
 */
const TOPE_DE_CONSULTA = 100;

const META_KPI: { icono: NombreIcono; tono: TonoKpi }[] = [
  { icono: 'proyectos', tono: 'azul' },
  { icono: 'reloj', tono: 'ambar' },
  { icono: 'check', tono: 'verde' },
  { icono: 'usuarios', tono: 'violeta' },
];

const ICONO_ACTIVIDAD: Record<TipoActividad, NombreIcono> = {
  envio: 'documento',
  aprobacion: 'check',
  devolucion: 'recargar',
  rechazo: 'alerta',
  publicacion: 'repositorio',
  usuario: 'usuarios',
  documento: 'documento',
};

/**
 * Dashboard del administrador: barra de filtros global, banda de indicadores,
 * flujo de estados, envíos por mes, bandeja de validación (el trabajo del día,
 * UC-03), proyectos recientes y actividad.
 *
 * <p><strong>El alcance de los filtros es toda la pantalla</strong> desde D2.
 * Antes la leyenda del flujo era un filtro que recortaba solo la tabla de
 * recientes; ahora los ejes viven arriba y lo de abajo reacciona entero.
 *
 * <p><strong>Cómo, si el resumen no se puede filtrar.</strong>
 * `GET /dashboard/resumen` no acepta un solo parámetro, así que con un recorte
 * puesto las cifras se rehacen en el cliente a partir de **una** consulta al
 * catálogo, que es lo que el servidor sí sabe recortar. Sin recorte no se pide
 * nada extra y la pantalla es exactamente la de antes, con las cifras agregadas
 * por el servidor.
 *
 * <p><strong>Qué queda fuera del recorte, y se dice en pantalla.</strong> Los
 * usuarios registrados y la actividad reciente. Ninguna de las dos es una cifra
 * de proyectos —la actividad incluye altas de cuenta— y no hay recorte de
 * taxonomía que las toque.
 */
@Component({
  selector: 'app-panel-admin',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    DatePipe,
    RouterLink,
    Avatar,
    MiniaturaProyecto,
    KpiCard,
    EstadoBadge,
    EstadoError,
    EstadoVacio,
    FiltrosDelPanel,
    GraficoBarras,
    Icono,
    ProyectoAutoria,
    Skeleton,
  ],
  templateUrl: './panel-admin.html',
  styleUrl: './panel-admin.scss',
})
export class PanelAdmin {
  private readonly servicio = inject(DashboardService);
  private readonly proyectos = inject(ProyectosService);
  private readonly validacion = inject(ValidacionService);
  private readonly exportacion = inject(ExportacionService);
  private readonly sesion = inject(SesionService);

  protected readonly hoy = new Date();
  /** Solo el primer nombre: el saludo es conversacional, no un identificador. */
  protected readonly nombreUsuario = computed(
    () => this.sesion.usuario()?.nombre.split(' ')[0] ?? '',
  );
  protected readonly estado = signal<EstadoCarga>('cargando');
  protected readonly datos = signal<ResumenDashboard | null>(null);
  protected readonly mensajeError = signal('');
  protected readonly exportando = signal(false);
  protected readonly mensajeExportacion = signal('');
  protected readonly exportacionFallida = signal(false);

  // ----- El recorte ----------------------------------------------------------

  /** Selección múltiple de estados; se suman con O. Vacía es «todos». */
  protected readonly estadosElegidos = signal<readonly EstadoProyecto[]>([]);
  protected readonly categoriaElegida = signal<string | null>(null);

  protected readonly hayRecorte = computed(
    () => this.estadosElegidos().length > 0 || this.categoriaElegida() !== null,
  );

  /**
   * Las filas del catálogo con el recorte puesto **menos el eje de estado**.
   *
   * <p>El estado se aplica aquí y no en la consulta a propósito: es lo que
   * permite que cada chip diga cuántos proyectos hay en su estado *dentro de lo
   * que se está mirando*. Mandándolo al servidor, elegir «Enviado» dejaría los
   * otros siete chips a cero y no habría forma de saber a dónde saltar.
   */
  private readonly filasDelRecorte = signal<readonly ProyectoDeCatalogo[]>([]);
  protected readonly totalSinEstado = signal(0);
  private readonly colaCompleta = signal<FilaBandeja[]>([]);

  protected readonly filasVisibles = computed(() => {
    const estados = this.estadosElegidos();
    return estados.length
      ? this.filasDelRecorte().filter((fila) => estados.includes(fila.estado))
      : this.filasDelRecorte();
  });

  /**
   * Si el reparto está hecho sobre todo lo que cumple el recorte o solo sobre lo
   * que cupo en una consulta. Cuando no, la pantalla lo dice: un reparto que no
   * dice de cuántos habla es una forma elegante de mentir.
   */
  protected readonly repartoCompleto = computed(
    () => this.filasDelRecorte().length >= this.totalSinEstado(),
  );

  protected readonly medidos = computed(() => this.filasDelRecorte().length);

  /** Nombre de categoría → clave, que es lo que da el color a cada barra. */
  private readonly clavePorNombre = computed(
    () => new Map((this.datos()?.porCategoria ?? []).map((fila) => [fila.etiqueta, fila.clave])),
  );

  private readonly recortado = computed(() =>
    resumenDeFilas(
      this.filasVisibles(),
      this.estadosElegidos().length ? this.filasVisibles().length : this.totalSinEstado(),
      this.clavePorNombre(),
      this.hoy,
    ),
  );

  // ----- Lo que pinta la pantalla -------------------------------------------

  /**
   * El flujo: los ocho estados **con el recorte puesto menos el eje de estado**,
   * y los no elegidos atenuados.
   *
   * <p>Es el mismo criterio que los chips, y por el mismo motivo. Pintar aquí el
   * resultado ya filtrado por estado dejaría la barra con un solo segmento al
   * 100 %: cierto y sin ninguna utilidad, porque lo que se viene a leer a esta
   * tarjeta es el recorrido completo. Atenuar en vez de esconder es lo que ya
   * hacía antes de subir los chips, y se conserva: dice a la vez cuánto hay en
   * cada sitio y cuál se está mirando.
   */
  protected readonly porEstado = computed(() => {
    const cuenta = this.conteoPorEstado();
    const elegidos = this.estadosElegidos();
    return ESTADOS_DEL_FLUJO.map((clave) => ({
      clave,
      etiqueta: ETIQUETA_ESTADO[clave],
      valor: cuenta.get(clave) ?? 0,
      atenuado: elegidos.length > 0 && !elegidos.includes(clave),
    }));
  });

  protected readonly porCategoria = computed(() =>
    this.hayRecorte() ? this.recortado().porCategoria : (this.datos()?.porCategoria ?? []),
  );

  protected readonly enviosPorMes = computed(() =>
    this.hayRecorte() ? this.recortado().enviosPorMes : (this.datos()?.enviosPorMes ?? []),
  );

  /**
   * El conteo que lee cada chip: el recorte **sin el eje de estado**.
   *
   * <p>Sin categoría puesta sale del resumen del servidor, que es exacto y no
   * cuesta una consulta; con categoría, de las filas traídas.
   */
  protected readonly conteoPorEstado = computed(() => {
    if (this.categoriaElegida() === null) {
      return new Map((this.datos()?.porEstado ?? []).map((fila) => [fila.clave, fila.valor]));
    }
    const cuenta = new Map<string, number>();
    for (const fila of this.filasDelRecorte()) {
      cuenta.set(fila.estado, (cuenta.get(fila.estado) ?? 0) + 1);
    }
    return cuenta;
  });

  protected readonly totalProyectos = computed(() =>
    this.porEstado().reduce((suma, conteo) => suma + conteo.valor, 0),
  );

  protected readonly totalEnvios = computed(() =>
    this.enviosPorMes().reduce((suma, punto) => suma + punto.valor, 0),
  );

  protected readonly maxCategoria = computed(() =>
    Math.max(...this.porCategoria().map((categoria) => categoria.valor), 1),
  );

  protected readonly proyectosVisibles = computed(() =>
    this.hayRecorte()
      ? this.recortado().recientes
      : (this.datos()?.proyectosRecientes ?? []).slice(0, MAXIMO_PROYECTOS_PANEL),
  );

  protected readonly hayRecientes = computed(
    () => (this.hayRecorte() ? this.medidos() : (this.datos()?.proyectosRecientes.length ?? 0)) > 0,
  );

  /**
   * La cola pendiente, del endpoint propio de la bandeja.
   *
   * <p>Antes se derivaba filtrando los diez proyectos más recientes, y bastaba
   * con que ninguno de esos diez estuviera pendiente para que la insignia dijera
   * «9» y la lista dijera «al día». Ahora insignia y lista salen del mismo dato.
   *
   * <p>El recorte de categoría lo aplica el servidor —la bandeja tiene su propio
   * parámetro— y el de estado se aplica aquí, sobre filas que ya traen el suyo:
   * es exacto, no una muestra.
   */
  protected readonly colaPendiente = computed(() => {
    const estados = this.estadosElegidos();
    return estados.length
      ? this.colaCompleta().filter((fila) => estados.includes(fila.estado as EstadoProyecto))
      : this.colaCompleta();
  });

  protected readonly pendientes = computed(() => this.colaPendiente().length);

  /**
   * La actividad no depende del recorte: incluye altas de cuenta, que no son
   * proyectos y no tienen ni categoría ni estado.
   */
  protected readonly actividadVisible = computed(() =>
    (this.datos()?.actividadReciente ?? []).slice(0, MAXIMO_ACTIVIDAD_PANEL),
  );

  /** Solo las primeras: el panel resume, la bandeja despacha. */
  protected readonly bandeja = computed(() => this.colaPendiente().slice(0, 4));

  /**
   * La banda de indicadores. Los tres primeros son de proyectos y se rehacen con
   * el recorte; el cuarto son usuarios registrados y **no es una cifra de
   * proyectos**, así que se queda global y lo dice.
   */
  protected readonly indicadores = computed(() => {
    const globales = this.datos()?.indicadores ?? [];
    const recortado = this.hayRecorte();
    const propios = recortado
      ? [...this.recortado().indicadores, ...globales.slice(3)]
      : globales;

    return propios.map((kpi, indice) => ({
      ...kpi,
      // La nota es el único sitio de la tarjeta donde cabe decirlo, y decirlo es
      // obligatorio: una cifra global en una banda recortada se lee como
      // recortada, y nadie sospecha de un número que no da error.
      nota: recortado && indice >= 3 ? `${kpi.nota} · no depende del recorte` : kpi.nota,
      icono: META_KPI[indice]?.icono ?? 'panel',
      tono: META_KPI[indice]?.tono ?? 'azul',
    }));
  });

  protected readonly saludo = computed(() => {
    const hora = this.hoy.getHours();
    if (hora < 12) return 'Buenos días';
    return hora < 19 ? 'Buenas tardes' : 'Buenas noches';
  });

  constructor() {
    void this.cargar();

    // Cambiar el recorte relanza las consultas que sí se pueden recortar. Son
    // dos —catálogo y bandeja—, no una por bloque de la pantalla.
    effect(() => {
      this.estadosElegidos();
      this.categoriaElegida();
      void this.cargarElRecorte();
    });
  }

  protected limpiarFiltros(): void {
    this.estadosElegidos.set([]);
    this.categoriaElegida.set(null);
  }

  protected async exportarCsv(): Promise<void> {
    if (this.exportando()) {
      return;
    }
    this.exportando.set(true);
    this.mensajeExportacion.set('');
    this.exportacionFallida.set(false);
    try {
      await this.exportacion.descargar();
      this.mensajeExportacion.set('CSV descargado.');
    } catch (error) {
      this.exportacionFallida.set(true);
      this.mensajeExportacion.set(mensajeDeError(error));
    } finally {
      this.exportando.set(false);
    }
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    try {
      this.datos.set(await this.servicio.obtenerResumen());
      this.estado.set('ok');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  /**
   * Las dos consultas que aceptan recorte. Sin recorte, la del catálogo no se
   * lanza: la pantalla se pinta con las cifras que el servidor ya agregó, que
   * son exactas y gratis.
   */
  private async cargarElRecorte(): Promise<void> {
    const categoriaId = this.categoriaElegida();

    const [catalogo, cola] = await Promise.allSettled([
      this.hayRecorte()
        ? this.proyectos.catalogo({ categoriaId }, 0, TOPE_DE_CONSULTA)
        : Promise.resolve(null),
      this.validacion.bandeja(categoriaId ? { categoriaId } : {}),
    ]);

    if (catalogo.status === 'fulfilled') {
      this.filasDelRecorte.set(catalogo.value?.content ?? []);
      this.totalSinEstado.set(catalogo.value?.page.totalElements ?? 0);
    }
    if (cola.status === 'fulfilled') {
      this.colaCompleta.set(cola.value);
    }
  }

  /**
   * «Estudiante · Barranquilla», con lo que haya.
   *
   * <p>Se compone aquí y no en la plantilla porque, faltando una de las dos
   * partes, el punto de en medio quedaría suelto delante o detrás de la nada. Y
   * pueden faltar: con un recorte puesto, estas fichas salen del catálogo, que
   * devuelve nulos a propósito.
   */
  protected procedencia(proyecto: {
    readonly autor?: { readonly tipoAutor?: string | null } | null;
    readonly ubicacion?: { readonly municipio?: string | null } | null;
  }): string {
    const tipo = proyecto.autor?.tipoAutor;
    return [
      tipo ? (tipo === 'profesor' ? 'Profesor' : 'Estudiante') : null,
      proyecto.ubicacion?.municipio ?? null,
    ]
      .filter(Boolean)
      .join(' · ');
  }

  protected porcentaje(valor: number, max: number): number {
    return max > 0 ? Math.round((valor / max) * 100) : 0;
  }

  protected iconoActividad(tipo: TipoActividad): NombreIcono {
    return ICONO_ACTIVIDAD[tipo];
  }

  /**
   * Tiempo relativo compacto para la bandeja y la actividad. La cuenta se fue a
   * `shared/formato` al necesitarla también la bandeja de borradores; aquí queda
   * el enganche con la referencia de la pantalla, que se fija una vez para que
   * dos filas de la misma lista no midan desde instantes distintos.
   */
  protected hace(fechaIso: string): string {
    return tiempoRelativo(fechaIso, this.hoy);
  }
}
