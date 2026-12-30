import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { LECTURA_PUBLICA } from '../auth/autenticacion.interceptor';
import { environment } from '../../../environments/environment';
import {
  ConfiguracionMapa,
  DetalleProyectoMapa,
  DimensionIndicadorOds,
  FiltroTerritorial,
  LimitesTerritoriales,
  OpcionFiltroMapa,
  PaginaApi,
  ProyectoEnMapa,
  RespuestaAgregadosMapa,
  RespuestaCalorMapa,
  RespuestaDepartamentosMapa,
  RespuestaIndicadoresOds,
  RespuestaMunicipiosMapa,
} from '../models/modelos';

export type TipoFiltroMapa = 'categoria' | 'estado' | 'grupo' | 'ano';

interface Pagina<T> {
  content: T[];
  page: PaginaApi;
}

export interface ConsultaIndicadoresOds extends FiltroTerritorial {
  agruparPor: DimensionIndicadorOds;
  numeroOds?: number;
}

/** Consultas territoriales ya agregadas y filtradas por permisos en el servidor. */
@Injectable({ providedIn: 'root' })
export class MapaService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/mapa`;

  configuracion(): Observable<ConfiguracionMapa> {
    return this.http.get<ConfiguracionMapa>(`${this.base}/configuracion`, {
      context: this.publica(),
    });
  }

  municipios(filtro: FiltroTerritorial): Observable<RespuestaMunicipiosMapa> {
    const params = this.parametros(filtro).set('page', 0).set('size', 250);
    return this.http.get<RespuestaMunicipiosMapa>(`${this.base}/municipios`, {
      params,
      context: this.publica(),
    });
  }

  departamentos(filtro: FiltroTerritorial): Observable<RespuestaDepartamentosMapa> {
    return this.http.get<RespuestaDepartamentosMapa>(`${this.base}/departamentos`, {
      params: this.parametros(filtro),
      context: this.publica(),
    });
  }

  /**
   * Hexágonos ya contados. El zoom viaja porque **la resolución la decide el
   * servidor**: si el cliente pudiera pedir el nivel más fino sobre todo el
   * Caribe, tendría en la mano la consulta más cara del sistema.
   */
  calor(filtro: FiltroTerritorial, zoom: number): Observable<RespuestaCalorMapa> {
    return this.http.get<RespuestaCalorMapa>(`${this.base}/calor`, {
      params: this.parametros(filtro).set('zoom', zoom.toFixed(2)),
      context: this.publica(),
    });
  }

  /** Marcadores que se subdividen en celdas menores a medida que aumenta el zoom. */
  agregados(filtro: FiltroTerritorial, zoom: number): Observable<RespuestaAgregadosMapa> {
    return this.http.get<RespuestaAgregadosMapa>(`${this.base}/agregados`, {
      params: this.parametros(filtro).set('zoom', zoom.toFixed(2)),
      context: this.publica(),
    });
  }

  /**
   * Contorno del país y de los ocho departamentos del Caribe. No lleva filtros:
   * el territorio no cambia con lo que se esté consultando.
   */
  limites(): Observable<LimitesTerritoriales> {
    return this.http.get<LimitesTerritoriales>(`${this.base}/limites`, {
      context: this.publica(),
    });
  }

  /**
   * Los proyectos de un recorte territorial. El recorte lo aplica el servidor:
   * pedir el territorio entero y quedarse con una parte en el navegador
   * descartaría en silencio todo lo que no cupiera en la primera página.
   */
  proyectos(
    recorte: {
      departamentoId?: string | null;
      municipioId?: string | null;
      /**
       * Recorta a los proyectos con contribución **validada** a ese objetivo.
       * Es la misma vara que cuentan los indicadores; con otra, la ficha de un
       * ODS diría «3 proyectos» y la lista que abre enseñaría cuatro.
       */
      numeroOds?: number | null;
    },
    filtro: FiltroTerritorial,
    page = 0,
    size = 100,
  ): Observable<Pagina<ProyectoEnMapa>> {
    let params = this.parametros(filtro).set('page', page).set('size', Math.min(size, 500));
    if (recorte.departamentoId) {
      params = params.set('departamentoId', recorte.departamentoId);
    }
    if (recorte.municipioId) {
      params = params.set('municipioId', recorte.municipioId);
    }
    if (recorte.numeroOds) {
      params = params.set('numeroOds', recorte.numeroOds);
    }
    return this.http.get<Pagina<ProyectoEnMapa>>(`${this.base}/proyectos`, {
      params,
      context: this.publica(),
    });
  }

  detalle(codigo: string): Observable<DetalleProyectoMapa> {
    return this.http
      .get<DetalleProyectoMapa>(`${this.base}/proyectos/${encodeURIComponent(codigo)}`, {
        context: this.publica(),
      })
      .pipe(
        map((detalle) => ({
          ...detalle,
          adjuntosPublicos: detalle.adjuntosPublicos.map((adjunto) => ({
            ...adjunto,
            contenidoUrl: this.resolverUrlDeApi(adjunto.contenidoUrl),
          })),
        })),
      );
  }

  filtros(tipo: TipoFiltroMapa, texto = '', page = 0): Observable<Pagina<OpcionFiltroMapa>> {
    let params = new HttpParams().set('tipo', tipo).set('page', page).set('size', 100);
    if (texto.trim()) {
      params = params.set('texto', texto.trim());
    }
    return this.http.get<Pagina<OpcionFiltroMapa>>(`${this.base}/filtros`, {
      params,
      context: this.publica(),
    });
  }

  indicadores(
    consulta: ConsultaIndicadoresOds,
    page = 0,
    size = 250,
  ): Observable<RespuestaIndicadoresOds> {
    let params = this.parametros(consulta)
      .set('agruparPor', consulta.agruparPor)
      .set('page', Math.max(0, page))
      .set('size', Math.min(Math.max(1, size), 250));
    if (consulta.numeroOds !== undefined) {
      params = params.set('numeroOds', consulta.numeroOds);
    }
    return this.http.get<RespuestaIndicadoresOds>(`${environment.apiUrl}/ods/indicadores`, {
      params,
      context: this.publica(),
    });
  }

  /**
   * Todas las lecturas territoriales cuelgan de rutas declaradas públicas en
   * `ApiSecurityConfig`. Un 401 aquí significa que la ruta no está abierta,
   * nunca que la sesión caducó, así que no puede echar de la pantalla a quien
   * la está mirando sin sesión.
   */
  private publica(): HttpContext {
    return new HttpContext().set(LECTURA_PUBLICA, true);
  }

  private parametros(filtro: FiltroTerritorial): HttpParams {
    let params = new HttpParams();
    if (filtro.categoriaId) {
      params = params.set('categoriaId', filtro.categoriaId);
    }
    if (filtro.estado) {
      params = params.set('estado', filtro.estado);
    }
    if (filtro.grupoId) {
      params = params.set('grupoId', filtro.grupoId);
    }
    if (filtro.ano !== undefined) {
      params = params.set('ano', filtro.ano);
    }
    if (filtro.departamentoId) {
      params = params.set('departamentoId', filtro.departamentoId);
    }
    if (filtro.municipioId) {
      params = params.set('municipioId', filtro.municipioId);
    }
    return params;
  }

  private resolverUrlDeApi(url: string): string {
    if (!url.startsWith('/') || !environment.apiUrl.startsWith('http')) {
      return url;
    }
    return `${new URL(environment.apiUrl).origin}${url}`;
  }
}
