import { ChangeDetectionStrategy, Component, computed, inject, input, model, signal } from '@angular/core';

import { CatalogosService, OpcionCatalogo } from '../../../core/data/catalogos.service';
import { ESTADOS_DEL_FLUJO, ETIQUETA_ESTADO, EstadoProyecto } from '../../../core/models/modelos';
import { ArbolDeFiltro, NodoDeFiltro } from '../../../shared/ui/arbol-de-filtro/arbol-de-filtro';
import { FiltroDesplegable } from '../../../shared/ui/filtro-desplegable/filtro-desplegable';
import { Icono } from '../../../shared/ui/icono/icono';

/** Cuál de los dos paneles está desplegado. Solo uno a la vez. */
type FiltroAbierto = 'tipo' | 'categoria';

/**
 * Por qué el eje de tipo se enseña apagado. Va a pantalla, no solo al código.
 *
 * <p>El tipo de proyecto **existe** —`project_type_id` está en la tabla y se
 * captura al crear la ficha—, pero ninguna consulta de listado con sesión lo
 * acepta: `GET /proyectos` no tiene el parámetro y sus filas tampoco traen el
 * dato, así que no hay forma de recortarlo ni en el servidor ni aquí. Lo único
 * que lo filtra es el repositorio público, y ese solo enseña lo publicado.
 *
 * <p>Se deja declarado y apagado en vez de quitarlo porque el eje es una
 * decisión tomada, y una barra que dice «Estado · Categoría» haría creer que el
 * tipo no se puede preguntar. Apagado y con el motivo delante, dice la verdad:
 * se puede preguntar, todavía no se puede responder.
 */
const MOTIVO_DEL_TIPO = 'El servidor todavía no filtra por tipo';

/**
 * La única barra de filtros del panel de control.
 *
 * <p><strong>Antes había dos mecanismos y ahora hay uno.</strong> La leyenda del
 * flujo era un filtro —chips con `aria-pressed`— que recortaba **solo** la tabla
 * de recientes, y hacía falta filtrar además por tipo y por categoría, que tenía
 * que recortarlo **todo**. Juntos en el mismo sitio, la proximidad los habría
 * leído como del mismo alcance; y cuando alguien descubre que no lo son, ya ha
 * leído mal alguna cifra. Ese fallo no da error: da un número creíble y
 * equivocado.
 *
 * <p>Así que sube todo aquí, arriba y a la vista, y el alcance pasa a ser
 * global. La leyenda del flujo vuelve a ser leyenda. Un solo sitio para filtrar
 * es un solo modelo mental, y la proximidad juega a favor: controles arriba,
 * contenido debajo.
 *
 * <p><strong>Estado sigue siendo chips y no un desplegable.</strong> Es lo que
 * ya estaba resuelto —selección múltiple con O, `role="group"`, `aria-pressed`,
 * el recuento de cada estado— y meterlo en un panel lo habría perdido por el
 * camino. Tipo y categoría sí van en panel: son listas que administra alguien y
 * pueden crecer, y once fichas más en la fila la convertirían en un muro.
 *
 * <p><strong>Los dos ejes de taxonomía van por separado.</strong> Son
 * ortogonales —un proyecto de innovación puede ser agropecuario— y fundirlos en
 * un desplegable único inventaría combinaciones que no existen.
 */
