import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgxMapLibreGLModule } from '@maplibre/ngx-maplibre-gl';
import type { FeatureCollection, Point } from 'geojson';
import type {
  FillLayerSpecification,
  GeoJSONSource,
  LineLayerSpecification,
  Map as MapLibreMap,
  MapLayerMouseEvent,
  SymbolLayerSpecification,
} from 'maplibre-gl';
import { firstValueFrom } from 'rxjs';

import { mensajeDeError } from '../../../core/data/api';
import { LimitesParaMapa, limitesParaMapa } from '../../../core/data/encuadre-mapa';
import { MapaService } from '../../../core/data/mapa.service';
import {
  LIMITES_CARIBE_POR_DEFECTO,
  estiloCartograficoRespaldo,
} from '../../../core/mapa/estilo-cartografico';
import { IconografiaMapa } from '../../../core/mapa/iconografia-mapa';
import {
  ConfiguracionMapa,
  DetalleProyectoMapa,
  FiltroTerritorial,
  LimitesTerritoriales,
  ProyectoEnMapa,
  RegionTerritorial,
} from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import {
  CAPA_DEPARTAMENTOS,
  CAPA_DEPARTAMENTOS_BORDE,
  CAPA_DEPARTAMENTOS_PULSABLE,
  CAPA_DEPARTAMENTO_ABIERTO,
  CAPA_PAIS_BORDE,
  CAPA_VELO_MUNDO,
  FUENTE_DEPARTAMENTOS,
  FUENTE_LIMITES,
  coleccionDeDepartamentos,
  encuadreDeRegion,
  encuadreDeRegiones,
  pinturaDeBordeDepartamentos,
  pinturaDeBordePais,
  pinturaDeDepartamentoAbierto,
  pinturaDeDepartamentoPulsable,
  pinturaDeDepartamentos,
  pinturaDelVelo,
  veloFueraDelPais,
} from '../../mapa/capas-mapa';

type EstadoMapaPortada = 'cargando' | 'datos' | 'error';
type EstadoBloque = 'quieto' | 'cargando' | 'datos' | 'error';

interface ColoresPortada {
  velo: string;
  pais: string;
  territorio: string;
  filete: string;
  eleccion: string;
  papel: string;
  texto: string;
}

const FUENTE_PROYECTOS = 'proyectos-portada';
const CAPA_GRUPOS = 'grupos-portada';
const CAPA_MARCADORES = 'marcadores-portada';

/** Orden de pintado, de abajo arriba. Se reconstruyen juntas: el orden informa. */
const CAPAS = [
  CAPA_VELO_MUNDO,
  CAPA_PAIS_BORDE,
  CAPA_DEPARTAMENTOS,
  CAPA_DEPARTAMENTOS_BORDE,
  CAPA_DEPARTAMENTOS_PULSABLE,
  CAPA_DEPARTAMENTO_ABIERTO,
  CAPA_GRUPOS,
  CAPA_MARCADORES,
] as const;

/**
 * Lo que la portada enseña, y no depende de quién esté mirando.
 *
 * <p>La API devuelve lo que el alcance de la sesión permite ver, así que un
 * administrador con sesión abierta vería aquí borradores y proyectos en
 * revisión. La portada es el escaparate del sitio: **tiene que enseñar lo mismo
 * a todo el mundo**, así que el estado se fija aquí y no se hereda de la
 * sesión. Lo que no está publicado no sale, con sesión o sin ella.
 */
const SOLO_PUBLICADOS: FiltroTerritorial = { estado: 'publicado' };

/** Tope de proyectos que se traen de un departamento en la portada. */
const MAXIMO_PROYECTOS = 120;

/**
 * Avance del mapa territorial para la portada pública.
 *
 * <p>Comparte con la pantalla completa el idioma del territorio —el velo gris
 * sobre lo que no compete, el contorno del país en azul, los departamentos del
 * Caribe— porque **construye sus capas con las mismas funciones**
 * (`capas-mapa.ts`). No es una copia que haya que mantener en paralelo: al
 * cambiar el mapa grande, esta se mueve con él.
 *
 * <p>Lo que no comparte es el alcance ni la profundidad. Aquí solo hay
 * proyectos publicados, la ficha se queda en título, año y resumen, y **no se
 * llega a ningún documento**: para eso está la ficha pública del repositorio,
 * que es la que sabe qué se puede descargar.
 */
