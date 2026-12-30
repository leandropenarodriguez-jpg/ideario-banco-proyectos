import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';

export interface OpcionCatalogo {
  readonly id: string;
  readonly nombre: string;
}

export interface CategoriaCatalogo extends OpcionCatalogo {
  readonly clave: string;
  readonly activa: boolean;
}

export interface TipoProyectoCatalogo extends OpcionCatalogo {
  readonly activo: boolean;
}

interface Pagina<T> {
  readonly content: T[];
}

/**
 * Categorías y tipos de proyecto (RF-012).
 *
 * Solo devuelven los activos: un catálogo desactivado no admite proyectos
 * nuevos, así que ofrecerlo sería enseñar una opción que el envío rechazaría.
 */
@Injectable({ providedIn: 'root' })
export class CatalogosService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/catalogos`;

  categorias(): Promise<OpcionCatalogo[]> {
    return this.lista('categorias');
  }

  tiposDeProyecto(): Promise<OpcionCatalogo[]> {
    return this.lista('tipos-proyecto');
  }

  categoriasAdministrables(incluirInactivos: boolean): Promise<CategoriaCatalogo[]> {
    return this.lista<CategoriaCatalogo>('categorias', incluirInactivos);
  }

  tiposAdministrables(incluirInactivos: boolean): Promise<TipoProyectoCatalogo[]> {
    return this.lista<TipoProyectoCatalogo>('tipos-proyecto', incluirInactivos);
  }

  crearCategoria(nombre: string, clave: string): Promise<CategoriaCatalogo> {
    return firstValueFrom(
      this.http.post<CategoriaCatalogo>(`${this.base}/categorias`, { nombre, clave }),
    );
  }

  crearTipo(nombre: string): Promise<TipoProyectoCatalogo> {
    return firstValueFrom(
      this.http.post<TipoProyectoCatalogo>(`${this.base}/tipos-proyecto`, { nombre }),
    );
  }

  renombrarCategoria(id: string, nombre: string): Promise<CategoriaCatalogo> {
    return firstValueFrom(
      this.http.patch<CategoriaCatalogo>(`${this.base}/categorias/${id}`, { nombre }),
    );
  }

  renombrarTipo(id: string, nombre: string): Promise<TipoProyectoCatalogo> {
    return firstValueFrom(
      this.http.patch<TipoProyectoCatalogo>(`${this.base}/tipos-proyecto/${id}`, { nombre }),
    );
  }

  cambiarEstadoDeCategoria(id: string, activa: boolean): Promise<CategoriaCatalogo> {
    return firstValueFrom(
      this.http.patch<CategoriaCatalogo>(`${this.base}/categorias/${id}/estado`, { activa }),
    );
  }

  cambiarEstadoDeTipo(id: string, activo: boolean): Promise<TipoProyectoCatalogo> {
    return firstValueFrom(
      this.http.patch<TipoProyectoCatalogo>(`${this.base}/tipos-proyecto/${id}/estado`, {
        activa: activo,
      }),
    );
  }

  private async lista<T extends OpcionCatalogo = OpcionCatalogo>(
    recurso: string,
    incluirInactivos = false,
  ): Promise<T[]> {
    const params = new HttpParams().set('size', 100).set('incluirInactivos', incluirInactivos);
    const pagina = await firstValueFrom(
      this.http.get<Pagina<T>>(`${this.base}/${recurso}`, { params }),
    );
    return pagina.content;
  }
}
