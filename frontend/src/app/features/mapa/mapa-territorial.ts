import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  HostListener,
  afterNextRender,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { NgxMapLibreGLModule } from '@maplibre/ngx-maplibre-gl';
import type { Feature, FeatureCollection, Point } from 'geojson';
import type {
  FillLayerSpecification,
  ErrorEvent as MapLibreErrorEvent,
  FilterSpecification,
  GeoJSONSource,
  LineLayerSpecification,
  Map as MapLibreMap,
  MapLayerMouseEvent,
  SymbolLayerSpecification,
} from 'maplibre-gl';
import { Subject, catchError, firstValueFrom, forkJoin, map, of, switchMap, timer } from 'rxjs';

import { SesionService } from '../../core/auth/sesion.service';
import { mensajeDeError } from '../../core/data/api';
import { LimitesParaMapa, limitesParaMapa } from '../../core/data/encuadre-mapa';
import { MapaService, TipoFiltroMapa } from '../../core/data/mapa.service';
import { OdsService } from '../../core/data/ods.service';
import {
  LIMITES_CARIBE_POR_DEFECTO,
  estiloCartograficoRespaldo,
} from '../../core/mapa/estilo-cartografico';
import {
  IconografiaMapa,
  imagenDeGotaSegunSeleccion,
  saltoDeGotaSegunSeleccion,
} from '../../core/mapa/iconografia-mapa';
import {
  ConfiguracionMapa,
  DetalleProyectoMapa,
  ETIQUETA_ESTADO,
  EstadoProyecto,
  FiltroTerritorial,
  ConteoOdsAgregado,
  FilaIndicadorOds,
  LimitesTerritoriales,
  ObjetivoDesarrolloSostenible,
  OpcionFiltroMapa,
  PaginaApi,
  ProyectoEnMapa,
  RegionTerritorial,
  RepresentacionMapa,
  RespuestaAgregadosMapa,
  RespuestaCalorMapa,
  RespuestaDepartamentosMapa,
  RespuestaIndicadoresOds,
  RespuestaMunicipiosMapa,
} from '../../core/models/modelos';
import { CabeceraPublica } from '../publico/cabecera/cabecera-publica';
import { EstadoBadge } from '../../shared/ui/estado-badge/estado-badge';
import { FilaProyecto, ProyectoEnFila } from '../../shared/ui/fila-proyecto/fila-proyecto';
import { EstadoError } from '../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../shared/ui/estado-vacio/estado-vacio';
import { Icono, NombreIcono } from '../../shared/ui/icono/icono';
import { ProyectoAutoria } from '../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../shared/ui/skeleton/skeleton';
import { FichaOds } from './ods-zona/ficha-ods';
import { TiraOds } from './ods-zona/tira-ods';
import { BandejaSeleccion, ProyectoSeleccionado } from './seleccion/bandeja-seleccion';
import {
  CAPA_CALOR,
  CAPA_CALOR_BORDE,
  CAPA_DEPARTAMENTOS,
  CAPA_DEPARTAMENTOS_BORDE,
  CAPA_DEPARTAMENTOS_PULSABLE,
  CAPA_DEPARTAMENTO_ABIERTO,
  CAPA_GOTAS_DEPARTAMENTOS,
  CAPA_GOTAS_GRUPOS_MUNICIPALES,
  CAPA_GOTAS_HEXAGONALES,
  CAPA_GOTAS_PROYECTOS,
  CAPA_GOTAS_UBICACIONES,
  CAPA_PAIS_BORDE,
  CAPA_VELO_MUNDO,
  FUENTE_AGREGADOS,
  FUENTE_CALOR,
  FUENTE_DEPARTAMENTOS,
  FUENTE_LIMITES,
  FUENTE_PROYECTOS_DETALLE,
  TRAMOS_DE_CALOR,
  ZOOM_RELEVO_DEPARTAMENTAL,
  ZOOM_RELEVO_MUNICIPAL,
  TramoDeCalor,
  TramoDeEstado,
  coleccionDeAgregados,
  coleccionDeDepartamentos,
  coleccionDeHexagonos,
  desgloseDeEstados,
  encuadreDeRegion,
  encuadreDeRegiones,
  escalaDeCalor,
  pinturaDeBordeDepartamentos,
  pinturaDeBordeHexagonos,
  pinturaDeBordePais,
  pinturaDeDepartamentoAbierto,
  pinturaDeDepartamentoPulsable,
  pinturaDeDepartamentos,
  pinturaDeHexagonos,
  pinturaDelVelo,
  siguienteZoomHexagonal,
  veloFueraDelPais,
} from './capas-mapa';
import {
  agruparProyectosPorUbicacion,
  agregarProyectosSinDuplicados,
  tienePaginaSiguiente,
  proyectosConClave,
} from './mapa-territorial.logic';

type EstadoMapa = 'cargando' | 'datos' | 'error';
type EstadoPanel = 'quieto' | 'cargando' | 'datos' | 'error';
type EstadoCargaVisual = 'cargando' | 'datos' | 'error';

interface PropiedadesMunicipio {
  municipioId: string;
  proyectos: number;
  pesoCalor: number;
  representacion: RepresentacionMapa;
}

/**
 * `codigo` y `proyectoId` van vacíos cuando la gota reúne más de un proyecto:
 * ninguno es «el» de esa posición y abrir uno cualquiera sería elegir por el
 * usuario. El clic solo actúa cuando hay uno.
 */
interface PropiedadesProyectoDetalle {
  proyectoId: string;
  codigo: string;
  proyectos: number;
  /**
   * Qué grupo de proyectos representa la gota.
   *
   * <p>Viaja en las PROPIEDADES y no se deduce de la geometría porque MapLibre
   * tesela la fuente y **cuantiza las coordenadas**: la gota que se dibujó en
   * `11.528588` vuelve del clic como `11.528596`. Las propiedades pasan intactas.
   */
  clave: string;
}

interface ColoresMapa {
  transparente: string;
  punto: string;
  bajo: string;
  medio: string;
  alto: string;
  rampaCalor: string[];
  velo: string;
  territorio: string;
  filete: string;
  /** El azul más hondo: lo que el usuario ha elegido, en el mapa y en la lista. */
  eleccion: string;
  /** El proyecto abierto en el mapa. Ver el comentario donde se lee el token. */
  elegida: string;
  texto: string;
  papel: string;
  inactivo: string;
  flujo1: string;
  flujo2: string;
  atencion: string;
  exito1: string;
  exito2: string;
  falla: string;
  cerrado: string;
}

interface ConsultaProyectos {
  departamentoId: string;
  page: number;
  seleccion: number;
}

interface ConsultaDetalle {
  codigo: string;
  seleccion: number;
}

interface ConsultaResultados {
  filtro: FiltroTerritorial;
  seleccion: number;
}

interface ConsultaCalor {
  filtro: FiltroTerritorial;
  zoom: number;
}

interface EventoCargaEstiloMapa {
  target: MapLibreMap;
}

interface EventoFuenteMapa {
  target?: MapLibreMap;
  sourceId: string;
  isSourceLoaded: boolean;
  sourceDataType?: string;
  tile?: unknown;
}

const CENTRO_CARIBE: [number, number] = [-74.65, 10.35];
const INCLINACION_INICIAL = 45;
const MAXIMO_OPCIONES_POR_FILTRO = 2000;
/**
 * Cuántos proyectos de un departamento se traen de una vez.
 *
 * <p>Con más de este tope se dice cuántos faltan en la lista y se ofrece
 * traerlos. Los pines no dependen de esta paginación: salen de los agregados
 * territoriales y conservan siempre el conteo completo filtrado.
 */
const PROYECTOS_POR_PAGINA_DEL_DEPARTAMENTO = 500;
const PROYECTOS_POR_PAGINA_DE_RESULTADOS = 100;
const ZOOM_RELEVO_PROYECTOS = 8;
const TIEMPO_MAXIMO_CARGA_MAPA_MS = 8_000;
const MEDIA_VISTA_ESTRECHA = '(max-width: 700px)';
const CLAVE_MUNDO_COMPLETO = 'ideario.mapa.mundo-completo';
const ICONOS_ODS: readonly NombreIcono[] = [
  'ods-1',
  'ods-2',
  'ods-3',
  'ods-4',
  'ods-5',
  'ods-6',
  'ods-7',
  'ods-8',
  'ods-9',
  'ods-10',
  'ods-11',
  'ods-12',
  'ods-13',
  'ods-14',
  'ods-15',
  'ods-16',
  'ods-17',
];
/**
 * Orden de pintado, de abajo arriba. Se reconstruyen todas juntas porque el
 * orden es información: el velo tiene que quedar bajo los datos y los pines
 * por encima de la superficie territorial.
 */
/**
 * Las tres lecturas del territorio, más el mapa sin ninguna encima. Son
 * excluyentes: cada una responde a la misma pregunta de otra forma, y
 * superponerlas no suma información, la tapa.
 */
type ModoDelMapa = 'liso' | 'calor' | 'departamental';

const CAPAS_TERRITORIALES = [
  CAPA_VELO_MUNDO,
  CAPA_PAIS_BORDE,
  CAPA_DEPARTAMENTOS,
  CAPA_DEPARTAMENTOS_BORDE,
  CAPA_DEPARTAMENTOS_PULSABLE,
  CAPA_DEPARTAMENTO_ABIERTO,
  CAPA_GOTAS_DEPARTAMENTOS,
  CAPA_GOTAS_HEXAGONALES,
  CAPA_GOTAS_PROYECTOS,
  CAPA_GOTAS_GRUPOS_MUNICIPALES,
  CAPA_GOTAS_UBICACIONES,
  CAPA_CALOR,
  CAPA_CALOR_BORDE,
] as const;
const CAPAS_MUNICIPIO = [CAPA_GOTAS_UBICACIONES] as const;
/**
 * El ancho de siempre del panel en pantalla completa. Es el mismo número que
 * escribe la hoja de estilos, y está aquí porque el imán tiene que saber a
 * dónde volver.
 */
const ANCHO_PANEL_POR_DEFECTO = 420;
/**
 * Hasta dónde se deja estrechar. Por debajo de 320 los parámetros del proyecto
 * pierden la tercera columna y los bloques de la bandeja no caben enteros: el
 * panel seguiría existiendo, pero ya no serviría para lo que se abre.
 */
const ANCHO_PANEL_MINIMO = 320;
/** Y hasta dónde ensanchar: el mapa no puede bajar de la mitad de la ventana. */
const ANCHO_PANEL_MAXIMO = 720;
/**
 * La zona del imán, a cada lado del ancho de siempre.
 *
 * <p>Catorce píxeles. Es lo que hace que se sienta como el marcador de un
 * editor de vídeo: dentro de esa franja el panel se queda clavado en su medida
 * en vez de aceptar un 418 o un 423, así que volver al ancho normal no exige
 * puntería. Fuera de ella el arrastre es libre y no hay nada que forcejee.
 */
const IMAN_DEL_PANEL = 14;

const CAPAS_PROYECTO = [CAPA_GOTAS_PROYECTOS] as const;
const CAPAS_GRUPOS_MUNICIPALES = [CAPA_GOTAS_GRUPOS_MUNICIPALES] as const;
const CAPAS_HEXAGONALES = [CAPA_GOTAS_HEXAGONALES] as const;
const CAPAS_DEPARTAMENTO = [CAPA_DEPARTAMENTOS_PULSABLE, CAPA_GOTAS_DEPARTAMENTOS] as const;
/**
 * Lo que se pulsa sobre los datos, sin el territorio. Se usa para descartar el
 * clic del departamento cuando encima hay un marcador: los dos gestos llegan
 * al mismo punto de la pantalla y sin este corte abrir un proyecto reabriría
 * además su departamento, borrando la ficha recién abierta.
 */
const CAPAS_SOBRE_EL_TERRITORIO = [
  ...CAPAS_MUNICIPIO,
  ...CAPAS_PROYECTO,
  ...CAPAS_GRUPOS_MUNICIPALES,
  ...CAPAS_HEXAGONALES,
] as const;
const CAPAS_INTERACTIVAS = [...CAPAS_SOBRE_EL_TERRITORIO, ...CAPAS_DEPARTAMENTO] as const;

class DemasiadasOpcionesDeFiltro extends Error {}

@Component({
  selector: 'app-mapa-territorial',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    FormsModule,
    RouterLink,
    NgxMapLibreGLModule,
    CabeceraPublica,
    EstadoBadge,
    FilaProyecto,
    EstadoError,
    EstadoVacio,
    Icono,
    ProyectoAutoria,
    Skeleton,
    TiraOds,
    FichaOds,
    BandejaSeleccion,
  ],
  templateUrl: './mapa-territorial.html',
  styleUrls: [
    './mapa-leyendas.scss',
    './mapa-territorial.scss',
    './mapa-controles.scss',
    './mapa-panel.scss',
    './mapa-ampliado.scss',
  ],
})
export class MapaTerritorial {
  private readonly servicio = inject(MapaService);
  private readonly ods = inject(OdsService);
  private readonly iconografiaMapa = inject(IconografiaMapa);
  private readonly sesion = inject(SesionService, { optional: true });
  private readonly ruta = inject(ActivatedRoute);
  private readonly destruir = inject(DestroyRef);
  private readonly consultas = new Subject<FiltroTerritorial>();
  private readonly consultasCalor = new Subject<ConsultaCalor>();
  private readonly consultasAgregados = new Subject<ConsultaCalor>();
  private readonly consultasIndicadoresZona = new Subject<FiltroTerritorial>();
  private readonly consultasProyectos = new Subject<ConsultaProyectos>();
  private readonly consultasResultados = new Subject<ConsultaResultados>();
  private readonly consultasDetalle = new Subject<ConsultaDetalle>();
  private mapa: MapLibreMap | null = null;
  private readonly areaMapa = viewChild<ElementRef<HTMLElement>>('areaMapa');
  private readonly botonAjustes = viewChild<ElementRef<HTMLButtonElement>>('botonAjustes');
  private readonly botonAjustesAmpliado =
    viewChild<ElementRef<HTMLButtonElement>>('botonAjustesAmpliado');
  private readonly revisionMapa = signal(0);
  private observadorTamanoMapa: ResizeObserver | null = null;
  private temporizadorCargaMapa: ReturnType<typeof setTimeout> | null = null;
  private interaccionesMapaEnlazadas = false;
  private fuenteBaseLista = false;
  private encuadreInicialAplicado = false;
  private codigoPendienteDeUrl: string | null = null;
  private departamentoPendienteDeUrl: string | null = null;
  private zoomDelCalor: number | null = null;
  private zoomDeAgregados: number | null = null;
  private consultaVistaEstrecha: MediaQueryList | null = null;
  // Dos contadores y no uno: la lista del departamento y la ficha del proyecto
  // se piden por separado y se apilan a la vez. Con un contador compartido,
  // abrir una ficha invalidaba la página de la lista que estuviera en vuelo.
  private seleccionPanel = 0;
  private seleccionFicha = 0;
  private seleccionResultados = 0;
  private inicioArrastrePanel: number | null = null;
  private alturaInicialPanel = 0;
  private ignorarClickDelAsa = false;
  private readonly alSeleccionarMunicipio = (evento: MapLayerMouseEvent): void =>
    this.abrirDepartamentoDelMunicipio(evento);
  private readonly alSeleccionarProyecto = (evento: MapLayerMouseEvent): void => {
    const codigo = evento.features?.[0]?.properties?.['codigo'];
    // Cadena vacía y cadena con código no son lo mismo: los pines que agrupan
    // varios proyectos en la misma coordenada no traen código, y pedir la ficha
    // de `''` es una petición al servidor que no puede salir bien.
    if (typeof codigo !== 'string' || !codigo) {
      return;
    }
    /*
     * El clic SUMA, no sustituye. Y vuelto a pulsar, resta.
     *
     * <p>Es el modelo de una cesta: se recorre el mapa y lo que se va pulsando se
     * va guardando en la misma tira, venga de una gota con un proyecto o de una
     * con once. Antes cada clic se llevaba por delante lo anterior, así que
     * comparar dos zonas del departamento era imposible sin ir memorizando.
     *
     * <p>Con esto, **Control + clic dejó de tener sentido**: hacía exactamente lo
     * que ahora hace el clic normal. Se quitó, y con él el modo «comparar con
     * otro» que existía solo para dárselo a quien no tiene teclas. La cesta se
     * vacía con la equis de la cabecera.
     */
    this.alternarEnLaSeleccion(codigo);
  };
  /**
   * La gota que junta varios proyectos en la misma coordenada.
   *
   * <p>Antes no tenía manejador y el clic se perdía: la gota juntada no lleva
   * código porque no hay uno solo que la represente. Ahora abre la lista de los
   * que hay debajo, que es lo que la gota está diciendo con su número.
   */
  private readonly alSeleccionarPuntoConVarios = (evento: MapLayerMouseEvent): void => {
    const rasgo = evento.features?.[0];
    const codigo = rasgo?.properties?.['codigo'];
    // La gota de un solo proyecto la atiende el otro manejador, y las dos capas
    // comparten fuente: sin esto, pulsar una gota suelta abriría además una lista
    // de un elemento.
    if (typeof codigo === 'string' && codigo) {
      return;
    }
    // La clave sale de las propiedades y NO de la geometría: ver
    // `PropiedadesProyectoDetalle.clave`.
    const clave = rasgo?.properties?.['clave'];
    if (typeof clave !== 'string' || !clave) {
      return;
    }
    this.abrirPuntoConVarios(clave);
  };
  private readonly alSeleccionarGrupoMunicipal = (evento: MapLayerMouseEvent): void => {
    void this.acercarAlGrupoMunicipal(evento);
  };
  private readonly alSeleccionarHexagono = (evento: MapLayerMouseEvent): void =>
    this.acercarAlHexagono(evento);
  private readonly alPulsarDepartamento = (evento: MapLayerMouseEvent): void =>
    this.abrirDepartamentoDesdeElMapa(evento);
  private readonly alEntrarEnDepartamento = (evento: MapLayerMouseEvent): void => {
    const id = evento.features?.[0]?.properties?.['regionId'];
    this.departamentoResaltado.set(typeof id === 'string' ? id : null);
  };
  private readonly alSalirDeDepartamento = (): void => this.departamentoResaltado.set(null);
  private readonly alEntrarEnDato = (): void => {
    if (this.mapa) {
      this.mapa.getCanvas().style.cursor = 'pointer';
    }
  };
  private readonly alSalirDeDato = (): void => {
    if (this.mapa) {
      this.mapa.getCanvas().style.cursor = '';
    }
  };
  /**
   * El estilo base está interpretado y admite fuentes y capas nuevas.
   *
   * <p>Se lleva a mano porque MapLibre no expone esa pregunta: `isStyleLoaded()`
   * responde a otra —si además terminaron de cargar todas las teselas— y usarla
   * aquí ataba las capas propias a que el mapa base ajeno respondiera.
   *
   * <p>Vuelve a falso al cambiar de estilo: un `setStyle` destruye todo lo
   * añadido en caliente y hay que volver a montarlo.
   */
  private estiloInterpretado = false;