@Component({
  selector: 'app-mapa-portada',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, NgxMapLibreGLModule, EstadoError, Icono, Skeleton],
  templateUrl: './mapa-portada.html',
  styleUrl: './mapa-portada.scss',
})
export class MapaPortada {
  private readonly mapaServicio = inject(MapaService);
  private readonly iconografiaMapa = inject(IconografiaMapa);
  private readonly destruir = inject(DestroyRef);
  private readonly area = viewChild<ElementRef<HTMLElement>>('area');
  private mapa: MapLibreMap | null = null;
  private estiloListo = false;
  private eventosEnlazados = false;
  private revision = signal(0);
  private seleccion = 0;
  private observadorTamano: ResizeObserver | null = null;

  protected readonly estado = signal<EstadoMapaPortada>('cargando');
  protected readonly configuracion = signal<ConfiguracionMapa | null>(null);
  protected readonly limites = signal<LimitesTerritoriales | null>(null);
  protected readonly totalPublicados = signal(0);
  protected readonly mensajeError = signal('');
  protected readonly colores = signal<ColoresPortada | null>(null);

  protected readonly departamentoAbierto = signal<RegionTerritorial | null>(null);
  protected readonly departamentoResaltado = signal<string | null>(null);
  protected readonly proyectos = signal<ProyectoEnMapa[]>([]);
  protected readonly estadoLista = signal<EstadoBloque>('quieto');
  protected readonly mensajeLista = signal('');
  protected readonly proyectosOmitidos = signal(0);

  protected readonly codigoElegido = signal<string | null>(null);
  protected readonly ficha = signal<DetalleProyectoMapa | null>(null);
  protected readonly estadoFicha = signal<EstadoBloque>('quieto');
  protected readonly mensajeFicha = signal('');

  protected readonly opcionesEncuadre = { padding: 18, duration: 0 } as const;

  /**
   * El encuadre de arranque es **el Caribe**, no el país.
   *
   * <p>Sale de la unión de los ocho departamentos y no de los límites que
   * declara el servidor: aquellos encuadran bien en la pantalla completa, pero
   * la portada es una caja ancha y baja y ahí `fitBounds` acaba abriéndose a
   * Colombia entera, con la región del sitio reducida a una esquina. El
   * territorio del que trata la plataforma tiene que llenar el visor desde el
   * primer pintado.
   */
  protected readonly encuadreDelCaribe = computed<LimitesParaMapa | undefined>(() => {
    const departamentos = this.limites()?.departamentos ?? [];
    return encuadreDeRegiones(departamentos) ?? undefined;
  });

  protected readonly encuadreInicial = computed<LimitesParaMapa | undefined>(() => {
    const oficiales = this.configuracion()?.limitesIniciales;
    return (
      this.encuadreDelCaribe() ??
      (oficiales ? limitesParaMapa(oficiales) : limitesParaMapa(LIMITES_CARIBE_POR_DEFECTO))
    );
  });

  /** El título de la ficha aparece desde la lista, sin esperar al detalle. */
  protected readonly tituloElegido = computed(() => {
    const codigo = this.codigoElegido();
    return (
      this.ficha()?.titulo ??
      this.proyectos().find((fila) => fila.codigo === codigo)?.titulo ??
      'Abriendo la ficha…'
    );
  });

  /**
   * El año que se enseña es el de publicación: es la fecha que el repositorio
   * público usa para ordenar y la única que significa algo fuera del sistema.
   */
  protected readonly anoElegido = computed(() => {
    const publicado = this.ficha()?.fechas.publicadoEl;
    return publicado ? new Date(publicado).getFullYear() : null;
  });

  protected readonly geojsonProyectos = computed<FeatureCollection<Point>>(() => ({
    type: 'FeatureCollection',
    features: this.proyectos().map((proyecto) => ({
      type: 'Feature',
      geometry: {
        type: 'Point',
        coordinates: [proyecto.municipio.longitud, proyecto.municipio.latitud],
      },
      properties: { codigo: proyecto.codigo, proyectos: 1 },
    })),
  }));

