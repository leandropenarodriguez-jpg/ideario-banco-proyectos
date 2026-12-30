import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import { FichaPublica, FiltroPublico, ProyectoPublico } from '../models/modelos';

interface Pagina<T> {
  readonly content: T[];
  readonly page?: { readonly totalElements?: number };
}

export interface PaginaPublica {
  readonly proyectos: ProyectoPublico[];
  readonly total: number;
}

/** Opción de un desplegable de filtro del repositorio abierto. */
export interface OpcionPublica {
  readonly id: string;
  readonly nombre: string;
}

/**
 * Repositorio público (RF-022, RF-023).
 *
 * <p>Es el único servicio que se consume sin sesión. El interceptor no adjunta
 * token si no lo hay, así que estas llamadas salen anónimas tal cual.
 */
@Injectable({ providedIn: 'root' })
export class RepositorioPublicoService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/publico`;

  async listar(filtro: FiltroPublico = {}, page = 0, size = 20): Promise<PaginaPublica> {
    let params = new HttpParams().set('page', page).set('size', size);
    for (const [clave, valor] of Object.entries(filtro)) {
      if (valor !== undefined && valor !== null && `${valor}`.length > 0) {
        params = params.set(clave, `${valor}`);
      }
    }
    const pagina = await firstValueFrom(
      this.http.get<Pagina<ProyectoPublico>>(`${this.base}/proyectos`, { params }),
    );
    return {
      proyectos: pagina.content,
      total: pagina.page?.totalElements ?? pagina.content.length,
    };
  }

  /**
   * Opciones de los filtros. Sale del módulo público y no del catálogo de
   * administración, que exige sesión: pedirlo sin token daría 401 y el
   * interceptor echaría al visitante a la pantalla de acceso.
   */
  filtros(): Promise<Record<string, OpcionPublica[]>> {
    return firstValueFrom(this.http.get<Record<string, OpcionPublica[]>>(`${this.base}/filtros`));
  }

  /** El identificador público es el código, no el interno. */
  porCodigo(codigo: string): Promise<FichaPublica> {
    return firstValueFrom(this.http.get<FichaPublica>(`${this.base}/proyectos/${codigo}`));
  }

  /** Obtiene el contenido para una vista previa o una descarga pública. */
  contenido(adjuntoId: string): Promise<Blob> {
    return firstValueFrom(
      this.http.get(`${this.base}/adjuntos/${adjuntoId}/contenido`, { responseType: 'blob' }),
    );
  }

  /** La descarga va por la ruta pública, que solo sirve adjuntos marcados como públicos. */
  async descargar(adjuntoId: string, nombre: string): Promise<void> {
    const contenido = await this.contenido(adjuntoId);
    const url = URL.createObjectURL(contenido);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = nombre;
    enlace.click();
    URL.revokeObjectURL(url);
  }
}