  private readonly alCargarEstilo = (): void => {
    this.estiloInterpretado = true;
    this.prepararEstiloMapa();
  };

  /**
   * Reintento para el arranque en que `style.load` llegó antes de que
   * estuviéramos escuchando. Es de una sola vez: en cuanto el montaje sale
   * adelante, deja de hacer nada.
   */
  private readonly alCambiarDatosDelEstilo = (): void => {
    if (this.estiloInterpretado) {
      return;
    }
    this.prepararEstiloMapa();
  };
  private readonly alTerminarZoom = (): void => this.pedirDatosSiCambioLaEscala();
  // La aguja tiene que seguir al mapa: una brújula que no se mueve al girar es
  // un adorno, y quien gira sin querer no encuentra la forma de volver.
  private readonly alGirarElMapa = (): void =>
    this.orientacion.set(Math.round(this.mapa?.getBearing() ?? 0));
  private readonly alQuedarMapaEnReposo = (): void => {
    if (this.fuenteBaseLista) {
      this.cancelarTimeoutCargaMapa();
      this.estadoBaseMapa.set('datos');
      this.mensajeBaseMapa.set('');
    }
  };
  private readonly alCambiarVistaEstrecha = (evento: MediaQueryListEvent): void =>
    this.aplicarVistaEstrecha(evento.matches);

  protected readonly esPublico = this.ruta.snapshot?.data?.['publico'] === true;
  /**
   * Adónde lleva un proyecto que aún no está publicado, que depende de quién
   * mira y no de si hay sesión: el administrador va a la ficha administrativa
   * y el autor al formulario de su propio proyecto (o a revisión docente si el
   * profesor abre un proyecto de uno de sus estudiantes).
   */
  protected readonly fichaPrivada = this.ruta.snapshot?.data?.['fichaPrivada'] as
    | 'admin'
    | 'autor'
    | undefined;
  protected readonly basePublica =
    (this.ruta.snapshot?.data?.['basePublica'] as string | undefined) ?? '/repositorio';
  protected readonly rutaRepositorio =
    (this.ruta.snapshot?.data?.['rutaRepositorio'] as string | undefined) ?? '/repositorio';
  protected readonly usandoCartografiaRespaldo = signal(false);
  protected readonly parametrosRepositorio = computed<Record<string, string>>(() => {
    const f = this.filtro();
    const params: Record<string, string> = {};
    if (f.departamentoId) params['departamentoId'] = f.departamentoId;
    if (f.municipioId) params['municipioId'] = f.municipioId;
    if (f.categoriaId) params['categoriaId'] = f.categoriaId;
    if (f.ano !== undefined) params['ano'] = String(f.ano);
    return params;
  });
  protected readonly movimientoReducido =
    typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
  protected readonly centro = CENTRO_CARIBE;
  protected readonly inclinacionInicial = INCLINACION_INICIAL;
  protected etiquetaDeEstado(estado: EstadoProyecto): string {
    return ETIQUETA_ESTADO[estado];
  }

  protected readonly estado = signal<EstadoMapa>('cargando');
  protected readonly actualizandoMapa = signal(false);
  protected readonly mensajeError = signal('');
  protected readonly configuracion = signal<ConfiguracionMapa | null>(null);
  protected readonly respuesta = signal<RespuestaMunicipiosMapa | null>(null);
  protected readonly departamentos = signal<RespuestaDepartamentosMapa | null>(null);
  protected readonly mensajeMarcadores = signal('');
  protected readonly mensajeMarcadoresEsError = signal(false);
  protected readonly colores = signal<ColoresMapa | null>(null);
  protected readonly filtro = signal<FiltroTerritorial>({});
  protected readonly filtros = signal<Record<TipoFiltroMapa, OpcionFiltroMapa[]>>({
    categoria: [],
    estado: [],
    grupo: [],
    ano: [],
  });
  protected readonly cargandoFiltros = signal(true);
  protected readonly mensajeFiltros = signal('');
  protected readonly municipiosFiltro = signal<OpcionFiltroMapa[]>([]);

  protected readonly estadoBaseMapa = signal<EstadoCargaVisual>('cargando');
  protected readonly mensajeBaseMapa = signal('');
  protected readonly catalogoOds = signal<ObjetivoDesarrolloSostenible[]>([]);
  protected readonly estadoCatalogoOds = signal<EstadoCargaVisual>('cargando');
  protected readonly mensajeCatalogoOds = signal('');
  protected readonly vistaEstrecha = signal(
    typeof matchMedia === 'function' && matchMedia(MEDIA_VISTA_ESTRECHA).matches,
  );
  protected readonly leyendaOdsVisible = signal(true);
  /**
   * Plegada al abrir, también en escritorio.
   *
   * <p>Desplegada ocupa media superficie del mapa, y desde que se entra en un
   * departamento pulsándolo esa superficie es el control principal: la leyenda
   * tapaba justo la franja del Caribe sobre la que hay que hacer clic. Es
   * material de consulta —los diecisiete objetivos y sus colores—, no algo que
   * haga falta antes de haber elegido nada, así que espera a que se pida.
   */
  protected readonly leyendaOdsExpandida = signal(false);
  protected readonly leyendaTerritorialVisible = signal(true);
  protected readonly leyendaTerritorialExpandida = signal(false);
  /**
   * El mapa ocupando todo lo que hay bajo la cabecera.
   *
   * <p>No usa la API de pantalla completa del navegador a propósito: esa se
   * lleva también la cabecera y la barra de navegación, y entonces no hay forma
   * de salir del apartado ni de saber dónde se está. Aquí lo que se quiere es
   * que el mapa se coma la página, no la pantalla.
   *
   * <p>Se sale con la equis del propio botón o con Escape, que es lo que
   * cualquiera prueba primero.
   */
  protected readonly pantallaCompleta = signal(false);

  /**
   * Qué paneles flotantes están plegados en pantalla completa.
   *
   * <p>PLEGADOS, no eliminados: la equis de un panel lo reduce a su rótulo y lo
   * deja donde estaba. Un control que hace desaparecer cosas y que solo se
   * deshace desde un menú que hay que descubrir deja sin filtros a quien los
   * cerró para ver mejor.
   */
  protected readonly filtrosPlegados = signal(false);

  protected readonly configuracionMapaAbierta = signal(false);

  /** Rumbo del mapa en grados; 0 es el norte arriba. */
  protected readonly orientacion = signal(0);
  protected readonly calorActivo = signal(true);
  protected readonly calor = signal<RespuestaCalorMapa | null>(null);
  protected readonly agregados = signal<RespuestaAgregadosMapa | null>(null);
  protected readonly cargandoCalor = signal(false);
  protected readonly mensajeCalor = signal('');
  /**
   * Qué lectura del territorio está puesta.
   *
   * <p>Es <strong>una sola</strong> a propósito. Antes había tres banderas
   * sueltas —relieve, calor y departamental— que nadie coordinaba: se podían
   * encender las tres a la vez y, sobre todo, encender una no apagaba la
   * anterior. Por eso el mapa se quedaba siempre en el relieve dijera lo que
   * dijera el control.
   *
   * <p>Las tres banderas siguen existiendo porque las leen las capas, pero ya
   * no se tocan sueltas: las escribe {@link elegirModoDelMapa} a partir de
   * esta.
   */
  protected readonly modoDelMapa = signal<ModoDelMapa>('calor');

  protected readonly mapaDepartamental = signal(false);
  protected readonly limitesTerritoriales = signal<LimitesTerritoriales | null>(null);
  protected readonly cargandoLimites = signal(false);

  /**
   * Si se dibuja el mundo entero o solo el país.
   *
   * Por defecto **solo el país**: lo demás queda bajo el velo gris. Sirve a dos
   * cosas a la vez —el mapa arranca más ligero y deja claro de qué territorio
   * trata la plataforma— y quien necesite el mundo lo enciende en la tuerca.
   *
   * La preferencia vive en `localStorage` y no en la sesión: es una decisión
   * sobre cómo se quiere ver el mapa, no sobre esta visita. Si muriera al
   * cerrar la pestaña habría que volver a tomarla cada vez.
   */
  protected readonly mundoCompleto = signal(localStorage.getItem(CLAVE_MUNDO_COMPLETO) === 'si');
  protected readonly mensajeLimites = signal('');
  /**
   * En qué departamento se ha entrado.
   *
   * <p>El mapa abre sin departamento seleccionado, pero los pines globales ya
   * están presentes. Al entrar solo se pide la lista detallada; la geografía no
   * aparece ni desaparece por abrir el panel.
   */
  protected readonly departamentoAbierto = signal<RegionTerritorial | null>(null);

  /**
   * El objetivo cuya ficha está abierta, o nada. Vive aquí y no dentro de la
   * tira porque el diálogo se pinta fuera del panel: dentro quedaría atrapado
   * por el recorte y el desplazamiento de la ficha del departamento.
   */
  protected readonly odsAbierto = signal<ConteoOdsAgregado | null>(null);

  /** El departamento bajo el cursor: es lo que enseña que se puede entrar. */
  protected readonly departamentoResaltado = signal<string | null>(null);
  protected readonly estadoDepartamento = signal<EstadoPanel>('quieto');
  protected readonly mensajeDepartamento = signal('');
  /**
   * Cuál de las dos fichas está desplegada cuando no caben las dos.
   *
   * <p><strong>Por qué hay que elegir.</strong> Medido en la vista normal, con un
   * proyecto abierto: el panel da 496 px reales, la ficha del proyecto pide 500
   * y la del departamento 293. Repartiéndose el alto, la del departamento
   * enseñaba **64 px de 293 —el 78 % cortado— y sus objetivos ODS no se veían
   * nunca**; con la bandeja de comparación abierta bajaba a 32. No hay reparto
   * que arregle eso: la suma no cabe.
   *
   * <p>Así que en vez de dos fichas a medias hay **una entera**: la que se está
   * usando. La otra se queda en su cabecera, que sigue diciendo dónde estás, y
   * vuelve con un clic. En pantalla completa no se pliega nada, porque ahí sí
   * hay sitio —también medido—.
   */
  protected readonly fichaExpandida = signal<'proyecto' | 'departamento'>('proyecto');
  protected readonly panelExpandido = signal(false);
  protected readonly alturaTemporalPanel = signal<number | null>(null);
  /**
   * El ancho que el usuario le ha dado al panel, en píxeles. `null` es «el de
   * siempre», que es lo que hay hasta que alguien tira del asa.
   *
   * <p>Solo manda en pantalla completa: en la vista normal el panel convive con
   * la introducción, los filtros y los resultados, y ensancharlo ahí estrecharía
   * un mapa que ya es el trozo pequeño de la página.
   */
  protected readonly anchoPanel = signal<number | null>(null);
  /**
   * Si el ancho está pegado al de siempre. Es lo que enciende la marca del asa.
   *
   * <p>Se DEDUCE del ancho en vez de guardarse aparte: con dos fuentes para el
   * mismo hecho, entrar en pantalla completa daría 420 px sin marca y volver a
   * 420 con el teclado la encendería, que es la misma medida contada de dos
   * formas.
   */
  protected readonly anchoImantado = computed(() => {
    const ancho = this.anchoPanel();
    return ancho === null || Math.abs(ancho - ANCHO_PANEL_POR_DEFECTO) < IMAN_DEL_PANEL;
  });
  protected readonly proyectos = signal<ProyectoEnMapa[]>([]);
  protected readonly paginaProyectos = signal<PaginaApi | null>(null);
  protected readonly codigoDetalle = signal<string | null>(null);
  /**
   * Los proyectos que se están comparando, el abierto incluido.
   *
   * <p>Guarda una COPIA de cada uno y no solo su código: la selección es del
   * usuario y la lista cargada es del filtro. Leyendo los datos de
   * {@code proyectos()}, cambiar de departamento o acotar los filtros haría
   * desaparecer bloques que nadie quitó.
   *
   * <p>Con un solo elegido la bandeja no se pinta: el panel se queda exactamente
   * como estaba, que es lo que ya funcionaba.
   */
  protected readonly seleccionados = signal<readonly ProyectoSeleccionado[]>([]);
  // Sin tope de proyectos elegidos. Lo hubo —seis, por la medida de la tira— y se
  // quitó al fundir la selección con lo que hay bajo una gota: un punto con nueve
  // proyectos son nueve, y negarlos con un aviso sería negar un hecho. La tira se
  // desplaza y su indicador se adapta.
  protected readonly comparando = computed(() => this.seleccionados().length > 1);
  /**
   * Las claves de las gotas juntadas cuyo grupo está ENTERO en la selección.
   *
   * <p>Se calcula a partir de los datos —proyectos cargados y elegidos— y no se
   * guarda en una bandera aparte. Hubo una bandera («qué grupo se abrió») y se
   * desincronizaba en cuanto se tocaba la selección desde otro sitio: elegir un
   * proyecto suelto después de abrir un punto con nueve borraba la bandera, y el
   * pin de esos nueve —que seguían elegidos— dejaba de verse elegido. Un
   * computed no tiene ese problema porque no hay nada que olvidar: en cada
   * cambio se vuelve a mirar quién está.
   */
  protected readonly clavesDeGruposElegidos = computed<readonly string[]>(() => {
    const elegidos = this.codigosSeleccionados();
    if (!elegidos.length) {
      return [];
    }
    const elegidosSet = new Set(elegidos);
    return agruparProyectosPorUbicacion(this.proyectos())
      .filter((grupo) => grupo.proyectos > 1)
      .filter((grupo) =>
        proyectosConClave(this.proyectos(), grupo.clave).every((proyecto) =>
          elegidosSet.has(proyecto.codigo),
        ),
      )
      .map((grupo) => grupo.clave);
  });
  /**
   * Lo que se lee encima de la tira.
   *
   * <p>Solo nombra el punto cuando la selección es EXACTAMENTE un grupo entero y
   * nada más: con trece proyectos de dos sitios distintos, decir «en este punto»
   * sería mentira. En cuanto se mezcla con algo de otro sitio, vuelve a ser una
   * comparación sin más.
   */
  protected readonly rotuloDeLaSeleccion = computed(() => {
    const seleccionados = this.seleccionados();
    const clavesElegidos = this.clavesDeGruposElegidos();
    if (clavesElegidos.length !== 1) {
      return '';
    }
    const miembros = proyectosConClave(this.proyectos(), clavesElegidos[0]);
    if (miembros.length !== seleccionados.length) {
      return '';
    }
    const donde = miembros[0]?.municipio.nombre ?? '';
    return `${seleccionados.length} proyectos en ${donde ? `este punto de ${donde}` : 'este punto'}`;
  });
  protected readonly codigosSeleccionados = computed(() =>
    this.seleccionados().map((proyecto) => proyecto.codigo),
  );
  protected readonly detalle = signal<DetalleProyectoMapa | null>(null);
  protected readonly estadoFicha = signal<EstadoPanel>('quieto');
  protected readonly mensajeFicha = signal('');
  protected readonly indicadoresPorDepartamento = signal<RespuestaIndicadoresOds | null>(null);
  protected readonly estadoIndicadoresZona = signal<EstadoPanel>('quieto');
  protected readonly mensajeIndicadoresZona = signal('');
  protected readonly resultados = signal<ProyectoEnMapa[]>([]);
  protected readonly paginaResultados = signal<PaginaApi | null>(null);
  protected readonly estadoResultados = signal<EstadoPanel>('quieto');
  protected readonly mensajeResultados = signal('');

