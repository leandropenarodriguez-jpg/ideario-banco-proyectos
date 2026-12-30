import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { NgxMapLibreGLModule } from '@maplibre/ngx-maplibre-gl';
import type { Map as MapLibreMap, MapMouseEvent, Marker } from 'maplibre-gl';
import { firstValueFrom } from 'rxjs';

import { mensajeDeError } from '../../../core/data/api';
import { MapaService } from '../../../core/data/mapa.service';
import { estiloCartograficoRespaldo } from '../../../core/mapa/estilo-cartografico';
import {
  ConfiguracionMapa,
  MunicipioCatalogo,
  UbicacionDeFicha,
} from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import {
  DISTANCIA_QUE_EXTRAÑA_KM,
  Punto,
  conUbicacion,
  dentroDeColombia,
  distanciaEnKm,
  leerCoordenada,
  leerParPegado,
  puntoDe,
  redondear,
  ubicacionNueva,
} from './coordenada';

/** Encuadre de arranque centrado en Santa Marta / Magdalena (Universidad del Magdalena). */
const CENTRO_MAGDALENA: Punto = { latitud: 11.2408, longitud: -74.199 };
const ZOOM_MAGDALENA = 9;
const ZOOM_MUNICIPIO = 11;
const ZOOM_PUNTO = 13;

/**
 * El paso donde el autor sitúa su proyecto.
 *
 * <p>El mapa va **limpio**: sin proyectos ajenos, sin agregación hexagonal y sin
 * capas de calor. Aquí no se consulta el territorio, se declara un punto, y
 * cualquier gota de otro proyecto en pantalla solo daría en qué pinchar por
 * error. Es la misma base cartográfica del mapa territorial —la misma
 * configuración, el mismo proveedor de teselas—, sin nada encima.
 *
 * <p>Tres formas de poner el punto, porque ninguna sirve para todos los casos:
 * pulsar el mapa (lo natural cuando se reconoce el sitio), arrastrar la chincheta
 * (para corregir sin volver a empezar) y escribir la coordenada exacta (para
 * quien ya la tiene de otra fuente). Las tres escriben el mismo dato; ninguna es
 * un modo aparte.
 *
 * <p>No decide nada sobre la ficha: recibe la lista de lugares y emite la lista
 * nueva. Quien guarda es el formulario, con su mismo autoguardado.
 */
@Component({
  selector: 'app-selector-de-punto',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [NgxMapLibreGLModule, EstadoError, Icono, Skeleton],
  templateUrl: './selector-de-punto.html',
  styleUrl: './selector-de-punto.scss',
})
export class SelectorDePunto {
  private readonly mapaService = inject(MapaService);

  readonly ubicaciones = input.required<UbicacionDeFicha[]>();
  readonly municipios = input.required<MunicipioCatalogo[]>();
  /** Municipio de impacto de la ficha, con el que se propone empezar. */
  readonly municipioPrincipal = input<string | null>(null);
  readonly bloqueado = input(false);

  readonly cambio = output<UbicacionDeFicha[]>();

  protected readonly configuracion = signal<ConfiguracionMapa | null>(null);
  protected readonly errorMapa = signal('');
  protected readonly usandoRespaldo = signal(false);
  protected readonly elegida = signal(0);
  protected readonly latitudEscrita = signal('');
  protected readonly longitudEscrita = signal('');
  protected readonly errorCoordenada = signal('');
  protected readonly municipioAAgregar = signal('');

  private mapa: MapLibreMap | null = null;

  constructor() {
    void this.cargarConfiguracion();

    // Al cambiar de lugar, los campos enseñan su punto y el mapa va a verlo. Sin
    // esto, el autor pulsa el segundo lugar y sigue mirando el primero.
    //
    // Depende del índice y **no** de la lista: si mirara la lista entera, cada
    // punto colocado la cambiaría, el efecto volvería a correr y el mapa daría
    // un salto de zoom bajo el cursor justo después de pulsar.
    effect(() => {
      const indice = this.indiceValido();
      untracked(() => {
        this.errorCoordenada.set('');
        const lugar = this.ubicaciones()[indice];
        const punto = lugar ? puntoDe(lugar) : null;
        this.latitudEscrita.set(punto ? String(punto.latitud) : '');
        this.longitudEscrita.set(punto ? String(punto.longitud) : '');
        this.irA(punto, this.centroideDe(lugar));
      });
    });
  }

