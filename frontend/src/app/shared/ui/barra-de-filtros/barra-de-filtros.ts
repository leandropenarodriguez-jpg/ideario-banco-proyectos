import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, map } from 'rxjs';

import { CatalogosService, OpcionCatalogo } from '../../../core/data/catalogos.service';
import { FiltroDeCatalogo } from '../../../core/data/proyectos.service';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { RegionTerritorial, TerritorioService } from '../../../core/data/territorio.service';
import { UniversidadTaxonomia } from '../../../core/models/modelos';
import { ClaveDeRango, RANGOS_DE_CARGA, instanteDesde } from './rango-de-carga';
import { ArbolDeFiltro, NodoDeFiltro } from '../arbol-de-filtro/arbol-de-filtro';
import { FiltroDesplegable } from '../filtro-desplegable/filtro-desplegable';
import { Icono } from '../icono/icono';

/** Cuál de los cuatro paneles está desplegado. Solo uno a la vez. */
type FiltroAbierto = 'zona' | 'entidad' | 'categoria' | 'periodo';

/**
 * Lo que espera el usuario mientras escribe antes de que salga la consulta.
 *
 * <p>Sin espera, teclear «Santa Marta» son once peticiones de las que diez
 * llegan tarde y con resultados que ya no valen; con demasiada, el catálogo va
 * detrás de los dedos. Doscientos cincuenta milisegundos es el hueco entre dos
 * pulsaciones de alguien que escribe seguido, así que la consulta sale cuando
 * la persona hace la primera pausa.
 */
const ESPERA_DEL_BUSCADOR = 250;

/**
 * Si el recorte recorta algo. Se calcula sobre el recorte y no preguntándole a
 * la barra por su estado interno: así la pantalla puede distinguir «no hay
 * resultados con estos filtros» de «todavía no hay nada» sin atarse a cómo
 * guarde la barra sus señales por dentro.
 *
 * <p>`estados` no cuenta: no lo elige quien mira, lo fija la pantalla, y una
 * lista vacía con el recorte de estados puesto sigue siendo «no hay nada».
 */
export function hayRecorte(filtro: FiltroDeCatalogo): boolean {
  const { estados: _, ...recortes } = filtro;
  return Object.values(recortes).some((valor) => valor !== null && valor !== undefined && valor !== '');
}

/**
 * La barra de búsqueda y filtros de un catálogo de proyectos.
 *
 * <p>Sale de `/admin/proyectos`, donde nació, porque la bandeja del autor usa
 * **exactamente la misma** y copiarla habría dejado dos versiones que divergen:
 * la primera corrección de una se olvida en la otra y a los quince días son dos
 * barras distintas. Aquí viven el marcado, el estado de los seis recortes, los
 * tres árboles y la espera del buscador; la pantalla que la usa solo recibe el
 * recorte ya armado y decide qué consulta lanzar con él.
 *
 * <p><strong>El orden de los filtros no es arbitrario.</strong> Primero el
 * buscador, porque quien ya sabe lo que busca no debería tener que filtrar. Y
 * después los recortes, del que más divide al que menos:
 *
 * <ol>
 *   <li><em>Zona</em> — dónde se aplica. Es el eje sobre el que está construida
 *       la plataforma entera: un banco de proyectos del Caribe.
 *   <li><em>Entidad</em> — de dónde sale. El segundo eje estructural.
 *   <li><em>Categoría</em> — de qué trata. Es temática, no estructural: no
 *       divide el catálogo, lo tiñe.
 *   <li><em>Periodo</em> — cuándo. Afina un resultado que ya se tiene; casi
 *       nadie empieza a explorar por el año.
 * </ol>
 *
 * <p><strong>Zona y entidad no son lo mismo</strong> y por eso son dos filtros.
 * Un proyecto de la Universidad del Magdalena puede aplicarse en La Guajira: la
 * zona responde «dónde se hace» y la entidad «de quién sale». Meterlos en un
 * solo control obligaría a elegir cuál de las dos preguntas se puede hacer.
 *
 * <p>Los controles propios de cada pantalla —el conmutador de cara del
 * administrador, el de bandeja del autor— entran **proyectados** al final de la
 * fila. La barra no sabe cuáles son ni tiene por qué: son decisiones de la
 * pantalla, no del filtro.
 */