  protected readonly hayFiltros = computed(() => Object.keys(this.filtro()).length > 0);
  protected readonly departamentosFiltro = computed<OpcionFiltroMapa[]>(() =>
    (this.limitesTerritoriales()?.departamentos ?? [])
      .map(({ id, nombre }) => ({ id, nombre }))
      .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')),
  );
  protected readonly totalResultados = computed(() => this.resultados().length);

  protected readonly geojson = computed<FeatureCollection<Point, PropiedadesMunicipio>>(() => ({
    type: 'FeatureCollection',
    features:
      this.respuesta()?.content.map((fila) => ({
        type: 'Feature',
        geometry: { type: 'Point', coordinates: [fila.longitud, fila.latitud] },
        properties: {
          municipioId: fila.municipio.id,
          proyectos: fila.proyectos,
          pesoCalor: fila.pesoCalor,
          representacion: fila.representacion,
        },
      })) ?? [],
  }));

  protected readonly geojsonDepartamentos = computed(() => {
    const limites = this.limitesTerritoriales();
    if (!limites) {
      return { type: 'FeatureCollection' as const, features: [] };
    }
    const conteos = new Map(
      (this.departamentos()?.content ?? []).map((departamento) => [
        departamento.id,
        departamento.proyectos,
      ]),
    );
    return coleccionDeDepartamentos(limites.departamentos, conteos);
  });

  protected readonly geojsonCalor = computed(() =>
    coleccionDeHexagonos(this.calor()?.content ?? []),
  );

  protected readonly geojsonAgregados = computed(() => {
    const respuesta = this.agregados();
    return coleccionDeAgregados(respuesta?.content ?? [], respuesta?.resolucion ?? 0);
  });

  protected readonly geojsonProyectosDetalle = computed<
    FeatureCollection<Point, PropiedadesProyectoDetalle>
  >(() => ({
    type: 'FeatureCollection',
    features: agruparProyectosPorUbicacion(this.proyectos()).map((ubicacion) => ({
      type: 'Feature',
      geometry: {
        type: 'Point',
        coordinates: [ubicacion.longitud, ubicacion.latitud],
      },
      properties: {
        proyectoId: ubicacion.proyectoId ?? '',
        codigo: ubicacion.codigo ?? '',
        proyectos: ubicacion.proyectos,
        clave: ubicacion.clave,
      },
    })),
  }));

  /** El proyecto abierto, si sigue estando en la lista cargada. */
  protected readonly proyectoElegido = computed<ProyectoEnMapa | null>(() => {
    const codigo = this.codigoDetalle();
    return codigo ? (this.proyectos().find((fila) => fila.codigo === codigo) ?? null) : null;
  });

  /** Cuántos proyectos visibles tiene el departamento abierto, en total. */
  protected readonly totalDelDepartamento = computed(
    () => this.paginaProyectos()?.totalElements ?? this.proyectos().length,
  );

  protected readonly desgloseDelDepartamento = computed<TramoDeEstado[]>(() =>
    desgloseDeEstados(this.proyectos()),
  );

  /**
   * Si el reparto por estado describe todos los proyectos del departamento o
   * solo los ya traídos. Se dice en la ficha: un reparto sobre una parte del
   * conjunto, presentado como si fuera el total, es un dato falso.
   */
  protected readonly desgloseParcial = computed(
    () => this.proyectos().length < this.totalDelDepartamento(),
  );

  /**
   * La escala sale de los tramos del servidor y de la rampa del sistema. Es la
   * misma fuente para el relleno y para la leyenda: si se calcularan aparte,
   * el mapa y su leyenda podrían acabar diciendo cosas distintas.
   */
  protected readonly escalaCalor = computed<TramoDeCalor[]>(() => {
    const colores = this.colores();
    if (!this.calor()?.disponible || !colores) {
      return [];
    }
    return escalaDeCalor(TRAMOS_DE_CALOR, colores.rampaCalor);
  });

  protected readonly calorDisponible = computed(() => this.escalaCalor().length > 0);

  /**
   * Por qué no se puede encender. Un control apagado sin explicación parece un
   * fallo; con el motivo delante, enseña la regla —hace falta volumen para que
   * una mancha signifique algo—.
   */
  protected readonly motivoSinCalor = computed(() => {
    if (this.calorDisponible() || this.cargandoCalor() || this.mensajeCalor()) {
      return '';
    }
    return (
      this.calor()?.motivo ??
      'Todavía no hay suficientes proyectos ubicados para dibujar un mapa de calor.'
    );
  });

  /**
   * Que falte volumen y que la petición falle son cosas distintas y no pueden
   * verse igual: lo primero es una regla que se explica y no tiene salida; lo
   * segundo es pasajero y **exige ofrecer reintentar** (`DISENO.md` §8). Con un
   * solo estado apagado, un error dejaba el calor inaccesible hasta recargar la
   * página entera.
   */
  protected readonly calorEnError = computed(() => this.mensajeCalor().length > 0);

  protected reintentarCalor(): void {
    this.mensajeCalor.set('');
    this.consultasCalor.next({ filtro: this.filtro(), zoom: this.zoomActual() });
  }

  protected readonly pinturaCalor = computed<FillLayerSpecification['paint']>(() =>
    pinturaDeHexagonos(this.escalaCalor()),
  );

  protected readonly pinturaBordeCalor = computed<LineLayerSpecification['paint']>(() => {
    const color = this.colores();
    return color ? pinturaDeBordeHexagonos(color.papel) : {};
  });

  protected readonly pinturaVelo = computed<FillLayerSpecification['paint']>(() => {
    const color = this.colores();
    return color ? pinturaDelVelo(color.velo) : {};
  });

  /**
   * El país va delineado en azul y la región Caribe rellena en naranja claro.
   * El azul es el marco —hasta aquí llega el país— y el naranja destaca dentro
   * de él la franja de la que trata la plataforma. No compite con la densidad
   * porque las dos lecturas son excluyentes: no se ven nunca a la vez.
   */
  protected readonly pinturaBordePais = computed<LineLayerSpecification['paint']>(() => {
    const color = this.colores();
    return color ? pinturaDeBordePais(color.filete) : {};
  });

  protected readonly pinturaDepartamentos = computed<FillLayerSpecification['paint']>(() => {
    const color = this.colores();
    return color ? pinturaDeDepartamentos(color.rampaCalor[0]) : {};
  });

  protected readonly pinturaBordeDepartamentos = computed<LineLayerSpecification['paint']>(() => {
    const color = this.colores();
    return color ? pinturaDeBordeDepartamentos(color.rampaCalor[3]) : {};
  });

  protected readonly pinturaDepartamentoAbierto = computed<LineLayerSpecification['paint']>(() => {
    const color = this.colores();
    return color ? pinturaDeDepartamentoAbierto(color.eleccion) : {};
  });

  /**
   * La contribución ODS del departamento abierto. Se agrupa por departamento y
   * no por municipio porque la ficha es ahora la del departamento: un reparto
   * municipal ahí dentro respondería a una pregunta que nadie hizo.
   */
  protected readonly indicadoresZona = computed<FilaIndicadorOds | null>(() => {
    const id = this.departamentoAbierto()?.id;
    return this.indicadoresPorDepartamento()?.content.find((fila) => fila.grupo.id === id) ?? null;
  });
  protected readonly hayMasProyectos = computed(() => {
    return tienePaginaSiguiente(this.paginaProyectos());
  });

  constructor() {
    /*
     * Escape sale de la pantalla completa.
     *
     * Se engancha a mano y no con el objeto `host`. La forma declarativa con
     * destino global —`'(document:keydown.escape)'`— NO llegó a enganchar aquí:
     * medido en un Chrome de verdad, llamar al método sale del modo, pero
     * ningún `keydown` sobre el documento lo dispara. Un atajo que no responde
     * y no da error es peor que no tenerlo, porque nadie vuelve a probarlo.
     *
     * Va en el documento y no en el elemento del mapa porque el foco puede
     * estar en cualquier panel flotante —o en ninguna parte— cuando a alguien
     * se le ocurre salir. `document` no lo rehace Angular, así que aquí no hay
     * riesgo de dejar el oyente en un nodo huérfano.
     */
    const alPulsarEscape = (evento: KeyboardEvent) => {
      if (evento.key === 'Escape') {
        this.alSalirConEscape();
      }
    };
    document.addEventListener('keydown', alPulsarEscape);
    this.destruir.onDestroy(() => document.removeEventListener('keydown', alPulsarEscape));

    effect(() => {
      this.revisionMapa();
      const datos: Array<[string, FeatureCollection | Feature]> = [
        ['municipios-ideario', this.geojson()],
        [FUENTE_CALOR, this.geojsonCalor()],
        [FUENTE_AGREGADOS, this.geojsonAgregados()],
        [FUENTE_PROYECTOS_DETALLE, this.geojsonProyectosDetalle()],
      ];
      const limites = this.limitesTerritoriales();
      if (limites) {
        datos.push([FUENTE_LIMITES, veloFueraDelPais(limites.pais)]);
        datos.push([FUENTE_DEPARTAMENTOS, this.geojsonDepartamentos()]);
      }
      for (const [id, coleccion] of datos) {
        (this.mapa?.getSource(id) as GeoJSONSource | undefined)?.setData(coleccion);
      }
    });
    effect(() => {
      this.calorActivo();
      this.mapaDepartamental();
      this.mundoCompleto();
      this.departamentoAbierto();
      this.limitesTerritoriales();
      this.pinturaCalor();
      this.pinturaBordeCalor();
      this.pinturaVelo();
      this.pinturaBordePais();
      this.pinturaDepartamentos();
      this.pinturaBordeDepartamentos();
      this.pinturaDepartamentoAbierto();
      this.reconstruirCapasTerritoriales();
    });
    // El resalte y el contorno se aplican sobre la capa ya montada en vez de
    // reconstruirla. Pasar el ratón por los ocho departamentos dispararía si no
    // ocho reconstrucciones completas del mapa, y cada una borra y vuelve a
    // añadir dieciséis capas.
    effect(() => {
      const resaltado = this.departamentoResaltado();
      const color = this.colores();
      const mapa = this.mapa;
      this.revisionMapa();
      if (!mapa || !color || !mapa.getLayer(CAPA_DEPARTAMENTOS_PULSABLE)) {
        return;
      }
      const opacidad = pinturaDeDepartamentoPulsable(color.filete, resaltado)?.['fill-opacity'];
      mapa.setPaintProperty(CAPA_DEPARTAMENTOS_PULSABLE, 'fill-opacity', opacidad);
    });
    effect(() => {
      const abierto = this.departamentoAbierto();
      const mapa = this.mapa;
      this.revisionMapa();
      if (!mapa || !mapa.getLayer(CAPA_DEPARTAMENTO_ABIERTO)) {
        return;
      }
      mapa.setFilter(CAPA_DEPARTAMENTO_ABIERTO, this.filtroDelDepartamentoAbierto(abierto));
    });
    /*
     * El proyecto elegido cambia de color y salta un poco.
     *
     * Se aplica sobre la capa ya montada, por el mismo motivo que el resalte de
     * departamento de aquí arriba: meterlo en el efecto que reconstruye las
     * capas rehacía las dieciséis con cada clic de la lista.
     *
     * Y vale para TODAS las vías de selección porque todas escriben el mismo
     * `codigoDetalle`: el clic en el mapa, la lista de un objetivo y los
     * resultados de debajo. Una sola señal, un solo resaltado.
     */
    effect(() => {
      const elegidas = this.codigosSeleccionados();
      const gruposElegidos = this.clavesDeGruposElegidos();
      const mapa = this.mapa;
      this.revisionMapa();
      if (!mapa || !mapa.getLayer(CAPA_GOTAS_PROYECTOS)) {
        return;
      }
      mapa.setLayoutProperty(
        CAPA_GOTAS_PROYECTOS,
        'icon-image',
        imagenDeGotaSegunSeleccion(elegidas, gruposElegidos),
      );
      mapa.setLayoutProperty(
        CAPA_GOTAS_PROYECTOS,
        'icon-offset',
        saltoDeGotaSegunSeleccion(elegidas, gruposElegidos),
      );
    });
    effect((limpiar) => {
      const area = this.areaMapa()?.nativeElement;
      if (!area || typeof ResizeObserver !== 'function') {
        return;
      }
      this.observadorTamanoMapa = new ResizeObserver(() => this.mapa?.resize());
      this.observadorTamanoMapa.observe(area);
      limpiar(() => {
        this.observadorTamanoMapa?.disconnect();
        this.observadorTamanoMapa = null;
      });
    });
    effect(() => {
      const limites = this.limitesTerritoriales();
      const detalle = this.detalle();
      this.revisionMapa();
      untracked(() => {
        if (this.departamentoPendienteDeUrl && limites) {
          const destino = this.departamentoPendienteDeUrl;
          this.departamentoPendienteDeUrl = null;
          this.abrirDepartamento(destino);
        }
        if (this.codigoPendienteDeUrl && detalle && detalle.codigo === this.codigoPendienteDeUrl) {
          const ubicacion = detalle.ubicacion;
          if (ubicacion && limites) {
            const region = limites.departamentos.find((d) => d.id === ubicacion.departamento.id);
            if (region && this.departamentoAbierto()?.id !== region.id) {
              this.departamentoAbierto.set(region);
              this.filtro.update((actual) => ({ ...actual, departamentoId: region.id }));
              this.consultar(this.filtro());
            }
          }
          if (ubicacion && this.mapa) {
            this.codigoPendienteDeUrl = null;
            this.encuadreInicialAplicado = true;
            this.mapa.easeTo({
              center: [ubicacion.longitud, ubicacion.latitud],
              zoom: Math.max(this.zoomActual(), 10.5),
              duration: this.movimientoReducido ? 0 : 480,
            });
          } else if (!ubicacion) {
            this.codigoPendienteDeUrl = null;
          }
        }
      });
    });
    this.configurarConsultas();
    this.destruir.onDestroy(() => {
      this.cancelarTimeoutCargaMapa();
      this.desenlazarMapa();
      this.consultaVistaEstrecha?.removeEventListener('change', this.alCambiarVistaEstrecha);
      this.mapa = null;
    });
    afterNextRender(() => {
      this.cargarColores();
      this.configurarVistaEstrecha();
    });
    this.aplicarParametrosInicialesDeUrl();
    void this.cargarConfiguracion();
    void this.cargarOpciones();
    void this.cargarCatalogoOds();
    // Ya no se pide al encender la capa: el velo gris es el estado inicial de
    // los tres modos, así que el territorio hace falta desde el primer pintado.
    void this.cargarLimitesTerritoriales();
    this.consultar(this.filtro());
    if (this.codigoPendienteDeUrl) {
      this.abrirDetalle(this.codigoPendienteDeUrl);
    }
  }

  private aplicarParametrosInicialesDeUrl(): void {
    const params = this.ruta.snapshot?.queryParamMap;
    if (!params) {
      return;
    }
    const inicial: FiltroTerritorial = {};
    const departamentoId = params.get('departamentoId')?.trim();
    const municipioId = params.get('municipioId')?.trim();
    const categoriaId = params.get('categoriaId')?.trim();
    const anoTexto = params.get('ano')?.trim();
    const codigo = params.get('codigo')?.trim();

    if (departamentoId) {
      inicial.departamentoId = departamentoId;
      this.departamentoPendienteDeUrl = departamentoId;
    }
    if (municipioId) {
      inicial.municipioId = municipioId;
    }
    if (categoriaId) {
      inicial.categoriaId = categoriaId;
    }
    if (anoTexto && /^\d{4}$/.test(anoTexto)) {
      inicial.ano = Number(anoTexto);
    }
    if (Object.keys(inicial).length) {
      this.filtro.set(inicial);
    }
    if (codigo) {
      this.codigoPendienteDeUrl = codigo;
    }
  }

  protected alIniciarCargaMapa(evento: EventoCargaEstiloMapa): void {
    this.enlazarMapa(evento.target);
    if (this.estadoBaseMapa() !== 'datos') {
      this.estadoBaseMapa.set('cargando');
      this.programarTimeoutCargaMapa();
    }
  }