  protected async cargarConfiguracion(): Promise<void> {
    this.errorMapa.set('');
    this.usandoRespaldo.set(false);
    try {
      this.configuracion.set(await firstValueFrom(this.mapaService.configuracion()));
    } catch (error) {
      this.errorMapa.set(mensajeDeError(error));
    }
  }

  /**
   * El índice nunca apunta fuera de la lista: quitar el último lugar dejaría
   * `elegida` señalando a una posición que ya no existe y la plantilla leería
   * `undefined` en cada repintado.
   */
  protected readonly indiceValido = computed(() => {
    const total = this.ubicaciones().length;
    return total === 0 ? 0 : Math.min(this.elegida(), total - 1);
  });

  protected readonly lugarElegido = computed<UbicacionDeFicha | null>(
    () => this.ubicaciones()[this.indiceValido()] ?? null,
  );

  protected readonly puntoElegido = computed<Punto | null>(() => {
    const lugar = this.lugarElegido();
    return lugar ? puntoDe(lugar) : null;
  });

  protected readonly situados = computed(
    () => this.ubicaciones().filter((ubicacion) => puntoDe(ubicacion) !== null).length,
  );

  /** Municipios que todavía no están en la lista: el índice único los rechaza. */
  protected readonly municipiosDisponibles = computed(() => {
    const puestos = new Set(this.ubicaciones().map((ubicacion) => ubicacion.municipioId));
    return this.municipios().filter((municipio) => !puestos.has(municipio.id));
  });

  protected readonly municipioPrincipalDisponible = computed(() => {
    const principal = this.municipioPrincipal();
    return principal
      ? (this.municipiosDisponibles().find((municipio) => municipio.id === principal) ?? null)
      : null;
  });

  protected nombreDe(ubicacion: UbicacionDeFicha): string {
    return (
      this.municipios().find((municipio) => municipio.id === ubicacion.municipioId)?.nombre ??
      'Municipio fuera del catálogo'
    );
  }

  /**
   * Cuánto se aleja el punto de la cabecera del municipio declarado. Se enseña,
   * no se impide: una vereda o un resguardo pueden estar a dos horas de la
   * cabecera y el autor sabe dónde trabaja.
   */
  protected readonly distanciaAlCentroide = computed<number | null>(() => {
    const punto = this.puntoElegido();
    const centroide = this.centroideDe(this.lugarElegido());
    return punto && centroide ? distanciaEnKm(centroide, punto) : null;
  });

  protected readonly avisoDeDistancia = computed(() => {
    const distancia = this.distanciaAlCentroide();
    return distancia !== null && distancia > DISTANCIA_QUE_EXTRAÑA_KM ? Math.round(distancia) : 0;
  });

  private centroideDe(ubicacion: UbicacionDeFicha | null | undefined): Punto | null {
    if (!ubicacion) {
      return null;
    }
    const municipio = this.municipios().find((fila) => fila.id === ubicacion.municipioId);
    return municipio?.latitud != null && municipio.longitud != null
      ? { latitud: municipio.latitud, longitud: municipio.longitud }
      : null;
  }

  protected alCargarMapa(mapa: MapLibreMap): void {
    this.mapa = mapa;
    this.irA(this.puntoElegido(), this.centroideDe(this.lugarElegido()));
  }

  protected alErrorMapa(evento: { target?: unknown }): void {
    const mapa = (evento.target as MapLibreMap | undefined) ?? this.mapa;
    if (!mapa || this.usandoRespaldo()) {
      return;
    }
    this.usandoRespaldo.set(true);
    this.mapa = mapa;
    mapa.setStyle(estiloCartograficoRespaldo());
    this.irA(this.puntoElegido(), this.centroideDe(this.lugarElegido()));
  }