  private readonly alCargarEstilo = (): void => {
    this.estiloListo = true;
    this.montarCapas();
  };
  private readonly alPulsarDepartamento = (evento: MapLayerMouseEvent): void => {
    const encima = this.mapa?.queryRenderedFeatures(evento.point, {
      layers: [CAPA_GRUPOS, CAPA_MARCADORES].filter((capa) => Boolean(this.mapa?.getLayer(capa))),
    });
    if (encima?.length) {
      return;
    }
    const id = evento.features?.[0]?.properties?.['regionId'];
    if (typeof id === 'string') {
      this.abrirDepartamento(id);
    }
  };
  private readonly alEntrarEnDepartamento = (evento: MapLayerMouseEvent): void => {
    const id = evento.features?.[0]?.properties?.['regionId'];
    this.departamentoResaltado.set(typeof id === 'string' ? id : null);
    this.marcarPulsable(true);
  };
  private readonly alSalirDeDepartamento = (): void => {
    this.departamentoResaltado.set(null);
    this.marcarPulsable(false);
  };
  private readonly alPulsarProyecto = (evento: MapLayerMouseEvent): void => {
    const codigo = evento.features?.[0]?.properties?.['codigo'];
    if (typeof codigo === 'string') {
      this.abrirFicha(codigo);
    }
  };
  private readonly alPulsarGrupo = (evento: MapLayerMouseEvent): void => {
    const mapa = this.mapa;
    const grupo = Number(evento.features?.[0]?.properties?.['cluster_id']);
    const fuente = mapa?.getSource(FUENTE_PROYECTOS) as GeoJSONSource | undefined;
    if (!mapa || !fuente || !Number.isInteger(grupo)) {
      return;
    }
    void fuente
      .getClusterExpansionZoom(grupo)
      .then((zoom) => mapa.easeTo({ center: evento.lngLat, zoom, duration: 320 }))
      // Si el grupo no se puede abrir, la lista del panel sigue siendo la vía:
      // no hay nada que decirle al usuario que no pueda resolver ahí mismo.
      .catch(() => undefined);
  };