  protected alCargarMapa(mapa: MapLibreMap): void {
    this.enlazarMapa(mapa);
    // `load` no se emite hasta que el estilo y las teselas iniciales terminaron
    // de cargar, así que el lienzo ya está operativo (incluidos estilos locales
    // o de respaldo sin fuentes de teselas externas).
    this.estiloInterpretado = true;
    this.fuenteBaseLista = true;
    this.prepararEstiloMapa();
    mapa.resize();
    this.encuadrarTerritorio(mapa);
    this.cancelarTimeoutCargaMapa();
    this.estadoBaseMapa.set('datos');
    this.mensajeBaseMapa.set('');
  }

  private limitesDeEncuadreInicial(): LimitesParaMapa {
    const configurados = this.configuracion()?.limitesIniciales;
    if (configurados) {
      return limitesParaMapa(configurados);
    }
    const delCaribe = encuadreDeRegiones(this.limitesTerritoriales()?.departamentos ?? []);
    if (delCaribe) {
      return delCaribe;
    }
    return limitesParaMapa(LIMITES_CARIBE_POR_DEFECTO);
  }

  /**
   * El encuadre inicial lo declara el servidor (con respaldo del Caribe si aún
   * no llegó). Se aplica una sola vez para no arrebatar la cámara al usuario.
   */
  private encuadrarTerritorio(mapa: MapLibreMap): void {
    if (this.encuadreInicialAplicado || this.codigoPendienteDeUrl) {
      return;
    }
    this.encuadreInicialAplicado = true;
    mapa.fitBounds(this.limitesDeEncuadreInicial(), {
      padding: 32,
      duration: 0,
      pitch: this.inclinacionInicial,
    });
  }

  protected alCambiarFuenteMapa(evento: EventoFuenteMapa): void {
    const mapaDelEvento = evento.target ?? this.mapa;
    console.info('[mapa-diagnostico:fuente]', {
      sourceId: evento.sourceId,
      isSourceLoaded: evento.isSourceLoaded,
      sourceDataType: evento.sourceDataType,
      tile: Boolean(evento.tile),
    });
    if (mapaDelEvento) {
      this.enlazarMapa(mapaDelEvento);
    }
    if (
      mapaDelEvento &&
      this.esFuenteBase(evento.sourceId, mapaDelEvento) &&
      evento.isSourceLoaded &&
      (evento.sourceDataType === 'idle' || Boolean(evento.tile))
    ) {
      this.fuenteBaseLista = true;
      this.cancelarTimeoutCargaMapa();
      this.estadoBaseMapa.set('datos');
      this.mensajeBaseMapa.set('');
    }
  }

  private activarCartografiaRespaldo(): boolean {
    if (!this.mapa || this.usandoCartografiaRespaldo()) {
      return false;
    }
    this.usandoCartografiaRespaldo.set(true);
    this.fuenteBaseLista = true;
    this.estiloInterpretado = false;
    this.cancelarTimeoutCargaMapa();
    this.estadoBaseMapa.set('datos');
    this.mensajeBaseMapa.set('');
    this.mapa.setStyle(estiloCartograficoRespaldo());
    return true;
  }

  protected alErrorMapa(evento: MapLibreErrorEvent): void {
    const mapaDelEvento = evento.target as MapLibreMap | undefined;
    if (mapaDelEvento) {
      this.enlazarMapa(mapaDelEvento);
    }
    if (this.activarCartografiaRespaldo()) {
      return;
    }
    this.fuenteBaseLista = false;
    this.cancelarTimeoutCargaMapa();
    this.estadoBaseMapa.set('error');
    this.mensajeBaseMapa.set(
      'No fue posible cargar las teselas de la cartografía base. Puedes reintentarlo sin salir de esta vista.',
    );
  }

  protected alPerderContextoWebGl(evento: { originalEvent?: Event }): void {
    evento.originalEvent?.preventDefault();
    this.cancelarTimeoutCargaMapa();
    this.estadoBaseMapa.set('error');
    this.mensajeBaseMapa.set(
      'El navegador perdió el contexto gráfico del mapa. Reintenta para reconstruir la vista.',
    );
  }

  protected alRestaurarContextoWebGl(): void {
    this.estadoBaseMapa.set('cargando');
    this.mensajeBaseMapa.set('');
    this.programarTimeoutCargaMapa();
    this.mapa?.resize();
    this.mapa?.triggerRepaint();
  }

  protected reintentarMapaBase(): void {
    const configuracion = this.configuracion();
    if (!configuracion || !this.mapa) {
      void this.cargarConfiguracion();
      return;
    }
    this.usandoCartografiaRespaldo.set(false);
    this.estadoBaseMapa.set('cargando');
    this.fuenteBaseLista = false;
    this.mensajeBaseMapa.set('');
    this.programarTimeoutCargaMapa();
    // Cambiar de estilo destruye las fuentes y capas añadidas en caliente.
    this.estiloInterpretado = false;
    this.mapa.setStyle(configuracion.styleUrl);
  }

  protected acercarMapa(): void {
    this.mapa?.zoomIn({ duration: this.movimientoReducido ? 0 : 180 });
  }

  protected alejarMapa(): void {
    this.mapa?.zoomOut({ duration: this.movimientoReducido ? 0 : 180 });
  }

  /**
   * Giro en el plano, de treinta en treinta grados.
   *
   * MapLibre ya deja rotar arrastrando con el botón derecho, pero eso no se
   * descubre y en una pantalla táctil no existe. Un paso fijo además evita el
   * giro accidental de medio grado que deja el norte torcido sin que se note.
   */
  protected girarMapa(grados: number): void {
    const mapa = this.mapa;
    if (!mapa) {
      return;
    }
    mapa.easeTo({
      bearing: mapa.getBearing() + grados,
      duration: this.movimientoReducido ? 0 : 240,
    });
  }

  protected orientarMapa(): void {
    this.mapa?.easeTo({
      bearing: 0,
      pitch: INCLINACION_INICIAL,
      duration: this.movimientoReducido ? 0 : 240,
    });
  }

  /**
   * Fecha corta para los parámetros: «14 ago 2026».
   *
   * <p>Sin hora a propósito. La hora exacta de carga de un proyecto no ayuda a
   * reconocerlo ni a compararlo con otro, y en una columna estrecha ocupa el
   * sitio del dato siguiente.
   */
  protected fechaCorta(valor: string): string {
    const fecha = new Date(valor);
    if (Number.isNaN(fecha.getTime())) {
      return 'Sin fecha';
    }
    // Se compone por piezas en vez de pedir la cadena entera: el español de
    // Colombia devuelve «15 de sept de 2025», y esos dos «de» se llevan una
    // línea de más en una columna de 150 px sin aportar nada.
    const piezas = new Intl.DateTimeFormat('es-CO', {
      day: 'numeric',
      month: 'short',
      year: 'numeric',
    }).formatToParts(fecha);
    const trozo = (tipo: Intl.DateTimeFormatPartTypes) =>
      piezas.find((pieza) => pieza.type === tipo)?.value ?? '';
    return `${trozo('day')} ${trozo('month').replace('.', '')} ${trozo('year')}`;
  }

  protected iconoDeOds(numero: number): NombreIcono {
    return ICONOS_ODS[numero - 1] ?? 'alerta';
  }

  protected alternarLeyendaOds(): void {
    const seAbrira = !this.leyendaOdsExpandida();
    this.leyendaOdsExpandida.set(seAbrira);
    if (seAbrira && this.vistaEstrecha()) {
      this.leyendaTerritorialExpandida.set(false);
    }
  }

  protected alternarLeyendaTerritorial(): void {
    const seAbrira = !this.leyendaTerritorialExpandida();
    this.leyendaTerritorialExpandida.set(seAbrira);
    if (seAbrira && this.vistaEstrecha()) {
      this.leyendaOdsExpandida.set(false);
    }
  }

  protected ocultarLeyendaOds(): void {
    this.leyendaOdsVisible.set(false);
    this.leyendaOdsExpandida.set(false);
    this.devolverFocoALaTuerca();
  }

  protected ocultarLeyendaTerritorial(): void {
    this.leyendaTerritorialVisible.set(false);
    this.leyendaTerritorialExpandida.set(false);
    this.devolverFocoALaTuerca();
  }

  protected alternarVisibilidadOds(): void {
    const seMostrara = !this.leyendaOdsVisible();
    this.leyendaOdsVisible.set(seMostrara);
    this.leyendaOdsExpandida.set(seMostrara && !this.vistaEstrecha());
  }

  protected alternarVisibilidadTerritorial(): void {
    const seMostrara = !this.leyendaTerritorialVisible();
    this.leyendaTerritorialVisible.set(seMostrara);
    this.leyendaTerritorialExpandida.set(seMostrara && !this.vistaEstrecha());
  }

  /**
   * Escape sale de la pantalla completa, pero solo si no hay algo más encima
   * que cerrar primero: un diálogo abierto se cierra él, y salir del mapa por
   * debajo dejaría a quien pulsó sin entender qué acaba de pasar.
   */
  /**
   * Escape cierra por capas, de lo más reciente a lo más antiguo.
   *
   * <p>Una sola tecla y un solo orden: el diálogo del objetivo, el menú de la
   * tuerca, la ficha del proyecto, el departamento y por último la pantalla
   * completa. Cerrarlo todo de golpe obligaría a rehacer el camino entero por
   * haberse equivocado de sitio una vez.
   *
   * <p><strong>Por qué esto y no el doble clic sobre el departamento.</strong>
   * En un mapa el doble clic <em>ya</em> es acercar, y viene de serie en
   * MapLibre. Engancharle además una deselección rompe un gesto que la gente ya
   * trae aprendido, y obliga al navegador a esperar por si llega el segundo
   * clic: el clic simple —que es el que se usa todo el rato— se vuelve lento.
   * Salir con Escape no le quita el sitio a nada, y la equis de la tarjeta
   * sigue estando para quien va con el ratón.
   */
  protected alSalirConEscape(): void {
    // El diálogo del objetivo tiene su propia trampa de foco y se cierra solo.
    if (this.odsAbierto()) {
      return;
    }
    if (this.configuracionMapaAbierta()) {
      this.configuracionMapaAbierta.set(false);
      return;
    }
    if (this.codigoDetalle()) {
      this.cerrarFicha();
      return;
    }
    if (this.departamentoAbierto()) {
      this.cerrarDepartamento();
      return;
    }
    if (this.pantallaCompleta()) {
      this.alternarPantallaCompleta();
    }
  }

  protected alternarPantallaCompleta(): void {
    const entrando = !this.pantallaCompleta();
    this.pantallaCompleta.set(entrando);
    // Al entrar, los filtros empiezan desplegados: quien amplía el mapa quiere
    // verlo entero, pero esconderle además los filtros sin avisar convierte una
    // ampliación en una pérdida de controles.
    if (!entrando) {
      this.filtrosPlegados.set(false);
    }
    this.configuracionMapaAbierta.set(false);
    // El lienzo cambia de tamaño sin que la ventana lo haga, y MapLibre solo
    // remide cuando se lo dicen: sin esto el mapa se queda dibujado del tamaño
    // anterior, con las gotas fuera de su sitio.
    this.remedirElMapaTrasElCambio();
  }

  protected alternarFiltrosPlegados(): void {
    this.filtrosPlegados.update((plegados) => !plegados);
  }

  /**
   * Espera dos cuadros antes de remedir. Uno no basta: el primero aplica las
   * clases y el segundo es el que ya tiene la maqueta nueva, que es la que hay
   * que medir.
   */
  private remedirElMapaTrasElCambio(): void {
    requestAnimationFrame(() => requestAnimationFrame(() => this.mapa?.resize()));
  }

  /**
   * Devuelve el foco a la tuerca que está en pantalla.
   *
   * <p>Hay dos y solo una existe cada vez: la de la barra de herramientas en la
   * vista normal, y la de debajo de la brújula al ampliar. Volviendo siempre a
   * la primera, cerrar el menú en pantalla completa mandaba el foco a un botón
   * que no está en el DOM, o sea al {@code <body>}.
   */
  private devolverFocoALaTuerca(): void {
    queueMicrotask(() => {
      const tuerca = this.pantallaCompleta() ? this.botonAjustesAmpliado() : this.botonAjustes();
      tuerca?.nativeElement.focus();
    });
  }

  protected alternarConfiguracionMapa(evento: MouseEvent): void {
    evento.stopPropagation();
    this.configuracionMapaAbierta.update((abierta) => !abierta);
  }

  protected detenerCierreConfiguracion(evento: Event): void {
    evento.stopPropagation();
  }

  protected alSalirFocoConfiguracion(evento: FocusEvent): void {
    const panel = evento.currentTarget as HTMLElement;
    const siguiente = evento.relatedTarget;
    if (!(siguiente instanceof Node) || !panel.contains(siguiente)) {
      this.configuracionMapaAbierta.set(false);
    }
  }

  protected cerrarConfiguracionMapa(): void {
    this.configuracionMapaAbierta.set(false);
    this.devolverFocoALaTuerca();
  }

  @HostListener('document:click')
  protected cerrarConfiguracionDesdeFuera(): void {
    this.configuracionMapaAbierta.set(false);
  }

  @HostListener('document:keydown.escape', ['$event'])
  protected cerrarConfiguracionConEscape(evento: Event): void {
    if (!this.configuracionMapaAbierta()) {
      return;
    }
    evento.preventDefault();
    this.configuracionMapaAbierta.set(false);
    this.devolverFocoALaTuerca();
  }

  protected actualizarFiltro(campo: keyof FiltroTerritorial, valor: string): void {
    this.filtro.update((actual) => {
      const copia = { ...actual };
      if (!valor) {
        delete copia[campo];
      } else if (campo === 'ano') {
        copia.ano = Number(valor);
      } else if (campo === 'estado') {
        copia.estado = valor as EstadoProyecto;
      } else if (campo === 'categoriaId') {
        copia.categoriaId = valor;
      } else if (campo === 'grupoId') {
        copia.grupoId = valor;
      } else if (campo === 'municipioId') {
        copia.municipioId = valor;
      }
      return copia;
    });
    // El departamento se queda abierto: filtrar es acotar lo que se está
    // mirando, no salir de ello. La ficha sí se cierra, porque el proyecto que
    // tuviera abierto puede no cumplir el filtro nuevo.
    this.cerrarFicha();
    this.consultar(this.filtro());
  }

  protected seleccionarDepartamento(valor: string): void {
    if (!valor) {
      this.quitarFiltroDepartamental();
      return;
    }
    this.abrirDepartamento(valor);
  }

  protected seleccionarMunicipio(valor: string): void {
    this.actualizarFiltro('municipioId', valor);
  }

  protected limpiarFiltros(): void {
    this.filtro.set({});
    this.limpiarPanelDepartamento();
    this.volverAlEncuadreInicial();
    this.consultar({});
  }

  protected reintentar(): void {
    this.estado.set('cargando');
    this.mensajeError.set('');
    void this.cargarConfiguracion();
    this.consultar(this.filtro());
  }

  /**
   * Pasa el mapa a una de sus dos lecturas, o vuelve al mapa liso.
   *
   * <p>Son <strong>excluyentes</strong>, y ese es el arreglo: antes cada botón
   * llevaba su propia bandera suelta, así que encender uno no apagaba al otro
   * ni cambiaba nada de lo que ya había pintado.
   *
   * <p>Volver a pulsar el modo activo lo apaga: sin esa salida, una vez elegida
   * una lectura no habría forma de ver el territorio sin nada encima.
   */
  protected elegirModoDelMapa(modo: ModoDelMapa): void {
    const siguiente = this.modoDelMapa() === modo ? 'liso' : modo;
    this.modoDelMapa.set(siguiente);

    this.calorActivo.set(siguiente === 'calor');
    this.mapaDepartamental.set(siguiente === 'departamental');

    if (siguiente === 'departamental') {
      void this.cargarLimitesTerritoriales();
    }
  }

  /**
   * Devuelve el mapa a su estado liso. Existe para que las caídas —el calor que
   * falla, los límites que no llegan— apaguen el modo <em>y</em> sus banderas a
   * la vez; tocar solo la bandera dejaba el control encendido sobre un mapa que
   * ya no mostraba nada.
   */
  private apagarModoDelMapa(): void {
    this.modoDelMapa.set('liso');
    this.calorActivo.set(false);
    this.mapaDepartamental.set(false);
  }

  protected alternarCalor(): void {
    if (this.calorDisponible() || this.calorActivo()) {
      this.elegirModoDelMapa('calor');
    }
  }

  /**
   * El mundo entero es una elección que se guarda. Encenderlo pinta la
   * cartografía completa; apagarlo devuelve el velo gris, que es lo que hay al
   * abrir por primera vez.
   */
  protected alternarMundoCompleto(): void {
    this.mundoCompleto.update((completo) => !completo);
    localStorage.setItem(CLAVE_MUNDO_COMPLETO, this.mundoCompleto() ? 'si' : 'no');
  }