  /**
   * Lleva la vista al punto si lo hay; si no, al municipio; y si tampoco, a
   * Santa Marta / Magdalena (sede de la Universidad del Magdalena).
   */
  private irA(punto: Punto | null, centroide: Punto | null): void {
    if (!this.mapa) {
      return;
    }
    const destino = punto ?? centroide ?? CENTRO_MAGDALENA;
    const zoom = punto ? ZOOM_PUNTO : centroide ? ZOOM_MUNICIPIO : ZOOM_MAGDALENA;
    this.mapa.easeTo({ center: [destino.longitud, destino.latitud], zoom, duration: 600 });
  }

  protected elegir(indice: number): void {
    this.elegida.set(indice);
  }

  protected acercar(): void {
    this.mapa?.zoomIn();
  }

  protected alejar(): void {
    this.mapa?.zoomOut();
  }

  protected alPulsarMapa(evento: MapMouseEvent): void {
    this.situar({ latitud: evento.lngLat.lat, longitud: evento.lngLat.lng }, false);
  }

  protected alSoltarChincheta(marcador: Marker): void {
    const destino = marcador.getLngLat();
    this.situar({ latitud: destino.lat, longitud: destino.lng }, false);
  }

  /** Aplica lo escrito en los dos campos. */
  protected situarEscrito(): void {
    const latitud = leerCoordenada(this.latitudEscrita());
    const longitud = leerCoordenada(this.longitudEscrita());
    if (latitud === null || longitud === null) {
      this.errorCoordenada.set('Escribe los dos números: latitud y longitud.');
      return;
    }
    this.situar({ latitud, longitud }, true);
  }

  /**
   * Lo pegado en el campo de latitud puede traer el par entero: es lo que se
   * copia de Google Maps de una sola vez. Repartirlo aquí evita el error de
   * pegarlo dos veces y quedarse con la latitud en los dos campos.
   */
  protected escribirLatitud(texto: string): void {
    const par = leerParPegado(texto);
    if (par) {
      this.latitudEscrita.set(String(par.latitud));
      this.longitudEscrita.set(String(par.longitud));
      this.situar(par, true);
      return;
    }
    this.latitudEscrita.set(texto);
  }

  protected escribirLongitud(texto: string): void {
    this.longitudEscrita.set(texto);
  }

  /**
   * @param mover si el mapa debe ir al punto. Al pulsar o arrastrar ya se está
   *     mirando el sitio, y moverlo entonces daría un tirón bajo el cursor.
   */
  private situar(punto: Punto, mover: boolean): void {
    if (this.bloqueado()) {
      return;
    }
    const lugar = this.lugarElegido();
    if (!lugar) {
      return;
    }
    if (!dentroDeColombia(punto.latitud, punto.longitud)) {
      this.errorCoordenada.set(
        'Ese punto cae fuera de Colombia. Comprueba que no hayas cambiado de sitio la latitud y la longitud.',
      );
      return;
    }
    const latitud = redondear(punto.latitud);
    const longitud = redondear(punto.longitud);
    this.errorCoordenada.set('');
    this.latitudEscrita.set(String(latitud));
    this.longitudEscrita.set(String(longitud));
    this.cambio.emit(conUbicacion(this.ubicaciones(), this.indiceValido(), { latitud, longitud }));
    if (mover) {
      this.irA({ latitud, longitud }, null);
    }
  }

  protected quitarPunto(): void {
    if (this.bloqueado() || !this.lugarElegido()) {
      return;
    }
    this.errorCoordenada.set('');
    this.cambio.emit(
      conUbicacion(this.ubicaciones(), this.indiceValido(), { latitud: null, longitud: null }),
    );
  }

  protected agregar(municipioId: string): void {
    if (this.bloqueado() || !municipioId) {
      return;
    }
    const nueva = [...this.ubicaciones(), ubicacionNueva(municipioId)];
    this.municipioAAgregar.set('');
    this.elegida.set(nueva.length - 1);
    this.cambio.emit(nueva);
  }

  protected agregarEscrito(): void {
    this.agregar(this.municipioAAgregar());
  }

  protected quitarLugar(indice: number): void {
    if (this.bloqueado()) {
      return;
    }
    const nueva = this.ubicaciones().filter((_, posicion) => posicion !== indice);
    this.elegida.set(Math.max(0, Math.min(this.elegida(), nueva.length - 1)));
    this.cambio.emit(nueva);
  }
}