  constructor() {
    effect(() => {
      this.revision();
      const mapa = this.mapa;
      const limites = this.limites();
      if (!mapa) {
        return;
      }
      if (limites) {
        (mapa.getSource(FUENTE_LIMITES) as GeoJSONSource | undefined)?.setData(
          veloFueraDelPais(limites.pais),
        );
        (mapa.getSource(FUENTE_DEPARTAMENTOS) as GeoJSONSource | undefined)?.setData(
          coleccionDeDepartamentos(limites.departamentos),
        );
      }
      (mapa.getSource(FUENTE_PROYECTOS) as GeoJSONSource | undefined)?.setData(
        this.geojsonProyectos(),
      );
    });
    // El resalte y el contorno se aplican sobre la capa montada: reconstruirlas
    // en cada movimiento del cursor sería rehacer nueve capas por departamento.
    effect(() => {
      const resaltado = this.departamentoResaltado();
      const color = this.colores();
      const mapa = this.mapa;
      this.revision();
      if (!mapa || !color || !mapa.getLayer(CAPA_DEPARTAMENTOS_PULSABLE)) {
        return;
      }
      mapa.setPaintProperty(
        CAPA_DEPARTAMENTOS_PULSABLE,
        'fill-opacity',
        pinturaDeDepartamentoPulsable(color.filete, resaltado)?.['fill-opacity'],
      );
    });
    effect(() => {
      const abierto = this.departamentoAbierto();
      const mapa = this.mapa;
      this.revision();
      if (mapa?.getLayer(CAPA_DEPARTAMENTO_ABIERTO)) {
        mapa.setFilter(CAPA_DEPARTAMENTO_ABIERTO, ['==', ['get', 'regionId'], abierto?.id ?? '']);
      }
    });
    effect((limpiar) => {
      const area = this.area()?.nativeElement;
      if (!area || typeof ResizeObserver !== 'function') {
        return;
      }
      // Al cambiar de tamaño no basta con volver a medir: `fitBounds` se
      // resolvió contra el ancho anterior y el Caribe queda descentrado. Se
      // reencuadra salvo que haya un departamento abierto, porque entonces la
      // cámara es del usuario y moverla sería quitársela.
      this.observadorTamano = new ResizeObserver(() => {
        this.mapa?.resize();
        if (!this.departamentoAbierto()) {
          this.volverAlCaribe(0);
        }
      });
      this.observadorTamano.observe(area);
      limpiar(() => {
        this.observadorTamano?.disconnect();
        this.observadorTamano = null;
      });
    });
    this.destruir.onDestroy(() => this.desenlazar());
    this.leerColores();
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    this.mensajeError.set('');
    try {
      const [configuracion, municipios, limites] = await Promise.all([
        firstValueFrom(this.mapaServicio.configuracion()),
        firstValueFrom(this.mapaServicio.municipios(SOLO_PUBLICADOS)),
        firstValueFrom(this.mapaServicio.limites()),
      ]);
      this.configuracion.set(configuracion);
      this.totalPublicados.set(municipios.cobertura.proyectosVisibles);
      this.limites.set(limites);
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  private usandoRespaldo = false;

  protected alCargarMapa(mapa: MapLibreMap): void {
    if (this.mapa !== mapa) {
      this.desenlazar();
      this.mapa = mapa;
      mapa.on('style.load', this.alCargarEstilo);
    }
    this.estiloListo = true;
    this.montarCapas();
    mapa.resize();
    // Se reencuadra después de medir: `fitBounds` se aplicó al crear el mapa,
    // cuando el contenedor aún no tenía su tamaño final, y con una caja ancha
    // y baja esa diferencia es la que dejaba el Caribe en una esquina.
    this.volverAlCaribe(0);
  }

  protected alErrorMapa(evento: { target?: unknown }): void {
    const mapa = (evento.target as MapLibreMap | undefined) ?? this.mapa;
    if (!mapa || this.usandoRespaldo) {
      return;
    }
    this.usandoRespaldo = true;
    this.mapa = mapa;
    this.estiloListo = false;
    mapa.on('style.load', this.alCargarEstilo);
    mapa.setStyle(estiloCartograficoRespaldo());
  }

  private volverAlCaribe(duracion: number): void {
    const encuadre = this.encuadreDelCaribe();
    if (this.mapa && encuadre) {
      this.mapa.fitBounds(encuadre, { padding: 18, duration: duracion });
    }
  }

  protected acercar(): void {
    this.mapa?.zoomIn({ duration: 180 });
  }

  protected alejar(): void {
    this.mapa?.zoomOut({ duration: 180 });
  }

  /**
   * Entra en un departamento: lo encuadra y trae sus proyectos publicados.
   * Volver a pulsar el que ya está abierto solo reencuadra.
   */
  protected abrirDepartamento(departamentoId: string): void {
    const region = this.limites()?.departamentos.find(
      (departamento) => departamento.id === departamentoId,
    );
    if (!region) {
      return;
    }
    this.encuadrar(region);
    if (this.departamentoAbierto()?.id === region.id) {
      return;
    }
    this.departamentoAbierto.set(region);
    this.cerrarFicha();
    this.proyectos.set([]);
    this.proyectosOmitidos.set(0);
    this.estadoLista.set('cargando');
    this.mensajeLista.set('');
    void this.traerProyectos(region.id, ++this.seleccion);
  }

  private async traerProyectos(departamentoId: string, peticion: number): Promise<void> {
    try {
      const pagina = await firstValueFrom(
        this.mapaServicio.proyectos({ departamentoId }, SOLO_PUBLICADOS, 0, MAXIMO_PROYECTOS),
      );
      if (peticion !== this.seleccion) {
        return;
      }
      this.proyectos.set(pagina.content);
      this.proyectosOmitidos.set(Math.max(0, pagina.page.totalElements - pagina.content.length));
      this.estadoLista.set('datos');
    } catch (error) {
      if (peticion !== this.seleccion) {
        return;
      }
      this.mensajeLista.set(mensajeDeError(error));
      this.estadoLista.set('error');
    }
  }

  protected reintentarLista(): void {
    const abierto = this.departamentoAbierto();
    if (abierto) {
      this.estadoLista.set('cargando');
      this.mensajeLista.set('');
      void this.traerProyectos(abierto.id, ++this.seleccion);
    }
  }

  protected cerrarDepartamento(): void {
    this.seleccion += 1;
    this.cerrarFicha();
    this.departamentoAbierto.set(null);
    this.departamentoResaltado.set(null);
    this.proyectos.set([]);
    this.proyectosOmitidos.set(0);
    this.estadoLista.set('quieto');
    this.mensajeLista.set('');
    this.volverAlCaribe(420);
  }

  protected abrirFicha(codigo: string): void {
    this.codigoElegido.set(codigo);
    this.ficha.set(null);
    this.mensajeFicha.set('');
    this.estadoFicha.set('cargando');
    void this.traerFicha(codigo, ++this.seleccion);
  }

  private async traerFicha(codigo: string, peticion: number): Promise<void> {
    try {
      const detalle = await firstValueFrom(this.mapaServicio.detalle(codigo));
      if (peticion !== this.seleccion) {
        return;
      }
      this.ficha.set(detalle);
      this.estadoFicha.set('datos');
    } catch (error) {
      if (peticion !== this.seleccion) {
        return;
      }
      this.mensajeFicha.set(mensajeDeError(error));
      this.estadoFicha.set('error');
    }
  }

  protected reintentarFicha(): void {
    const codigo = this.codigoElegido();
    if (codigo) {
      this.abrirFicha(codigo);
    }
  }

  /** Vuelve a la lista sin salir del departamento. */
  protected cerrarFicha(): void {
    this.codigoElegido.set(null);
    this.ficha.set(null);
    this.estadoFicha.set('quieto');
    this.mensajeFicha.set('');
  }

  private encuadrar(region: RegionTerritorial): void {
    const encuadre = encuadreDeRegion(region);
    if (!encuadre) {
      return;
    }
    // La hoja se despliega **encima** del mapa, no a su lado: el lienzo sigue
    // midiendo lo mismo, así que `fitBounds` centraría el departamento justo
    // detrás de ella. Se le descuenta su ancho como relleno para que caiga en
    // la parte que se sigue viendo. Se mide el elemento real y no un número
    // fijo porque la hoja es `min(286px, 68%)` y en móvil ni siquiera va al
    // lado, sino abajo.
    const aplicar = () => {
      const mapa = this.mapa;
      if (!mapa) {
        return;
      }
      mapa.resize();
      const hoja = document
        .querySelector<HTMLElement>('app-mapa-portada .hoja-portada')
        ?.getBoundingClientRect();
      const lienzo = mapa.getCanvas().getBoundingClientRect();
      const aLaDerecha = hoja ? hoja.width < lienzo.width : false;
      mapa.fitBounds(encuadre, {
        padding: {
          top: 20,
          bottom: hoja && !aLaDerecha ? Math.round(hoja.height) + 12 : 20,
          left: 20,
          right: hoja && aLaDerecha ? Math.round(hoja.width) + 12 : 20,
        },
        duration: 460,
      });
    };
    if (typeof requestAnimationFrame === 'function') {
      requestAnimationFrame(() => requestAnimationFrame(aplicar));
    } else {
      aplicar();
    }
  }

  private marcarPulsable(encima: boolean): void {
    if (this.mapa) {
      this.mapa.getCanvas().style.cursor = encima ? 'pointer' : '';
    }
  }

  private montarCapas(): void {
    const mapa = this.mapa;
    const color = this.colores();
    if (!mapa || !color || !this.estiloListo) {
      return;
    }
    try {
      const vacio: FeatureCollection = { type: 'FeatureCollection', features: [] };
      for (const fuente of [FUENTE_LIMITES, FUENTE_DEPARTAMENTOS]) {
        if (!mapa.getSource(fuente)) {
          mapa.addSource(fuente, { type: 'geojson', data: vacio });
        }
      }
      if (!mapa.getSource(FUENTE_PROYECTOS)) {
        mapa.addSource(FUENTE_PROYECTOS, {
          type: 'geojson',
          data: vacio,
          // Igual que en el mapa territorial: el radio es de esta pantalla, el
          // conteo lo pone la iconografía. Aquí el fallo no se veía —cada gota
          // trae un proyecto, así que la suma coincidía con el número de
          // puntos—, pero la trampa estaba puesta para el día que una gota
          // traiga más de uno.
          ...this.iconografiaMapa.agrupacion({ radio: 38, zoomMaximo: 12 }),
        });
      }
      this.iconografiaMapa.registrar(mapa, {
        papel: color.papel,
        borde: color.pais,
        texto: color.texto,
      });
      for (const id of [...CAPAS].reverse()) {
        if (mapa.getLayer(id)) {
          mapa.removeLayer(id);
        }
      }
      for (const capa of this.definicionDeCapas(color)) {
        mapa.addLayer(capa);
      }
      this.enlazarEventos();
      this.revision.update((valor) => valor + 1);
    } catch (error) {
      console.error('[mapa-portada:capas]', error);
    }
  }

  private definicionDeCapas(
    color: ColoresPortada,
  ): Array<FillLayerSpecification | LineLayerSpecification | SymbolLayerSpecification> {
    return [
      {
        id: CAPA_VELO_MUNDO,
        type: 'fill',
        source: FUENTE_LIMITES,
        paint: pinturaDelVelo(color.velo),
      },
      {
        id: CAPA_PAIS_BORDE,
        type: 'line',
        source: FUENTE_LIMITES,
        paint: pinturaDeBordePais(color.pais),
      },
      {
        id: CAPA_DEPARTAMENTOS,
        type: 'fill',
        source: FUENTE_DEPARTAMENTOS,
        paint: pinturaDeDepartamentos(color.territorio),
      },
      {
        id: CAPA_DEPARTAMENTOS_BORDE,
        type: 'line',
        source: FUENTE_DEPARTAMENTOS,
        paint: pinturaDeBordeDepartamentos(color.filete),
      },
      {
        id: CAPA_DEPARTAMENTOS_PULSABLE,
        type: 'fill',
        source: FUENTE_DEPARTAMENTOS,
        paint: untracked(() =>
          pinturaDeDepartamentoPulsable(color.pais, this.departamentoResaltado()),
        ),
      },
      {
        id: CAPA_DEPARTAMENTO_ABIERTO,
        type: 'line',
        source: FUENTE_DEPARTAMENTOS,
        filter: untracked(() => ['==', ['get', 'regionId'], this.departamentoAbierto()?.id ?? '']),
        paint: pinturaDeDepartamentoAbierto(color.eleccion),
      },
      this.iconografiaMapa.capa(
        {
          id: CAPA_GRUPOS,
          source: FUENTE_PROYECTOS,
          visibility: 'visible',
          filter: ['has', 'point_count'],
        },
        { papel: color.papel, borde: color.pais, texto: color.texto },
      ),
      this.iconografiaMapa.capa(
        {
          id: CAPA_MARCADORES,
          source: FUENTE_PROYECTOS,
          visibility: 'visible',
          filter: ['!', ['has', 'point_count']],
        },
        { papel: color.papel, borde: color.pais, texto: color.texto },
      ),
    ];
  }

  private enlazarEventos(): void {
    const mapa = this.mapa;
    if (!mapa || this.eventosEnlazados) {
      return;
    }
    mapa.on('click', [CAPA_DEPARTAMENTOS_PULSABLE], this.alPulsarDepartamento);
    mapa.on('mousemove', [CAPA_DEPARTAMENTOS_PULSABLE], this.alEntrarEnDepartamento);
    mapa.on('mouseleave', [CAPA_DEPARTAMENTOS_PULSABLE], this.alSalirDeDepartamento);
    mapa.on('click', [CAPA_MARCADORES], this.alPulsarProyecto);
    mapa.on('click', [CAPA_GRUPOS], this.alPulsarGrupo);
    this.eventosEnlazados = true;
  }

  private desenlazar(): void {
    const mapa = this.mapa;
    this.estiloListo = false;
    if (!mapa) {
      return;
    }
    mapa.off('style.load', this.alCargarEstilo);
    if (this.eventosEnlazados) {
      mapa.off('click', [CAPA_DEPARTAMENTOS_PULSABLE], this.alPulsarDepartamento);
      mapa.off('mousemove', [CAPA_DEPARTAMENTOS_PULSABLE], this.alEntrarEnDepartamento);
      mapa.off('mouseleave', [CAPA_DEPARTAMENTOS_PULSABLE], this.alSalirDeDepartamento);
      mapa.off('click', [CAPA_MARCADORES], this.alPulsarProyecto);
      mapa.off('click', [CAPA_GRUPOS], this.alPulsarGrupo);
      this.eventosEnlazados = false;
    }
    this.mapa = null;
  }

  private leerColores(): void {
    if (typeof getComputedStyle !== 'function') {
      return;
    }
    const estilos = getComputedStyle(document.documentElement);
    const leer = (token: string, respaldo: string) =>
      estilos.getPropertyValue(token).trim() || respaldo;
    this.colores.set({
      velo: leer('--ink-200', '#d3dce8'),
      pais: leer('--azul-600', '#1063f0'),
      territorio: leer('--dato-densidad-1', '#fde8cf'),
      filete: leer('--dato-densidad-4', '#e2851f'),
      eleccion: leer('--azul-800', '#0a44ab'),
      papel: leer('--paper', '#ffffff'),
      texto: leer('--ink-900', '#0d1b2e'),
    });
  }
}