  protected alternarMapaDepartamental(): void {
    this.elegirModoDelMapa('departamental');
  }

  private async cargarLimitesTerritoriales(): Promise<void> {
    if (this.limitesTerritoriales() || this.cargandoLimites()) {
      return;
    }
    this.cargandoLimites.set(true);
    this.mensajeLimites.set('');
    try {
      this.limitesTerritoriales.set(await firstValueFrom(this.servicio.limites()));
    } catch (error) {
      // Sin territorio se pierde el velo y el contorno, no la pantalla: el
      // mapa sigue siendo usable con la cartografía de fondo.
      this.mensajeLimites.set(mensajeDeError(error));
      if (this.mapaDepartamental()) {
        this.apagarModoDelMapa();
      }
    } finally {
      this.cargandoLimites.set(false);
    }
  }

  /**
   * Entrar en un departamento desde el propio mapa.
   *
   * <p>Se descarta si en ese punto hay algo dibujado encima. Un marcador se
   * pulsa sobre el territorio de su departamento, así que el mismo clic llega
   * a las dos capas; sin este corte, abrir un proyecto reabriría su
   * departamento a continuación y la ficha recién abierta se perdería.
   */
  protected abrirDepartamentoDesdeElMapa(evento: MapLayerMouseEvent): void {
    const mapa = this.mapa;
    const encima = mapa?.queryRenderedFeatures(evento.point, {
      layers: [...CAPAS_SOBRE_EL_TERRITORIO].filter((capa) => Boolean(mapa?.getLayer(capa))),
    });
    if (encima?.length) {
      return;
    }
    const id = evento.features?.[0]?.properties?.['regionId'];
    if (typeof id !== 'string') {
      return;
    }
    this.abrirDepartamento(id);
  }

  /**
   * Una gota hexagonal no abre una ficha arbitraria: lleva la cámara a su
   * centro y al siguiente tamaño de celda. Esa transición revela el reparto
   * real sin crear marcadores superpuestos ni cambiarles el tamaño.
   */
  private acercarAlHexagono(evento: MapLayerMouseEvent): void {
    const mapa = this.mapa;
    const rasgo = evento.features?.[0];
    if (!mapa || rasgo?.geometry.type !== 'Point') {
      return;
    }
    const resolucion = Number(rasgo.properties?.['resolucion']);
    const [longitud, latitud] = rasgo.geometry.coordinates as [number, number];
    mapa.easeTo({
      center: [longitud, latitud],
      zoom: siguienteZoomHexagonal(Number.isFinite(resolucion) ? resolucion : 0),
      duration: this.movimientoReducido ? 0 : 420,
    });
  }

  /**
   * En el último relevo MapLibre mantiene agrupadas solo las ubicaciones que
   * todavía colisionarían en pantalla. Al pulsarlas calcula el primer zoom en
   * que caben separadas; entonces aparecen en sus coordenadas municipales
   * exactas con el mismo icono.
   */
  private async acercarAlGrupoMunicipal(evento: MapLayerMouseEvent): Promise<void> {
    const mapa = this.mapa;
    const rasgo = evento.features?.[0];
    const clusterId = Number(rasgo?.properties?.['cluster_id']);
    if (!mapa || rasgo?.geometry.type !== 'Point' || !Number.isFinite(clusterId)) {
      return;
    }
    try {
      const fuente = mapa.getSource('municipios-ideario') as GeoJSONSource;
      const zoom = await fuente.getClusterExpansionZoom(clusterId);
      mapa.easeTo({
        center: rasgo.geometry.coordinates as [number, number],
        zoom,
        duration: this.movimientoReducido ? 0 : 420,
      });
    } catch (error) {
      console.error('[mapa-diagnostico:grupo-municipal]', error);
    }
  }

  /**
   * Los pines cercanos son municipales, pero la ficha es la del
   * departamento: pulsar uno entra en el departamento al que pertenece, y su
   * municipio queda como el subtítulo de cada proyecto en la lista.
   */
  private abrirDepartamentoDelMunicipio(evento: MapLayerMouseEvent): void {
    const id = evento.features?.[0]?.properties?.['municipioId'];
    if (typeof id !== 'string') {
      return;
    }
    const municipio = this.respuesta()?.content.find((fila) => fila.municipio.id === id);
    if (municipio) {
      this.abrirDepartamento(municipio.departamento.id);
    }
  }

  /**
   * Entra en un departamento: lo encuadra y pide sus proyectos.
   *
   * <p>Volver a pulsar el que ya está abierto no lo recarga: reencuadra. Quien
   * se ha alejado a mirar otra cosa vuelve a lo suyo sin perder la lista ni la
   * ficha que tuviera abierta.
   */
  protected abrirDepartamento(departamentoId: string): void {
    const region = this.limitesTerritoriales()?.departamentos.find(
      (departamento) => departamento.id === departamentoId,
    );
    if (!region) {
      return;
    }
    this.encuadrarDepartamento(region);
    const yaSeleccionado =
      this.departamentoAbierto()?.id === region.id &&
      this.filtro().departamentoId === region.id &&
      !this.filtro().municipioId;
    if (yaSeleccionado) {
      return;
    }
    this.departamentoAbierto.set(region);
    this.detalle.set(null);
    this.codigoDetalle.set(null);
    this.estadoFicha.set('quieto');
    this.mensajeFicha.set('');
    this.mensajeMarcadores.set('');
    this.mensajeMarcadoresEsError.set(false);
    this.filtro.update((actual) => {
      const siguiente = { ...actual, departamentoId: region.id };
      delete siguiente.municipioId;
      return siguiente;
    });
    this.consultar(this.filtro());
  }

  /**
   * Trae los proyectos del departamento. Ya no acumula páginas: la lista que
   * llamaba a «cargar más» se retiró por repetir entera la de debajo del mapa,
   * y una rama que nadie puede alcanzar es una rama que se va a romper sin que
   * nadie lo note. Si un departamento supera la página, se avisa y se manda a
   * los filtros.
   */
  private pedirProyectosDelDepartamento(departamentoId: string, seleccion: number): void {
    this.proyectos.set([]);
    this.paginaProyectos.set(null);
    this.estadoDepartamento.set('cargando');
    this.mensajeDepartamento.set('');
    this.panelExpandido.set(false);
    this.consultasProyectos.next({ departamentoId, page: 0, seleccion });
  }

  /**
   * Lleva la cámara sobre el departamento, sin cambiar la inclinación ni el
   * rumbo.
   *
   * <p>Espera dos cuadros y vuelve a medir antes de encuadrar. Al entrar en un
   * departamento aparece el panel lateral y el mapa pierde de golpe 370 px de
   * ancho; encuadrando sobre la medida vieja, el departamento acaba centrado
   * detrás del panel y no en lo que queda de mapa.
   */
  private encuadrarDepartamento(region: RegionTerritorial): void {
    const encuadre = encuadreDeRegion(region);
    if (!encuadre) {
      return;
    }
    const aplicar = () => {
      const mapa = this.mapa;
      if (!mapa) {
        return;
      }
      mapa.resize();
      mapa.fitBounds(encuadre, {
        padding: this.vistaEstrecha() ? 24 : 56,
        duration: this.movimientoReducido ? 0 : 520,
      });
    };
    if (typeof requestAnimationFrame !== 'function') {
      aplicar();
      return;
    }
    requestAnimationFrame(() => requestAnimationFrame(aplicar));
  }

  private filtroDelDepartamentoAbierto(abierto: RegionTerritorial | null): FilterSpecification {
    // Sin departamento abierto el contorno no se borra, se queda sin nada que
    // coincidir: así la capa mantiene su sitio en el orden de pintado.
    return ['==', ['get', 'regionId'], abierto?.id ?? ''];
  }

  /**
   * La resolución de las celdas depende del zoom. Los marcadores se consultan
   * siempre porque son la referencia persistente; el calor solo cuando está
   * encendido. El umbral evita una petición por cada pequeño giro de rueda.
   */
  private pedirDatosSiCambioLaEscala(): void {
    const zoom = this.zoomActual();
    if (this.zoomDeAgregados === null || Math.abs(zoom - this.zoomDeAgregados) >= 0.5) {
      this.consultasAgregados.next({ filtro: this.filtro(), zoom });
    }
    if (
      this.calorActivo() &&
      (this.zoomDelCalor === null || Math.abs(zoom - this.zoomDelCalor) >= 0.5)
    ) {
      this.consultasCalor.next({ filtro: this.filtro(), zoom });
    }
  }

  private zoomActual(): number {
    return this.mapa?.getZoom() ?? 6;
  }

  private reconstruirCapasTerritoriales(): void {
    const mapa = this.mapa;
    const fuentes = [
      'municipios-ideario',
      FUENTE_AGREGADOS,
      FUENTE_CALOR,
      FUENTE_LIMITES,
      FUENTE_DEPARTAMENTOS,
      FUENTE_PROYECTOS_DETALLE,
    ];
    if (!mapa || fuentes.some((fuente) => !mapa.getSource(fuente))) {
      return;
    }

    for (const id of [...CAPAS_TERRITORIALES].reverse()) {
      if (mapa.getLayer(id)) {
        mapa.removeLayer(id);
      }
    }

    const mostrarCalor = this.calorActivo() && this.calorDisponible();
    const visibilidadCalor = mostrarCalor ? 'visible' : 'none';
    // Los pines son la referencia estable del dato y persisten en todos los
    // modos. Solo cambia su escala: departamento de lejos, ubicación de cerca.
    const visibilidadGotas = 'visible';
    const detalleDeProyectos = Boolean(this.departamentoAbierto());
    const hayLimites = Boolean(this.limitesTerritoriales());
    // El velo y el contorno del país no son del modo departamental: son el
    // marco de los tres. Por defecto el mundo queda apagado en gris y solo el
    // relleno naranja de los departamentos depende del modo.
    const visibilidadVelo = hayLimites && !this.mundoCompleto() ? 'visible' : 'none';
    const visibilidadPais = hayLimites ? 'visible' : 'none';
    const visibilidadTerritorio = hayLimites && this.mapaDepartamental() ? 'visible' : 'none';
    const capas: Array<FillLayerSpecification | LineLayerSpecification | SymbolLayerSpecification> =
      [
        {
          id: CAPA_VELO_MUNDO,
          type: 'fill',
          source: FUENTE_LIMITES,
          layout: { visibility: visibilidadVelo },
          paint: this.pinturaVelo(),
        },
        {
          id: CAPA_PAIS_BORDE,
          type: 'line',
          source: FUENTE_LIMITES,
          layout: { visibility: visibilidadPais },
          paint: this.pinturaBordePais(),
        },
        {
          id: CAPA_DEPARTAMENTOS,
          type: 'fill',
          source: FUENTE_DEPARTAMENTOS,
          layout: { visibility: visibilidadTerritorio },
          paint: this.pinturaDepartamentos(),
        },
        {
          id: CAPA_DEPARTAMENTOS_BORDE,
          type: 'line',
          source: FUENTE_DEPARTAMENTOS,
          layout: { visibility: visibilidadTerritorio },
          paint: this.pinturaBordeDepartamentos(),
        },
        {
          // Siempre disponible mientras haya territorio, en los tres modos: es la
          // única forma de entrar en un departamento y el mapa abre liso.
          id: CAPA_DEPARTAMENTOS_PULSABLE,
          type: 'fill',
          source: FUENTE_DEPARTAMENTOS,
          layout: { visibility: visibilidadPais },
          paint: untracked(() =>
            pinturaDeDepartamentoPulsable(
              this.colores()?.filete ?? '#000000',
              this.departamentoResaltado(),
            ),
          ),
        },
        {
          id: CAPA_DEPARTAMENTO_ABIERTO,
          type: 'line',
          source: FUENTE_DEPARTAMENTOS,
          filter: untracked(() => this.filtroDelDepartamentoAbierto(this.departamentoAbierto())),
          layout: { visibility: visibilidadPais },
          paint: this.pinturaDepartamentoAbierto(),
        },
        {
          id: CAPA_CALOR,
          type: 'fill',
          source: FUENTE_CALOR,
          layout: { visibility: visibilidadCalor },
          paint: this.pinturaCalor(),
        },
        {
          id: CAPA_CALOR_BORDE,
          type: 'line',
          source: FUENTE_CALOR,
          layout: { visibility: visibilidadCalor },
          paint: this.pinturaBordeCalor(),
        },
        this.iconografiaMapa.capa(
          {
            id: CAPA_GOTAS_DEPARTAMENTOS,
            source: FUENTE_DEPARTAMENTOS,
            visibility: visibilidadGotas,
            maxzoom: ZOOM_RELEVO_DEPARTAMENTAL,
          },
          {
            papel: this.colores()?.papel ?? '#ffffff',
            borde: this.colores()?.filete ?? '#1063f0',
            texto: this.colores()?.texto ?? '#0b1220',
            elegida: this.colores()?.elegida ?? '#b54708',
          },
        ),
        this.iconografiaMapa.capa(
          {
            id: CAPA_GOTAS_HEXAGONALES,
            source: FUENTE_AGREGADOS,
            visibility: visibilidadGotas,
            minzoom: ZOOM_RELEVO_DEPARTAMENTAL,
            maxzoom: detalleDeProyectos ? ZOOM_RELEVO_PROYECTOS : ZOOM_RELEVO_MUNICIPAL,
          },
          {
            papel: this.colores()?.papel ?? '#ffffff',
            borde: this.colores()?.filete ?? '#1063f0',
            texto: this.colores()?.texto ?? '#0b1220',
            elegida: this.colores()?.elegida ?? '#b54708',
          },
        ),
        this.iconografiaMapa.capa(
          {
            id: CAPA_GOTAS_GRUPOS_MUNICIPALES,
            source: 'municipios-ideario',
            visibility: detalleDeProyectos ? 'none' : visibilidadGotas,
            minzoom: ZOOM_RELEVO_MUNICIPAL,
            // El filtro sigue separando la gota agrupada de la suelta —hacen
            // cosas distintas al pulsarlas—, pero **las dos escriben proyectos**.
            filter: ['has', 'point_count'],
          },
          {
            papel: this.colores()?.papel ?? '#ffffff',
            borde: this.colores()?.filete ?? '#1063f0',
            texto: this.colores()?.texto ?? '#0b1220',
            elegida: this.colores()?.elegida ?? '#b54708',
          },
        ),
        this.iconografiaMapa.capa(
          {
            id: CAPA_GOTAS_UBICACIONES,
            source: 'municipios-ideario',
            visibility: detalleDeProyectos ? 'none' : visibilidadGotas,
            minzoom: ZOOM_RELEVO_MUNICIPAL,
            filter: ['!', ['has', 'point_count']],
          },
          {
            papel: this.colores()?.papel ?? '#ffffff',
            borde: this.colores()?.filete ?? '#1063f0',
            texto: this.colores()?.texto ?? '#0b1220',
            elegida: this.colores()?.elegida ?? '#b54708',
          },
        ),
        this.iconografiaMapa.capa(
          {
            id: CAPA_GOTAS_PROYECTOS,
            source: FUENTE_PROYECTOS_DETALLE,
            visibility: detalleDeProyectos ? visibilidadGotas : 'none',
            minzoom: ZOOM_RELEVO_PROYECTOS,
            // Cuáles están elegidos, vengan de donde vengan: del clic en el
            // mapa, de la lista de un objetivo o de la bandeja. Todas las vías
            // escriben la misma selección, así que el resaltado es uno solo.
            elegidas: this.codigosSeleccionados(),
            clavesAbiertas: this.clavesDeGruposElegidos(),
          },
          {
            papel: this.colores()?.papel ?? '#ffffff',
            borde: this.colores()?.filete ?? '#1063f0',
            texto: this.colores()?.texto ?? '#0b1220',
            elegida: this.colores()?.elegida ?? '#b54708',
          },
        ),
      ];
    for (const capa of capas) {
      mapa.addLayer(capa);
    }
  }

  /**
   * Si la fotografía no llega, la ficha se queda sin ella y sigue leyéndose.
   * Un marco roto arriba del todo hace dudar del resto de los datos.
   */
  protected descartarFotoDeZona(): void {
    this.detalle.update((actual) => (actual ? { ...actual, fotoZona: null } : actual));
  }

  /**
   * Abre la ficha de un proyecto, venga del mapa o de la lista. Es el mismo
   * gesto en los dos sitios y deja el mismo resultado, que es lo que permite
   * que la selección se vea a la vez en el mapa y en la lista.
   */
  /**
   * Añade el proyecto a la selección —si no estaba— y lo abre.
   *
   * <p>No sustituye: todo lo elegido se acumula en la misma tira. Para los que
   * ya están, solo cambia cuál se lee, que es lo que se espera de «abrir».
   */
  protected abrirDetalle(codigo: string): void {
    if (!this.codigosSeleccionados().includes(codigo)) {
      this.seleccionados.update((actuales) => [...actuales, this.instantanea(codigo)]);
    }
    this.cargarFicha(codigo);
  }