@Component({
  selector: 'app-filtros-del-panel',
  standalone: true,
  imports: [ArbolDeFiltro, FiltroDesplegable, Icono],
  templateUrl: './filtros-del-panel.html',
  styleUrl: './filtros-del-panel.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FiltrosDelPanel {
  private readonly catalogos = inject(CatalogosService);

  /** Selección múltiple de estados. Vacía es «todos». */
  readonly estados = model<readonly EstadoProyecto[]>([]);
  readonly categoriaId = model<string | null>(null);

  /**
   * Cuántos proyectos hay en cada estado **dentro del resto del recorte**.
   *
   * <p>No es el conteo global ni el del resultado ya filtrado por estado: lo
   * segundo sería circular —elegir «Enviado» dejaría los otros siete chips a
   * cero y no habría forma de saber a dónde saltar— y lo primero mentiría en
   * cuanto hubiera una categoría puesta. Es «de lo que estás mirando, cuántos
   * están en cada estado», que es la pregunta que responde un chip.
   */
  readonly conteoPorEstado = input<ReadonlyMap<string, number>>(new Map());

  /** Que la pantalla siga cargando: los chips no deben parpadear a cero. */
  readonly cargando = input(false);

  protected readonly motivoDelTipo = MOTIVO_DEL_TIPO;

  private readonly categorias = signal<OpcionCatalogo[]>([]);
  private readonly tipos = signal<OpcionCatalogo[]>([]);

  protected readonly desplegado = signal<FiltroAbierto | null>(null);

  protected readonly chips = computed(() =>
    ESTADOS_DEL_FLUJO.map((clave) => ({
      clave,
      etiqueta: ETIQUETA_ESTADO[clave],
      valor: this.conteoPorEstado().get(clave) ?? 0,
      elegido: this.estados().includes(clave),
    })),
  );

  protected readonly listaDeCategorias = computed<NodoDeFiltro[]>(() =>
    this.categorias().map((categoria) => ({ id: categoria.id, nombre: categoria.nombre })),
  );

  /**
   * Los tipos se cargan aunque no se puedan aplicar: son la taxonomía real que
   * administra alguien, y enseñar una lista inventada dentro de un control
   * apagado sería dos mentiras en vez de una.
   */
  protected readonly listaDeTipos = computed<NodoDeFiltro[]>(() =>
    this.tipos().map((tipo) => ({
      id: tipo.id,
      nombre: tipo.nombre,
      habilitado: false,
      detalle: 'Todavía no se puede filtrar',
    })),
  );

  protected readonly rutaDeCategoria = computed(() => {
    const elegida = this.categoriaId();
    return elegida ? [elegida] : [];
  });

  protected readonly resumenDeCategoria = computed(
    () =>
      this.categorias().find((categoria) => categoria.id === this.categoriaId())?.nombre ?? 'Todas',
  );

  /** Cuántos ejes están puestos: es el número del rótulo «Limpiar». */
  readonly puestos = computed(
    () => (this.estados().length ? 1 : 0) + (this.categoriaId() ? 1 : 0),
  );

  /**
   * Lo aplicado, escrito. Está aquí y no solo en los controles porque un filtro
   * que solo se ve abriendo un desplegable es un filtro invisible, y un panel
   * que enseña doce proyectos de cuatrocientos sin decir por qué no confunde:
   * miente.
   */
  protected readonly aplicado = computed(() => {
    const partes: string[] = [];
    const estados = this.estados();
    if (estados.length) {
      partes.push(`Estado: ${estados.map((clave) => ETIQUETA_ESTADO[clave]).join(', ')}`);
    }
    if (this.categoriaId()) {
      partes.push(`Categoría: ${this.resumenDeCategoria()}`);
    }
    return partes;
  });

  constructor() {
    void this.cargarCatalogos();
  }

  protected alternar(filtro: FiltroAbierto): void {
    this.desplegado.update((abierto) => (abierto === filtro ? null : filtro));
  }

  protected cerrarPaneles(): void {
    this.desplegado.set(null);
  }

  protected alternarEstado(clave: EstadoProyecto): void {
    this.estados.update((actuales) =>
      actuales.includes(clave)
        ? actuales.filter((estado) => estado !== clave)
        : // Se reordena por el flujo y no por el orden en que se pulsó: es lo
          // que se lee en «Estado: Enviado, Aprobado», y ahí el orden del
          // recorrido es información y el de los clics no.
          ESTADOS_DEL_FLUJO.filter((estado) => estado === clave || actuales.includes(estado)),
    );
  }

  protected fijarCategoria(ruta: readonly NodoDeFiltro[]): void {
    this.categoriaId.set(ruta.at(-1)?.id ?? null);
    // Un solo nivel: elegida, el panel ya no tiene nada más que ofrecer y
    // dejarlo abierto solo tapa lo que se acaba de filtrar.
    this.cerrarPaneles();
  }

  /** Quitar es tan fácil como poner: un botón, y deja la pantalla sin recortes. */
  limpiar(): void {
    this.estados.set([]);
    this.categoriaId.set(null);
    this.cerrarPaneles();
  }

  private async cargarCatalogos(): Promise<void> {
    const [categorias, tipos] = await Promise.allSettled([
      this.catalogos.categorias(),
      this.catalogos.tiposDeProyecto(),
    ]);
    if (categorias.status === 'fulfilled') {
      this.categorias.set(categorias.value);
    }
    if (tipos.status === 'fulfilled') {
      this.tipos.set(tipos.value);
    }
  }
}