@Component({
  selector: 'app-barra-de-filtros',
  standalone: true,
  imports: [FormsModule, ArbolDeFiltro, FiltroDesplegable, Icono],
  templateUrl: './barra-de-filtros.html',
  styleUrl: './barra-de-filtros.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BarraDeFiltros {
  private readonly catalogos = inject(CatalogosService);
  private readonly territorio = inject(TerritorioService);
  private readonly taxonomia = inject(TaxonomiaService);
  private readonly ruta = inject(ActivatedRoute);

  /**
   * Los años que se ofrecen. Los pone la pantalla y no esta barra.
   *
   * <p>Derivarlos aquí del resultado visible sería circular: al filtrar por 2025
   * la lista se quedaría con un año y no habría forma de volver a 2026 desde el
   * propio desplegable. Quien conoce el catálogo completo es la pantalla, que
   * los siembra en su primera carga sin recortar.
   */
  readonly anos = input<readonly number[]>([]);

  /**
   * Con `false`, la barra enseña las fichas pero no el buscador.
   *
   * <p>Existe porque una pantalla puede tener su propio buscador arriba y dos
   * campos de búsqueda en la misma vista obligan a adivinar cuál manda.
   */
  readonly conBuscador = input(true);

  /** El recorte ya armado, listo para la consulta. Sale con la espera aplicada. */
  readonly cambiado = output<FiltroDeCatalogo>();

  // ----- Datos de los filtros ------------------------------------------------

  private readonly categorias = signal<OpcionCatalogo[]>([]);
  private readonly regiones = signal<RegionTerritorial[]>([]);
  private readonly entidades = signal<UniversidadTaxonomia[]>([]);

  // ----- Estado de los filtros ----------------------------------------------

  /** Ruta elegida, de la raíz al nivel más fino. Vacía es «sin recorte». */
  protected readonly zona = signal<readonly NodoDeFiltro[]>([]);
  protected readonly origen = signal<readonly NodoDeFiltro[]>([]);
  protected readonly categoriaId = signal('');
  protected readonly ano = signal('');
  protected readonly rango = signal<ClaveDeRango>('siempre');
  protected readonly texto = signal('');

  protected readonly desplegado = signal<FiltroAbierto | null>(null);

  private readonly tecleado = new Subject<string>();

  // ----- Árboles de los filtros ---------------------------------------------

  /**
   * El territorio en los tres niveles que ya conoce el sistema. Las regiones
   * cerradas se enseñan apagadas y con el motivo: que aparezcan dice que la
   * plataforma las contempla, y que no se puedan pulsar dice que aún no operan.
   */
  protected readonly arbolDeZona = computed<NodoDeFiltro[]>(() =>
    this.regiones().map((region) => ({
      id: String(region.id),
      nombre: region.nombre,
      habilitado: region.habilitada,
      detalle: region.habilitada ? null : 'Todavía no opera',
      hijos: region.departamentos.map((departamento) => ({
        id: String(departamento.id),
        nombre: departamento.nombre,
        hijos: departamento.municipios.map((municipio) => ({
          id: String(municipio.id),
          nombre: municipio.nombre,
        })),
      })),
    })),
  );

  /**
   * La taxonomía académica completa: entidad, facultad, asignatura y grupo.
   *
   * <p>Se rotula «Entidad» y no «Universidad» aunque hoy la tabla se llame
   * `universities` y hoy solo haya universidades. El filtro pregunta de qué
   * institución sale el proyecto, y eso puede acabar siendo un centro de
   * investigación o una secretaría.
   */
  protected readonly arbolDeEntidades = computed<NodoDeFiltro[]>(() =>
    this.entidades().map((entidad) => ({
      id: String(entidad.id),
      nombre: entidad.nombre,
      detalle: entidad.sigla,
      hijos: entidad.facultades.map((facultad) => ({
        id: String(facultad.id),
        nombre: facultad.nombre,
        hijos: facultad.asignaturas.map((asignatura) => ({
          id: String(asignatura.id),
          nombre: asignatura.nombre,
          hijos: asignatura.grupos.map((grupo) => ({
            id: String(grupo.id),
            nombre: grupo.nombre,
            detalle: grupo.periodo,
          })),
        })),
      })),
    })),
  );

  /** Categorías y periodos son listas planas, pero se recorren con el mismo control. */
  protected readonly listaDeCategorias = computed<NodoDeFiltro[]>(() =>
    this.categorias().map((categoria) => ({ id: categoria.id, nombre: categoria.nombre })),
  );

  protected readonly listaDeAnos = computed<NodoDeFiltro[]>(() =>
    this.anos().map((valor) => ({ id: String(valor), nombre: String(valor) })),
  );

  protected readonly listaDeRangos: readonly NodoDeFiltro[] = RANGOS_DE_CARGA.filter(
    (opcion) => opcion.clave !== 'siempre',
  ).map((opcion) => ({ id: opcion.clave, nombre: opcion.etiqueta }));

  // ----- Lo que se lee en cada ficha ----------------------------------------

  protected readonly rutaDeZona = computed(() => this.zona().map((nodo) => nodo.id));
  protected readonly rutaDeOrigen = computed(() => this.origen().map((nodo) => nodo.id));

  protected readonly resumenDeZona = computed(
    () => this.zona().at(-1)?.nombre ?? 'Todo el territorio',
  );

  protected readonly resumenDeEntidad = computed(
    () => this.origen().at(-1)?.nombre ?? 'Todas las entidades',
  );

  protected readonly resumenDeCategoria = computed(
    () =>
      this.categorias().find((categoria) => categoria.id === this.categoriaId())?.nombre ?? 'Todas',
  );

  /**
   * Año y fecha de carga comparten ficha porque son la misma pregunta —cuándo—
   * hecha de dos maneras. Separados serían dos fichas casi idénticas en la fila,
   * y la diferencia entre «Año» y «Fecha» no se entiende hasta abrirlas.
   */
  protected readonly resumenDePeriodo = computed(() => {
    const partes = [
      this.ano() || null,
      RANGOS_DE_CARGA.find((opcion) => opcion.clave === this.rango() && opcion.clave !== 'siempre')
        ?.etiqueta ?? null,
    ].filter(Boolean);
    return partes.length ? partes.join(' · ') : 'Cualquiera';
  });

  protected readonly hayPeriodo = computed(() => this.ano() !== '' || this.rango() !== 'siempre');

  readonly hayFiltros = computed(
    () =>
      this.texto().trim() !== '' ||
      this.zona().length > 0 ||
      this.origen().length > 0 ||
      this.categoriaId() !== '' ||
      this.hayPeriodo(),
  );

  constructor() {
    this.tecleado
      .pipe(debounceTime(ESPERA_DEL_BUSCADOR), distinctUntilChanged(), takeUntilDestroyed())
      .subscribe(() => this.emitir());

    // El buscador de la cabecera no filtra donde está: navega a la pantalla del
    // catálogo con `?texto=`. La barra lo recoge para que lo buscado aparezca
    // escrito en su campo —si no, el catálogo saldría recortado por un texto que
    // no se ve en ninguna parte y no habría forma de quitarlo—.
    this.texto.set(this.ruta.snapshot.queryParamMap.get('texto')?.trim() ?? '');

    // Y se sigue escuchando porque, estando ya en la pantalla, buscar otra vez
    // desde la cabecera solo cambia el parámetro: el componente no se reconstruye
    // y la segunda búsqueda no haría nada. La primera emisión llega con lo que ya
    // se sembró arriba, así que la guarda evita una consulta repetida.
    this.ruta.queryParamMap
      .pipe(
        map((parametros) => parametros.get('texto')?.trim() ?? ''),
        distinctUntilChanged(),
        takeUntilDestroyed(),
      )
      .subscribe((texto) => {
        if (texto !== this.texto()) {
          this.texto.set(texto);
          this.emitir();
        }
      });

    void this.cargarCatalogos();
  }

  /**
   * El recorte tal como está ahora mismo, sin esperar a que cambie nada.
   *
   * <p>Lo usa la pantalla en su primera carga: la barra no emite sola al
   * arrancar porque quien decide cuándo se lanza la primera consulta —y con qué
   * estados— es la pantalla, no el filtro.
   */
  recorte(): FiltroDeCatalogo {
    const zona = this.zona();
    const origen = this.origen();
    return {
      texto: this.texto().trim() || null,
      categoriaId: this.categoriaId() || null,
      ano: this.ano() ? Number(this.ano()) : null,
      cargadoDesde: instanteDesde(this.rango()),
      regionId: zona[0]?.id ?? null,
      departamentoId: zona[1]?.id ?? null,
      municipioId: zona[2]?.id ?? null,
      entidadId: origen[0]?.id ?? null,
      facultadId: origen[1]?.id ?? null,
      asignaturaId: origen[2]?.id ?? null,
      grupoId: origen[3]?.id ?? null,
    };
  }

  // ----- Filtros -------------------------------------------------------------

  protected alternar(filtro: FiltroAbierto): void {
    this.desplegado.update((abierto) => (abierto === filtro ? null : filtro));
  }

  protected cerrarPaneles(): void {
    this.desplegado.set(null);
  }

  protected escribir(valor: string): void {
    this.texto.set(valor);
    this.tecleado.next(valor.trim());
  }

  protected limpiarTexto(): void {
    this.texto.set('');
    this.tecleado.next('');
  }

  protected fijarZona(ruta: readonly NodoDeFiltro[]): void {
    this.zona.set(ruta);
    this.emitir();
  }

  protected fijarOrigen(ruta: readonly NodoDeFiltro[]): void {
    this.origen.set(ruta);
    this.emitir();
  }

  protected fijarCategoria(ruta: readonly NodoDeFiltro[]): void {
    this.categoriaId.set(ruta.at(-1)?.id ?? '');
    // La categoría es un solo nivel: elegida, el panel ya no tiene nada más que
    // ofrecer y dejarlo abierto solo tapa el catálogo que se acaba de filtrar.
    this.cerrarPaneles();
    this.emitir();
  }

  protected fijarAno(ruta: readonly NodoDeFiltro[]): void {
    this.ano.set(ruta.at(-1)?.id ?? '');
    this.emitir();
  }

  protected fijarRango(ruta: readonly NodoDeFiltro[]): void {
    this.rango.set((ruta.at(-1)?.id as ClaveDeRango) ?? 'siempre');
    this.emitir();
  }

  protected quitarFiltros(): void {
    this.texto.set('');
    this.zona.set([]);
    this.origen.set([]);
    this.categoriaId.set('');
    this.ano.set('');
    this.rango.set('siempre');
    this.cerrarPaneles();
    this.emitir();
  }

  private emitir(): void {
    this.cambiado.emit(this.recorte());
  }

  /**
   * Los tres catálogos se piden a la vez y por separado: que falle la taxonomía
   * no puede dejar sin territorio al filtro de zona. Con `all` bastaría un fallo
   * para quedarse sin ninguno de los tres.
   */
  private async cargarCatalogos(): Promise<void> {
    const [categorias, regiones, arbol] = await Promise.allSettled([
      this.catalogos.categorias(),
      this.territorio.regiones(),
      this.taxonomia.obtenerArbol(false),
    ]);
    if (categorias.status === 'fulfilled') {
      this.categorias.set(categorias.value);
    }
    if (regiones.status === 'fulfilled') {
      this.regiones.set(regiones.value);
    }
    if (arbol.status === 'fulfilled') {
      this.entidades.set(arbol.value.universidades);
    }
  }
}