  /**
   * Añade el proyecto a la comparación, o lo saca si ya estaba.
   *
   * <p>Es lo que hace Control + clic, y alternar —no solo añadir— es lo que
   * permite deshacer con el mismo gesto sin buscar la equis del bloque.
   */
  protected alternarEnLaSeleccion(codigo: string): void {
    if (this.codigosSeleccionados().includes(codigo)) {
      this.quitarDeLaSeleccion(codigo);
      return;
    }
    this.seleccionados.update((actuales) => [...actuales, this.instantanea(codigo)]);
    this.cargarFicha(codigo);
  }

  /**
   * Abre la lista de los proyectos que comparten una coordenada.
   *
   * <p>No se guarda la lista dentro de la gota: los proyectos ya están cargados,
   * así que se vuelven a filtrar por la misma clave con la que se agruparon. Un
   * dato duplicado en la propiedad de la gota se paga en cada redibujado y se
   * desincroniza en cuanto una de las dos partes cambie de redondeo.
   */
  protected abrirPuntoConVarios(clave: string): void {
    const enElPunto = proyectosConClave(this.proyectos(), clave);
    if (enElPunto.length < 2) {
      return;
    }
    /*
     * Los proyectos de la gota entran en LA MISMA tira que todo lo demás, y se
     * SUMAN a lo que ya hubiera.
     *
     * <p>Antes tenían una tira propia, debajo de la acción de la ficha, y el
     * resultado eran dos tiras idénticas en la misma columna haciendo lo mismo.
     * Dos veces el mismo control obliga a mirar las dos para saber en cuál está
     * lo que se busca.
     *
     * <p>Y se suman porque la selección es una cesta: once de una ubicación más
     * dos de otra son trece en la misma tira. Pulsar una gota es meter en la
     * cesta lo que hay debajo, sea uno o sean once.
     */
    const yaEstabanSet = new Set(this.codigosSeleccionados());
    // Si el grupo entero ya estaba —vengan de donde vengan las demás piezas de
    // la tira—, el gesto es sacarlo: mismo clic para poner y para quitar, igual
    // que con la gota de un solo proyecto.
    if (enElPunto.every((proyecto) => yaEstabanSet.has(proyecto.codigo))) {
      this.quitarVarios(enElPunto.map((proyecto) => proyecto.codigo));
      return;
    }
    const nuevos = enElPunto.filter((proyecto) => !yaEstabanSet.has(proyecto.codigo));
    this.seleccionados.update((actuales) => [
      ...actuales,
      ...nuevos.map((proyecto) => this.instantaneaDe(proyecto)),
    ]);
    // El primero de los nuevos se abre. Enseñar once fichas cerradas obliga a un
    // clic más para ver cualquier cosa, y la tira sigue delante para cambiar de
    // página.
    this.cargarFicha(nuevos[0].codigo);
  }

  /**
   * Saca varios de golpe. Es lo que hace volver a pulsar una gota juntada, y no
   * puede hacerse con {@link quitarDeLaSeleccion} en bucle: cada pasada
   * reabriría una ficha vecina para acabar cerrándola en la siguiente.
   */
  private quitarVarios(codigos: readonly string[]): void {
    const despues = this.seleccionados().filter(
      (proyecto) => !codigos.includes(proyecto.codigo),
    );
    this.seleccionados.set(despues);
    if (!codigos.includes(this.codigoDetalle() ?? '')) {
      return;
    }
    if (!despues.length) {
      this.cerrarFicha();
      return;
    }
    this.cargarFicha(despues[despues.length - 1].codigo);
  }

  /**
   * Trae al frente un proyecto que ya está en la bandeja. No toca el conjunto:
   * solo cambia cuál se está leyendo debajo.
   */
  protected activarDeLaBandeja(codigo: string): void {
    if (this.codigoDetalle() === codigo) {
      return;
    }
    this.cargarFicha(codigo);
  }

  /**
   * Saca un proyecto de la comparación.
   *
   * <p>Si era el que estaba abierto, se abre el vecino en vez de quedarse el
   * panel en blanco: la bandeja sigue teniendo proyectos y no enseñar ninguno
   * sería un estado que nadie pidió. Y si era el último, se cierra la ficha
   * entera, que es lo que significa una bandeja vacía.
   */
  protected quitarDeLaSeleccion(codigo: string): void {
    const antes = this.seleccionados();
    const indice = antes.findIndex((proyecto) => proyecto.codigo === codigo);
    if (indice < 0) {
      return;
    }
    const despues = antes.filter((proyecto) => proyecto.codigo !== codigo);
    this.seleccionados.set(despues);
    if (this.codigoDetalle() !== codigo) {
      return;
    }
    if (!despues.length) {
      this.cerrarFicha();
      return;
    }
    this.cargarFicha(despues[Math.min(indice, despues.length - 1)].codigo);
  }

  /**
   * Lo que la bandeja necesita saber de un proyecto, copiado en el momento de
   * elegirlo.
   *
   * <p>Puede no estar en la lista cargada: el diálogo de un objetivo trae su
   * propia lista y el panel va paginado, así que se puede elegir un proyecto que
   * esta página no tiene. En ese caso se guarda el hueco y {@link cargarFicha}
   * lo rellena en cuanto llega la ficha —ver `reconciliarInstantanea`—, que es
   * mejor que negar la selección por un dato que está en camino.
   */
  private instantanea(codigo: string): ProyectoSeleccionado {
    const cargado =
      this.proyectos().find((fila) => fila.codigo === codigo) ??
      this.resultados().find((fila) => fila.codigo === codigo);
    return cargado
      ? this.instantaneaDe(cargado)
      : {
          codigo,
          titulo: 'Abriendo la ficha…',
          estado: null,
          municipio: '',
          departamento: '',
        };
  }

  private instantaneaDe(proyecto: ProyectoEnMapa): ProyectoSeleccionado {
    return {
      codigo: proyecto.codigo,
      titulo: proyecto.titulo,
      estado: proyecto.estado,
      municipio: proyecto.municipio.nombre,
      departamento: proyecto.departamento,
    };
  }

  /**
   * Corrige el bloque con lo que dice la ficha ya cargada. Sirve para el hueco
   * de {@link instantanea} y también para que un título cambiado en el servidor
   * no se quede viejo en la bandeja.
   */
  private reconciliarInstantanea(detalle: DetalleProyectoMapa): void {
    this.seleccionados.update((actuales) =>
      actuales.map((proyecto) =>
        proyecto.codigo === detalle.codigo
          ? {
              codigo: detalle.codigo,
              titulo: detalle.titulo,
              estado: detalle.estado,
              municipio: detalle.ubicacion?.municipio.nombre ?? proyecto.municipio,
              departamento: detalle.ubicacion?.departamento.nombre ?? proyecto.departamento,
            }
          : proyecto,
      ),
    );
  }

  /** Pide la ficha y la deja abierta. No decide nada sobre el conjunto. */
  private cargarFicha(codigo: string): void {
    this.codigoDetalle.set(codigo);
    // Lo que se acaba de pedir se ve entero. Abrir un proyecto y que la ficha
    // apareciera plegada sería no haberlo abierto.
    this.fichaExpandida.set('proyecto');
    this.detalle.set(null);
    this.mensajeFicha.set('');
    this.estadoFicha.set('cargando');
    this.panelExpandido.set(true);
    this.consultasDetalle.next({ codigo, seleccion: ++this.seleccionFicha });
    this.acercarSiQuedaFuera(codigo);
  }

  /**
   * Si el proyecto elegido en la lista cae fuera de la vista, se trae la cámara
   * a él. Solo se desplaza —el zoom no se toca— y solo cuando hace falta: mover
   * el mapa en cada clic de la lista desorienta a quien está comparando dos que
   * ya ve juntos.
   */
  private acercarSiQuedaFuera(codigo: string): void {
    const mapa = this.mapa;
    const proyecto = this.proyectos().find((fila) => fila.codigo === codigo);
    if (!mapa || !proyecto) {
      return;
    }
    const posicion: [number, number] = [proyecto.municipio.longitud, proyecto.municipio.latitud];
    if (mapa.getBounds().contains(posicion)) {
      return;
    }
    mapa.easeTo({ center: posicion, duration: this.movimientoReducido ? 0 : 420 });
  }

  protected reintentarFicha(): void {
    const codigo = this.codigoDetalle();
    if (!codigo) {
      return;
    }
    this.mensajeFicha.set('');
    this.estadoFicha.set('cargando');
    this.consultasDetalle.next({ codigo, seleccion: ++this.seleccionFicha });
  }

  protected reintentarDepartamento(): void {
    const departamento = this.departamentoAbierto();
    if (departamento) {
      this.pedirProyectosDelDepartamento(departamento.id, ++this.seleccionPanel);
    }
  }

  protected reintentarIndicadoresZona(): void {
    this.estadoIndicadoresZona.set('cargando');
    this.mensajeIndicadoresZona.set('');
    this.consultasIndicadoresZona.next(this.filtro());
  }

  /**
   * Cierra solo la ficha de arriba. La del departamento se queda con su lista
   * intacta: ya no hay que volver a pedirla porque nunca se fue.
   */
  protected cerrarFicha(): void {
    this.seleccionFicha += 1;
    this.detalle.set(null);
    this.codigoDetalle.set(null);
    this.estadoFicha.set('quieto');
    this.mensajeFicha.set('');
    // Y con ella la comparación entera: la equis de la cabecera cierra lo que
    // hay debajo, y lo que hay debajo son todos los elegidos. Para quitar uno
    // solo está su propia equis en el bloque.
    this.seleccionados.set([]);
  }

  /** Sale del departamento y devuelve la cámara al Caribe entero. */
  protected cerrarDepartamento(): void {
    this.odsAbierto.set(null);
    this.quitarFiltroDepartamental();
  }

  private quitarFiltroDepartamental(): void {
    this.filtro.update((actual) => {
      const siguiente = { ...actual };
      delete siguiente.departamentoId;
      delete siguiente.municipioId;
      return siguiente;
    });
    this.limpiarPanelDepartamento();
    this.volverAlEncuadreInicial();
    this.consultar(this.filtro());
  }

  private limpiarPanelDepartamento(): void {
    this.seleccionPanel += 1;
    this.cerrarFicha();
    this.ignorarClickDelAsa = false;
    this.panelExpandido.set(false);
    this.alturaTemporalPanel.set(null);
    this.departamentoAbierto.set(null);
    this.departamentoResaltado.set(null);
    this.proyectos.set([]);
    this.paginaProyectos.set(null);
    this.estadoDepartamento.set('quieto');
    this.mensajeDepartamento.set('');
    this.mensajeMarcadores.set('');
    this.mensajeMarcadoresEsError.set(false);
  }

  private volverAlEncuadreInicial(): void {
    if (!this.mapa) {
      return;
    }
    this.mapa.fitBounds(this.limitesDeEncuadreInicial(), {
      padding: 32,
      duration: this.movimientoReducido ? 0 : 520,
    });
  }

  protected alternarExpansionPanel(): void {
    if (this.ignorarClickDelAsa) {
      this.ignorarClickDelAsa = false;
      return;
    }
    this.panelExpandido.update((expandido) => !expandido);
  }

  /**
   * La plantilla de columnas de la tarjeta, cuando el usuario ha decidido el
   * ancho.
   *
   * <p>Se escribe en línea y solo entonces: la tarjeta tiene reglas de rejilla
   * para la vista estrecha —donde el panel pasa a ir debajo del mapa— y un estilo
   * en línea les ganaría siempre, dejando un panel de 420 px en un teléfono. Por
   * eso devuelve `null` mientras no haya nada que imponer.
   */
  protected readonly plantillaDeColumnas = computed(() => {
    const ancho = this.anchoPanel();
    if (!ancho || !this.pantallaCompleta() || this.vistaEstrecha()) {
      return null;
    }
    return `minmax(0, 1fr) ${ancho}px`;
  });

  /**
   * El acordeón solo entra cuando hay dos fichas y no caben: con el proyecto
   * cerrado, el departamento tiene la columna entera y no hay nada que elegir.
   */
  protected readonly hayAcordeon = computed(
    () => !this.pantallaCompleta() && !!this.codigoDetalle(),
  );
  protected readonly proyectoPlegado = computed(
    () => this.hayAcordeon() && this.fichaExpandida() === 'departamento',
  );
  protected readonly departamentoPlegado = computed(
    () => this.hayAcordeon() && this.fichaExpandida() === 'proyecto',
  );

  protected expandirFicha(cual: 'proyecto' | 'departamento'): void {
    this.fichaExpandida.set(cual);
  }

  /** El ancho que enseña el asa a quien la maneja con el teclado. */
  protected readonly anchoActualDelPanel = computed(
    () => this.anchoPanel() ?? ANCHO_PANEL_POR_DEFECTO,
  );

  /** Si el asa está agarrada ahora mismo. Solo entonces se confirma el imán. */
  protected readonly arrastrandoElAncho = signal(false);

  private arrastreDeAncho: { origen: number; desde: number } | null = null;
  private remedidaPedida = false;

  /**
   * Agarrar el canto del panel y llevarlo.
   *
   * <p>Aquí SÍ se captura el puntero desde el principio, al contrario que en el
   * carrusel: el asa no tiene ninguna acción de clic que se pueda estropear, y
   * sin captura el arrastre se corta en cuanto el ratón entra en el lienzo del
   * mapa —que es justo la dirección en la que se ensancha—.
   */
  protected iniciarArrastreDeAncho(evento: PointerEvent): void {
    if (evento.button !== 0) {
      return;
    }
    evento.preventDefault();
    this.arrastreDeAncho = { origen: evento.clientX, desde: this.anchoActualDelPanel() };
    this.arrastrandoElAncho.set(true);
    (evento.target as HTMLElement).setPointerCapture(evento.pointerId);
  }

  protected seguirArrastreDeAncho(evento: PointerEvent): void {
    const arrastre = this.arrastreDeAncho;
    if (!arrastre) {
      return;
    }
    // El asa está en el canto IZQUIERDO del panel: tirar hacia la izquierda lo
    // ensancha, así que el signo va invertido respecto al ratón.
    //
    // Y el recorrido del ratón se DIVIDE por el zoom de la aplicación, que se
    // dibuja al 80 %. Sin eso se están sumando dos unidades distintas: el ancho
    // del panel está en píxeles de CSS y `clientX` viene en píxeles de pantalla,
    // así que 120 px de arrastre movían el canto 96 y el asa se iba quedando
    // atrás del cursor. Medido en Chrome: el panel pasaba de 336 a 432 px reales
    // cuando el ratón había recorrido 120.
    const recorrido = (arrastre.origen - evento.clientX) / this.zoomDeLaAplicacion();
    this.fijarAnchoDelPanel(arrastre.desde + recorrido);
  }

  /**
   * A qué escala se dibuja la aplicación. Se lee del documento y no de una
   * constante porque el zoom es una decisión del sistema de diseño que puede
   * cambiar; leerlo cuesta una consulta al empezar cada arrastre.
   */
  private zoomDeLaAplicacion(): number {
    if (typeof getComputedStyle !== 'function') {
      return 1;
    }
    const declarado = Number.parseFloat(getComputedStyle(document.documentElement).zoom);
    return Number.isFinite(declarado) && declarado > 0 ? declarado : 1;
  }

  protected terminarArrastreDeAncho(evento: PointerEvent): void {
    if (!this.arrastreDeAncho) {
      return;
    }
    const asa = evento.target as HTMLElement;
    if (asa.hasPointerCapture(evento.pointerId)) {
      asa.releasePointerCapture(evento.pointerId);
    }
    this.arrastreDeAncho = null;
    this.arrastrandoElAncho.set(false);
  }

  /**
   * El asa también se maneja con el teclado, y no es un adorno: es la única vía
   * sin ratón. Las flechas mueven de dieciséis en dieciséis —un píxel por
   * pulsación serían veinte pulsaciones para ver algo— e Inicio devuelve la
   * medida de siempre, que es lo que hace el doble clic con el ratón.
   */
  protected alTeclearEnElAsaDeAncho(evento: KeyboardEvent): void {
    const paso = 16;
    if (evento.key === 'ArrowLeft') {
      this.fijarAnchoDelPanel(this.anchoActualDelPanel() + paso);
    } else if (evento.key === 'ArrowRight') {
      this.fijarAnchoDelPanel(this.anchoActualDelPanel() - paso);
    } else if (evento.key === 'Home') {
      this.devolverAnchoDelPanel();
    } else {
      return;
    }
    evento.preventDefault();
  }

  /** Doble clic en el asa: vuelta a la medida de siempre. */
  protected devolverAnchoDelPanel(): void {
    this.anchoPanel.set(null);
    this.remedirElMapaEnCuantoSePueda();
  }

  private fijarAnchoDelPanel(bruto: number): void {
    // El mapa no puede bajar de la mitad de la ventana. La mitad se mide en
    // píxeles de PANTALLA y el ancho del panel está en píxeles de CSS, así que
    // hay que traer la ventana a la misma unidad antes de partirla.
    const mitadDeLaVentana =
      typeof innerWidth === 'number'
        ? Math.round(innerWidth / this.zoomDeLaAplicacion() / 2)
        : ANCHO_PANEL_MAXIMO;
    const tope = Math.min(ANCHO_PANEL_MAXIMO, mitadDeLaVentana);
    const acotado = Math.round(
      Math.min(Math.max(bruto, ANCHO_PANEL_MINIMO), Math.max(tope, ANCHO_PANEL_MINIMO)),
    );
    // Dentro de la franja del imán el ancho se queda CLAVADO en la medida de
    // siempre. No es un redondeo: es lo que hace que volver a lo normal no exija
    // puntería, igual que el marcador de un editor de vídeo.
    this.anchoPanel.set(
      Math.abs(acotado - ANCHO_PANEL_POR_DEFECTO) < IMAN_DEL_PANEL
        ? ANCHO_PANEL_POR_DEFECTO
        : acotado,
    );
    this.remedirElMapaEnCuantoSePueda();
  }

  /**
   * MapLibre solo remide cuando se lo dicen, y durante un arrastre se lo dirían
   * cien veces por segundo. Se junta todo en el siguiente cuadro: una remedida
   * por fotograma es exactamente lo que se ve.
   */
  private remedirElMapaEnCuantoSePueda(): void {
    if (this.remedidaPedida) {
      return;
    }
    this.remedidaPedida = true;
    requestAnimationFrame(() => {
      this.remedidaPedida = false;
      this.mapa?.resize();
    });
  }

  protected iniciarArrastrePanel(evento: PointerEvent): void {
    if (typeof innerWidth !== 'number' || innerWidth > 1040) {
      return;
    }
    const asa = evento.currentTarget as HTMLElement;
    this.inicioArrastrePanel = evento.clientY;
    this.alturaInicialPanel = asa.parentElement?.getBoundingClientRect().height ?? 0;
    this.ignorarClickDelAsa = false;
    asa.setPointerCapture(evento.pointerId);
  }

  protected moverArrastrePanel(evento: PointerEvent): void {
    if (this.inicioArrastrePanel === null || typeof innerHeight !== 'number') {
      return;
    }
    const desplazamiento = evento.clientY - this.inicioArrastrePanel;
    if (Math.abs(desplazamiento) > 6) {
      this.ignorarClickDelAsa = true;
    }
    const minima = Math.min(260, innerHeight * 0.4);
    const maxima = innerHeight * 0.82;
    this.alturaTemporalPanel.set(
      Math.min(maxima, Math.max(minima, this.alturaInicialPanel - desplazamiento)),
    );
  }

  protected terminarArrastrePanel(evento: PointerEvent): void {
    if (this.inicioArrastrePanel === null) {
      return;
    }
    const desplazamiento = evento.clientY - this.inicioArrastrePanel;
    const estabaExpandido = this.panelExpandido();
    this.limpiarArrastrePanel(evento);
    if (desplazamiento < -40) {
      this.panelExpandido.set(true);
    } else if (desplazamiento > 110 && !estabaExpandido) {
      this.cerrarDepartamento();
    } else if (desplazamiento > 40) {
      this.panelExpandido.set(false);
    }
  }

  protected cancelarArrastrePanel(evento: PointerEvent): void {
    this.limpiarArrastrePanel(evento);
    this.ignorarClickDelAsa = false;
  }

  protected etiquetaTramo(desde: number, hasta: number | null): string {
    if (hasta === null) return `${desde} o más proyectos`;
    if (desde === hasta) return `${desde} ${desde === 1 ? 'proyecto' : 'proyectos'}`;
    return `${desde} a ${hasta} proyectos`;
  }

  /**
   * Traduce un proyecto del mapa a la fila compartida del repositorio.
   *
   * <p>La lista de aquí y la del repositorio abierto enseñaban lo mismo con dos
   * marcados copiados. Ahora las dos usan `app-fila-proyecto` y esta pantalla
   * solo aporta lo suyo: el territorio ya compuesto y a dónde lleva cada fila,
   * que no es el mismo destino dentro del panel que fuera de él.
   */
  protected filaDe(proyecto: ProyectoEnMapa): ProyectoEnFila {
    return {
      titulo: proyecto.titulo,
      territorio: `${proyecto.municipio.nombre}, ${proyecto.departamento}`,
      tipo: proyecto.tipo,
      categoria: proyecto.categoria?.nombre ?? null,
      resumen: proyecto.resumen,
      autor: proyecto.autor,
      ano: proyecto.ano,
      // La insignia se pinta en las dos caras. Fuera dirá siempre «publicado»
      // —la frontera de lectura del servidor solo devuelve `publication_visible`
      // a una sesión anónima— pero esa redundancia es preferible a que la misma
      // pantalla enseñe columnas distintas según quién mire: quien conoce el
      // mapa por dentro no tiene que reaprenderlo por fuera.
      estado: proyecto.estado,
      ods: proyecto.ods ?? [],
      documento: proyecto.documento ?? null,
      ruta: this.rutaDeResultado(proyecto),
    };
  }

  /**
   * Un proyecto publicado se abre en su ficha pública; el resto, en la
   * administrativa.
   *
   * <p>El destino de lo no publicado depende de quién mira. La frontera de
   * lectura del servidor le enseña a un autor <strong>sus propios</strong>
   * proyectos sin publicar, y antes esos enlazaban a la ficha administrativa:
   * el estudiante o el profesor acababa en una pantalla que el backend le
   * niega con un 403. Ahora cada cara declara su destino en los datos de ruta.
   *
   * <p>En la cara abierta no hay destino ni hace falta: a una sesión anónima
   * el servidor solo le devuelve proyectos con `publication_visible`, derivado
   * de `status = 'publicado'`, así que la primera rama siempre resuelve.
   */
  private rutaDeResultado(proyecto: ProyectoEnMapa): readonly unknown[] | null {
    return this.resolverRutaDeProyecto(proyecto);
  }

  protected rutaDeFicha(proyecto: DetalleProyectoMapa): readonly unknown[] | null {
    return this.resolverRutaDeProyecto(proyecto);
  }

  protected etiquetaDeFicha(proyecto: DetalleProyectoMapa): string {
    if (proyecto.estado === 'publicado') {
      return 'Abrir ficha pública';
    }
    if (this.fichaPrivada === 'admin') {
      return 'Abrir ficha administrativa';
    }
    if (this.fichaPrivada === 'autor' && this.esProyectoDeEstudianteAjeno(proyecto.autorId)) {
      return 'Revisar proyecto del estudiante';
    }
    return 'Abrir mi proyecto';
  }

  private resolverRutaDeProyecto(proyecto: {
    id: string;
    codigo: string;
    estado: EstadoProyecto;
    autorId?: string | null;
  }): readonly unknown[] | null {
    if (proyecto.estado === 'publicado') {
      return [this.basePublica, proyecto.codigo];
    }
    if (this.fichaPrivada === 'admin') {
      return ['/admin/proyectos', proyecto.id];
    }
    if (this.fichaPrivada === 'autor') {
      if (this.esProyectoDeEstudianteAjeno(proyecto.autorId)) {
        return ['/autor/validacion', proyecto.id];
      }
      return ['/autor/proyectos', proyecto.id, 'editar'];
    }
    return null;
  }

  private esProyectoDeEstudianteAjeno(autorId?: string | null): boolean {
    const usuario = this.sesion?.usuario();
    if (!usuario || usuario.rol !== 'profesor' || !autorId) {
      return false;
    }
    return String(autorId) !== String(usuario.id);
  }

  protected abrirFichaOds(ods: ConteoOdsAgregado): void {
    this.odsAbierto.set(ods);
  }

  protected cerrarFichaOds(): void {
    this.odsAbierto.set(null);
  }

  /**
   * Desde la lista del objetivo se salta a la ficha del proyecto, y el diálogo
   * se cierra. Dejarlo abierto taparía justo lo que se acaba de pedir.
   */
  protected abrirProyectoDesdeOds(codigo: string): void {
    this.odsAbierto.set(null);
    this.abrirDetalle(codigo);
  }

  private enlazarMapa(mapa: MapLibreMap): void {
    if (this.mapa === mapa) {
      return;
    }
    this.desenlazarMapa();
    this.mapa = mapa;
    mapa.on('style.load', this.alCargarEstilo);
    mapa.on('styledata', this.alCambiarDatosDelEstilo);
    mapa.on('idle', this.alQuedarMapaEnReposo);
    // Por si el estilo ya estaba interpretado antes de llegar aquí.
    this.prepararEstiloMapa();
  }

  private enlazarInteraccionesMapa(): void {
    const mapa = this.mapa;
    if (!mapa || this.interaccionesMapaEnlazadas) {
      return;
    }
    mapa.on('click', [...CAPAS_PROYECTO], this.alSeleccionarPuntoConVarios);
    mapa.on('click', [...CAPAS_MUNICIPIO], this.alSeleccionarMunicipio);
    mapa.on('click', [...CAPAS_PROYECTO], this.alSeleccionarProyecto);
    mapa.on('click', [...CAPAS_GRUPOS_MUNICIPALES], this.alSeleccionarGrupoMunicipal);
    mapa.on('click', [...CAPAS_HEXAGONALES], this.alSeleccionarHexagono);
    mapa.on('click', [...CAPAS_DEPARTAMENTO], this.alPulsarDepartamento);
    mapa.on('mousemove', [...CAPAS_DEPARTAMENTO], this.alEntrarEnDepartamento);
    mapa.on('mouseleave', [...CAPAS_DEPARTAMENTO], this.alSalirDeDepartamento);
    mapa.on('mouseenter', [...CAPAS_INTERACTIVAS], this.alEntrarEnDato);
    mapa.on('mouseleave', [...CAPAS_INTERACTIVAS], this.alSalirDeDato);
    mapa.on('zoomend', this.alTerminarZoom);
    mapa.on('rotate', this.alGirarElMapa);
    this.interaccionesMapaEnlazadas = true;
  }

  private esFuenteBase(sourceId: string, mapa: MapLibreMap): boolean {
    const configuracion = this.configuracion();
    const propias = [
      'municipios-ideario',
      FUENTE_AGREGADOS,
      FUENTE_CALOR,
      FUENTE_LIMITES,
      FUENTE_DEPARTAMENTOS,
      FUENTE_PROYECTOS_DETALLE,
    ];
    if (propias.includes(sourceId)) {
      return false;
    }
    return Object.hasOwn(mapa.getStyle().sources ?? {}, sourceId);
  }

  /**
   * Reparte el montaje del estilo entre quien depende de la red ajena y quien
   * no.
   *
   * <p>Las capas de Ideario van <strong>primero</strong> y en su propio
   * intento: sus datos salen de nuestro backend y no necesitan una sola tesela
   * del mapa base, así que no tienen por qué caer con él. Antes iban juntas, y
   * bastaba que el relieve fallara para quedarse sin departamentos, sin calor y
   * sin proyectos.
   */
  private prepararEstiloMapa(): void {
    const mapa = this.mapa;
    if (!mapa || !this.colores() || !this.admiteCapas(mapa)) {
      return;
    }
    this.prepararCapasDeIdeario(mapa);
  }

  /**
   * ¿Admite ya el mapa fuentes y capas nuevas?
   *
   * <p>Se le pregunta al propio MapLibre en lugar de confiar solo en los
   * eventos, porque los dos fallan por su cuenta: un `style.load` emitido antes
   * de que nos suscribiéramos se pierde para siempre, y `load` no llega
   * mientras el mapa base no termine de cargar. Colgar el montaje de esas dos
   * casualidades es lo que dejaba el mapa sin capas.
   *
   * <p>`getStyle()` solo devuelve la hoja cuando ya está interpretada, que es
   * exactamente la pregunta.
   */
  private admiteCapas(mapa: MapLibreMap): boolean {
    if (this.estiloInterpretado) {
      return true;
    }
    try {
      this.estiloInterpretado = !!mapa.getStyle()?.layers;
    } catch {
      this.estiloInterpretado = false;
    }
    return this.estiloInterpretado;
  }

  /**
   * Las fuentes y capas propias.
   *
   * <p>Solo exige que el estilo esté <em>interpretado</em>, que es el momento
   * en que MapLibre admite `addSource` y `addLayer`. Exigir `isStyleLoaded()`
   * —como se hacía— es otra cosa: esa comprobación pide además que todas las
   * teselas hayan terminado de cargar, y en el instante de `style.load` eso es
   * falso siempre. El montaje solo se salvaba de rebote, cuando el mapa llegaba
   * a `idle`; si el mapa base se atascaba, ese momento no llegaba nunca y aquí
   * no se añadía nada.
   */
  private prepararCapasDeIdeario(mapa: MapLibreMap): void {
    try {
      if (!mapa.getSource('municipios-ideario')) {
        mapa.addSource('municipios-ideario', {
          type: 'geojson',
          data: this.geojson(),
          // El radio y el zoom son de esta pantalla; **cómo se cuenta lo
          // agrupado no**, y por eso sale de la iconografía compartida. Aquí se
          // declaraba a mano y sin `clusterProperties`, así que una gota que
          // juntaba tres municipios escribía «3» en vez de la suma de sus
          // proyectos.
          ...this.iconografiaMapa.agrupacion({ radio: 32, zoomMaximo: 20 }),
        });
      }
      const vacio: FeatureCollection = { type: 'FeatureCollection', features: [] };
      for (const fuente of [
        FUENTE_AGREGADOS,
        FUENTE_CALOR,
        FUENTE_DEPARTAMENTOS,
        FUENTE_LIMITES,
        FUENTE_PROYECTOS_DETALLE,
      ]) {
        if (!mapa.getSource(fuente)) {
          mapa.addSource(fuente, { type: 'geojson', data: vacio });
        }
      }
      const colores = this.colores();
      if (!colores) {
        return;
      }
      this.iconografiaMapa.registrar(mapa, {
        papel: colores.papel,
        borde: colores.filete,
        texto: colores.texto,
        elegida: colores.elegida,
      });
      this.reconstruirCapasTerritoriales();
      this.enlazarInteraccionesMapa();
      this.revisionMapa.update((revision) => revision + 1);
    } catch (error) {
      console.error('[mapa-diagnostico:capas]', error);
      this.fuenteBaseLista = false;
      this.cancelarTimeoutCargaMapa();
      this.estadoBaseMapa.set('error');
      this.mensajeBaseMapa.set(
        'La cartografía respondió, pero no fue posible preparar sus capas. Reintenta para reconstruirla.',
      );
    }
  }

  private desenlazarMapa(): void {
    const mapa = this.mapa;
    this.estiloInterpretado = false;
    if (!mapa) {
      return;
    }
    mapa.off('style.load', this.alCargarEstilo);
    mapa.off('styledata', this.alCambiarDatosDelEstilo);
    mapa.off('idle', this.alQuedarMapaEnReposo);
    if (this.interaccionesMapaEnlazadas) {
      mapa.off('click', [...CAPAS_PROYECTO], this.alSeleccionarPuntoConVarios);
      mapa.off('click', [...CAPAS_MUNICIPIO], this.alSeleccionarMunicipio);
      mapa.off('click', [...CAPAS_PROYECTO], this.alSeleccionarProyecto);
      mapa.off('click', [...CAPAS_GRUPOS_MUNICIPALES], this.alSeleccionarGrupoMunicipal);
      mapa.off('click', [...CAPAS_HEXAGONALES], this.alSeleccionarHexagono);
      mapa.off('click', [...CAPAS_DEPARTAMENTO], this.alPulsarDepartamento);
      mapa.off('mousemove', [...CAPAS_DEPARTAMENTO], this.alEntrarEnDepartamento);
      mapa.off('mouseleave', [...CAPAS_DEPARTAMENTO], this.alSalirDeDepartamento);
      mapa.off('mouseenter', [...CAPAS_INTERACTIVAS], this.alEntrarEnDato);
      mapa.off('mouseleave', [...CAPAS_INTERACTIVAS], this.alSalirDeDato);
      mapa.off('zoomend', this.alTerminarZoom);
      mapa.off('rotate', this.alGirarElMapa);
      this.interaccionesMapaEnlazadas = false;
    }
    this.mapa = null;
  }

  private programarTimeoutCargaMapa(): void {
    if (this.temporizadorCargaMapa !== null || this.estadoBaseMapa() === 'datos') {
      return;
    }
    this.temporizadorCargaMapa = setTimeout(() => {
      this.temporizadorCargaMapa = null;
      if (this.estadoBaseMapa() === 'datos') {
        return;
      }
      if (this.activarCartografiaRespaldo()) {
        return;
      }
      this.estadoBaseMapa.set('error');
      this.mensajeBaseMapa.set(
        'La cartografía base está tardando más de lo esperado. Reintenta para no dejar una superficie sin información.',
      );
    }, TIEMPO_MAXIMO_CARGA_MAPA_MS);
  }

  private cancelarTimeoutCargaMapa(): void {
    if (this.temporizadorCargaMapa !== null) {
      clearTimeout(this.temporizadorCargaMapa);
      this.temporizadorCargaMapa = null;
    }
  }

  private configurarVistaEstrecha(): void {
    if (typeof matchMedia !== 'function') {
      return;
    }
    this.consultaVistaEstrecha?.removeEventListener('change', this.alCambiarVistaEstrecha);
    this.consultaVistaEstrecha = matchMedia(MEDIA_VISTA_ESTRECHA);
    this.aplicarVistaEstrecha(this.consultaVistaEstrecha.matches);
    this.consultaVistaEstrecha.addEventListener('change', this.alCambiarVistaEstrecha);
  }

  private aplicarVistaEstrecha(esEstrecha: boolean): void {
    this.vistaEstrecha.set(esEstrecha);
    if (esEstrecha) {
      this.leyendaOdsExpandida.set(false);
      this.leyendaTerritorialExpandida.set(false);
      this.configuracionMapaAbierta.set(false);
    }
  }

  protected async cargarCatalogoOds(): Promise<void> {
    this.estadoCatalogoOds.set('cargando');
    this.mensajeCatalogoOds.set('');
    try {
      const catalogo = await this.ods.catalogo();
      const numeros = new Set(catalogo.map(({ numero }) => numero));
      const completo =
        catalogo.length === 17 &&
        numeros.size === 17 &&
        Array.from({ length: 17 }, (_, indice) => indice + 1).every((numero) =>
          numeros.has(numero),
        ) &&
        catalogo.every(({ nombre, color }) => nombre.trim() && /^#[0-9a-f]{6}$/i.test(color));
      if (!completo) {
        throw new Error('Catálogo ODS incompleto');
      }
      this.catalogoOds.set([...catalogo].sort((a, b) => a.numero - b.numero));
      this.estadoCatalogoOds.set('datos');
    } catch (error) {
      this.catalogoOds.set([]);
      this.estadoCatalogoOds.set('error');
      this.mensajeCatalogoOds.set(
        `No fue posible cargar los 17 objetivos. ${mensajeDeError(error)}`,
      );
    }
  }

  private configurarConsultas(): void {
    this.consultas
      .pipe(
        switchMap((filtro) =>
          timer(180).pipe(
            switchMap(() =>
              forkJoin({
                municipios: this.servicio.municipios(filtro),
                departamentos: this.servicio.departamentos(filtro),
              }).pipe(
                map((respuesta) => ({ respuesta, error: null })),
                catchError((error: unknown) => of({ respuesta: null, error })),
              ),
            ),
          ),
        ),
        takeUntilDestroyed(this.destruir),
      )
      .subscribe((resultado) => {
        if (resultado.error) {
          this.actualizandoMapa.set(false);
          this.mensajeError.set(mensajeDeError(resultado.error));
          this.estado.set('error');
          return;
        }
        if (resultado.respuesta) {
          this.respuesta.set(resultado.respuesta.municipios);
          this.departamentos.set(resultado.respuesta.departamentos);
          if (!this.filtro().municipioId) {
            this.municipiosFiltro.set(
              resultado.respuesta.municipios.content
                .map(({ municipio }) => ({ id: municipio.id, nombre: municipio.nombre }))
                .filter(
                  (municipio, indice, todos) =>
                    todos.findIndex((otro) => otro.id === municipio.id) === indice,
                )
                .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')),
            );
          }
          this.actualizandoMapa.set(false);
          this.marcarListo();
        }
      });

    this.consultasCalor
      .pipe(
        switchMap((consulta) => {
          this.cargandoCalor.set(true);
          this.mensajeCalor.set('');
          this.zoomDelCalor = consulta.zoom;
          return timer(180).pipe(
            switchMap(() =>
              this.servicio.calor(consulta.filtro, consulta.zoom).pipe(
                map((respuesta) => ({ respuesta, error: null })),
                catchError((error: unknown) => of({ respuesta: null, error })),
              ),
            ),
          );
        }),
        takeUntilDestroyed(this.destruir),
      )
      .subscribe((resultado) => {
        this.cargandoCalor.set(false);
        if (resultado.error) {
          // El modo de entrada sigue siendo calor aunque la consulta falle: la
          // ausencia de superficie se explica y los pines permanecen visibles.
          this.calor.set(null);
          this.mensajeCalor.set(mensajeDeError(resultado.error));
          return;
        }
        this.calor.set(resultado.respuesta);
      });

    this.consultasAgregados
      .pipe(
        switchMap((consulta) => {
          this.zoomDeAgregados = consulta.zoom;
          return timer(120).pipe(
            switchMap(() =>
              this.servicio.agregados(consulta.filtro, consulta.zoom).pipe(
                map((respuesta) => ({ respuesta, error: null })),
                catchError((error: unknown) => of({ respuesta: null, error })),
              ),
            ),
          );
        }),
        takeUntilDestroyed(this.destruir),
      )
      .subscribe((resultado) => {
        if (resultado.error) {
          // La última distribución válida permanece en pantalla. Un fallo
          // transitorio no puede hacer desaparecer todas las referencias.
          console.error('[mapa-diagnostico:agregados]', resultado.error);
          return;
        }
        this.agregados.set(resultado.respuesta);
      });

    this.consultasIndicadoresZona
      .pipe(
        switchMap((filtro) =>
          timer(180).pipe(
            switchMap(() =>
              this.servicio.indicadores({ ...filtro, agruparPor: 'departamento' }).pipe(
                map((respuesta) => ({ respuesta, error: null })),
                catchError((error: unknown) => of({ respuesta: null, error })),
              ),
            ),
          ),
        ),
        takeUntilDestroyed(this.destruir),
      )
      .subscribe((resultado) => {
        if (resultado.error) {
          this.indicadoresPorDepartamento.set(null);
          this.mensajeIndicadoresZona.set(mensajeDeError(resultado.error));
          this.estadoIndicadoresZona.set('error');
          return;
        }
        this.indicadoresPorDepartamento.set(resultado.respuesta);
        this.estadoIndicadoresZona.set('datos');
      });

    this.consultasProyectos
      .pipe(
        switchMap((consulta) =>
          this.servicio
            .proyectos(
              { departamentoId: consulta.departamentoId },
              this.filtro(),
              consulta.page,
              PROYECTOS_POR_PAGINA_DEL_DEPARTAMENTO,
            )
            .pipe(
              map((respuesta) => ({ respuesta, consulta, error: null })),
              catchError((error: unknown) => of({ respuesta: null, consulta, error })),
            ),
        ),
        takeUntilDestroyed(this.destruir),
      )
      .subscribe((resultado) => {
        if (resultado.consulta.seleccion !== this.seleccionPanel) {
          return;
        }
        if (resultado.error) {
          this.mensajeDepartamento.set(mensajeDeError(resultado.error));
          this.estadoDepartamento.set('error');
          return;
        }
        const respuesta = resultado.respuesta;
        if (!respuesta) {
          return;
        }
        this.proyectos.set(respuesta.content);
        this.paginaProyectos.set(respuesta.page);
        this.estadoDepartamento.set('datos');
        this.avisarSiFaltanProyectos();
      });

    this.consultasResultados
      .pipe(
        switchMap((consulta) =>
          this.servicio.proyectos({}, consulta.filtro, 0, PROYECTOS_POR_PAGINA_DE_RESULTADOS).pipe(
            map((respuesta) => ({ respuesta, consulta, error: null })),
            catchError((error: unknown) => of({ respuesta: null, consulta, error })),
          ),
        ),
        takeUntilDestroyed(this.destruir),
      )
      .subscribe((resultado) => {
        if (resultado.consulta.seleccion !== this.seleccionResultados) {
          return;
        }
        if (resultado.error) {
          this.resultados.set([]);
          this.paginaResultados.set(null);
          this.mensajeResultados.set(mensajeDeError(resultado.error));
          this.estadoResultados.set('error');
          return;
        }
        this.resultados.set(agregarProyectosSinDuplicados([], resultado.respuesta?.content ?? []));
        this.paginaResultados.set(resultado.respuesta?.page ?? null);
        this.mensajeResultados.set('');
        this.estadoResultados.set('datos');
      });

    this.consultasDetalle
      .pipe(
        switchMap((consulta) =>
          this.servicio.detalle(consulta.codigo).pipe(
            map((detalle) => ({ detalle, consulta, error: null })),
            catchError((error: unknown) => of({ detalle: null, consulta, error })),
          ),
        ),
        takeUntilDestroyed(this.destruir),
      )
      .subscribe((resultado) => {
        if (resultado.consulta.seleccion !== this.seleccionFicha) {
          return;
        }
        if (resultado.error) {
          this.mensajeFicha.set(mensajeDeError(resultado.error));
          this.estadoFicha.set('error');
          return;
        }
        this.detalle.set(resultado.detalle);
        this.estadoFicha.set('datos');
        if (resultado.detalle) {
          this.reconciliarInstantanea(resultado.detalle);
        }
      });
  }

  /**
   * Cuando el departamento tiene más proyectos de los que caben en una página,
   * hay que decirlo: los pines del mapa son los de la página traída, no los del
   * departamento entero, y un mapa que enseña de menos sin avisar se lee como
   * un mapa completo.
   *
   * <p>Manda a los filtros y a los resultados de debajo, que es donde se puede
   * hacer algo. Antes mandaba «a la lista» de este panel, y esa lista ya no
   * está: repetía entera la de abajo.
   */
  private avisarSiFaltanProyectos(): void {
    if (!this.hayMasProyectos()) {
      this.mensajeMarcadores.set('');
      this.mensajeMarcadoresEsError.set(false);
      return;
    }
    this.mensajeMarcadores.set(
      `El mapa sitúa ${this.proyectos().length} de los ${this.totalDelDepartamento()} proyectos de este departamento. Acota con los filtros para verlos todos situados; la lista completa está en los resultados de abajo.`,
    );
    this.mensajeMarcadoresEsError.set(false);
  }

  private async cargarConfiguracion(): Promise<void> {
    try {
      this.configuracion.set(await firstValueFrom(this.servicio.configuracion()));
      this.marcarListo();
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected async cargarOpciones(): Promise<void> {
    this.cargandoFiltros.set(true);
    this.mensajeFiltros.set('');
    const tipos: TipoFiltroMapa[] = ['categoria', 'estado', 'grupo', 'ano'];
    const pares = await Promise.all(
      tipos.map(async (tipo) => {
        try {
          const opciones = await this.cargarOpcionesDe(tipo);
          return { tipo, opciones, error: null };
        } catch (error) {
          return { tipo, opciones: [] as OpcionFiltroMapa[], error };
        }
      }),
    );
    this.filtros.set(
      Object.fromEntries(pares.map(({ tipo, opciones }) => [tipo, opciones])) as Record<
        TipoFiltroMapa,
        OpcionFiltroMapa[]
      >,
    );
    const primerError = pares.find((par) => par.error)?.error;
    if (primerError) {
      const detalle =
        primerError instanceof DemasiadasOpcionesDeFiltro
          ? primerError.message
          : mensajeDeError(primerError);
      this.mensajeFiltros.set(`No se pudieron cargar todos los filtros. ${detalle}`);
    }
    this.cargandoFiltros.set(false);
  }

  private async cargarOpcionesDe(tipo: TipoFiltroMapa): Promise<OpcionFiltroMapa[]> {
    const primera = await firstValueFrom(this.servicio.filtros(tipo, '', 0));
    if (primera.page.totalElements > MAXIMO_OPCIONES_POR_FILTRO) {
      throw new DemasiadasOpcionesDeFiltro(
        `El filtro ${tipo} supera el máximo de ${MAXIMO_OPCIONES_POR_FILTRO} opciones visibles.`,
      );
    }
    const opciones = [...primera.content];
    for (let page = 1; page < primera.page.totalPages; page += 1) {
      const siguiente = await firstValueFrom(this.servicio.filtros(tipo, '', page));
      opciones.push(...siguiente.content);
    }
    return opciones;
  }

  private limpiarArrastrePanel(evento: PointerEvent): void {
    const asa = evento.currentTarget as HTMLElement;
    if (asa.hasPointerCapture(evento.pointerId)) {
      asa.releasePointerCapture(evento.pointerId);
    }
    this.inicioArrastrePanel = null;
    this.alturaTemporalPanel.set(null);
  }

  private cargarColores(): void {
    try {
      const estilos = getComputedStyle(document.documentElement);
      const leer = (token: string) => {
        const valor = estilos.getPropertyValue(token).trim();
        if (!valor) throw new Error(`Falta el token visual ${token}`);
        return valor;
      };
      this.colores.set({
        transparente: this.conAlfa(leer('--paper'), 0),
        punto: leer('--dato-cat-5'),
        bajo: leer('--dato-cat-4'),
        medio: leer('--dato-cat-2'),
        alto: leer('--dato-cat-1'),
        // Un solo matiz que se satura con el conteo. Naranja y no azul porque
        // en este mapa el azul es el territorio —el país delineado— y una
        // mancha azul encima se confunde con él.
        rampaCalor: [
          leer('--dato-densidad-1'),
          leer('--dato-densidad-2'),
          leer('--dato-densidad-3'),
          leer('--dato-densidad-4'),
          leer('--dato-densidad-5'),
          leer('--dato-densidad-6'),
        ],
        velo: leer('--ink-200'),
        territorio: leer('--azul-100'),
        filete: leer('--azul-600'),
        eleccion: leer('--azul-800'),
        // El proyecto elegido en el mapa. Ámbar oscuro y no un azul más: en
        // este mapa el azul ES el territorio y todas las gotas ya son azules,
        // así que un azul distinto no se distingue de sus vecinas. El ámbar ya
        // es el color de dato de esta pantalla —la rampa de calor es naranja
        // por la misma razón—, y aquí señala «este es el que abriste».
        elegida: leer('--ambar-700'),
        texto: leer('--ink-900'),
        papel: leer('--paper'),
        inactivo: leer('--dato-inactivo'),
        flujo1: leer('--dato-flujo-1'),
        flujo2: leer('--dato-flujo-2'),
        atencion: leer('--dato-atencion'),
        exito1: leer('--dato-exito-1'),
        exito2: leer('--dato-exito-2'),
        falla: leer('--dato-falla'),
        cerrado: leer('--dato-cerrado'),
      });
      this.marcarListo();
    } catch {
      this.mensajeError.set('No se pudo cargar la configuración visual del mapa.');
      this.estado.set('error');
    }
  }

  private marcarListo(): void {
    if (this.configuracion() && this.respuesta() && this.colores()) this.estado.set('datos');
  }

  private consultar(filtro: FiltroTerritorial): void {
    if (this.estado() === 'datos' && this.respuesta()) {
      this.actualizandoMapa.set(true);
    } else {
      this.estado.set('cargando');
      this.respuesta.set(null);
      this.departamentos.set(null);
    }
    this.mensajeError.set('');
    // La ficha de un ODS enseña una cuenta hecha con el recorte anterior. Al
    // cambiarlo se queda diciendo un número que ya no es, así que se cierra:
    // un diálogo que miente es peor que uno que se va.
    this.odsAbierto.set(null);
    this.indicadoresPorDepartamento.set(null);
    this.estadoIndicadoresZona.set('cargando');
    this.mensajeIndicadoresZona.set('');
    this.consultas.next(filtro);
    this.consultasCalor.next({ filtro, zoom: this.zoomActual() });
    this.consultasAgregados.next({ filtro, zoom: this.zoomActual() });
    this.consultasIndicadoresZona.next(filtro);
    if (Object.keys(filtro).length) {
      this.estadoResultados.set('cargando');
      this.mensajeResultados.set('');
      this.consultasResultados.next({ filtro, seleccion: ++this.seleccionResultados });
    } else {
      this.seleccionResultados += 1;
      this.resultados.set([]);
      this.paginaResultados.set(null);
      this.estadoResultados.set('quieto');
      this.mensajeResultados.set('');
    }
    // La lista detallada solo se pide si se ha entrado en un departamento. Los
    // pines globales ya salen de los conteos territoriales, más ligeros.
    const departamento = this.departamentoAbierto();
    if (departamento) {
      this.pedirProyectosDelDepartamento(departamento.id, ++this.seleccionPanel);
    }
  }

  private conAlfa(color: string, alfa: number): string {
    const valor = color.replace('#', '');
    if (!/^[0-9a-f]{6}$/i.test(valor)) {
      throw new Error('El token de color no usa el formato hexadecimal esperado');
    }
    const canales = [0, 2, 4].map((inicio) => Number.parseInt(valor.slice(inicio, inicio + 2), 16));
    return `rgba(${canales.join(',')},${alfa})`;
  }
}
