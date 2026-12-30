import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  ArbolTaxonomia,
  MunicipioCatalogo,
  NivelTaxonomia,
  ResultadoCargaTaxonomia,
} from '../models/modelos';

/** Página tal como la serializa el backend (PagedModel). */
interface Pagina<T> {
  readonly content: T[];
}

/**
 * Taxonomía académica: árbol, carga masiva por JSON y edición manual.
 *
 * La aplicación de una carga exige la contraseña del administrador: el backend
 * la coteja con BCrypt antes de tocar nada. Este servicio solo la transporta;
 * jamás la conserva ni la registra.
 */
@Injectable({ providedIn: 'root' })
export class TaxonomiaService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/taxonomia`;

  /** Rutas de edición por nivel; el contrato lo fija el backend. */
  private readonly rutaPorNivel: Record<NivelTaxonomia, string> = {
    universidad: 'universidades',
    facultad: 'facultades',
    asignatura: 'asignaturas',
    grupo: 'grupos',
  };

  obtenerArbol(incluirInactivos: boolean): Promise<ArbolTaxonomia> {
    const params = new HttpParams().set('incluirInactivos', incluirInactivos);
    return firstValueFrom(this.http.get<ArbolTaxonomia>(`${this.base}/arbol`, { params }));
  }

  /** Valida y devuelve el diff sin escribir nada en el servidor. */
  simularCarga(carga: unknown): Promise<ResultadoCargaTaxonomia> {
    return firstValueFrom(
      this.http.post<ResultadoCargaTaxonomia>(`${this.base}/cargas/simulacion`, carga),
    );
  }

  /** Aplica la carga completa; exige reautenticación por contraseña. */
  aplicarCarga(password: string, carga: unknown): Promise<ResultadoCargaTaxonomia> {
    return firstValueFrom(
      this.http.post<ResultadoCargaTaxonomia>(`${this.base}/cargas`, { password, carga }),
    );
  }

  crearUniversidad(datos: {
    nombre: string;
    sigla: string;
    codigoMunicipioDane: string;
  }): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`${this.base}/universidades`, datos),
    );
  }

  crearFacultad(universidadId: string, datos: { nombre: string; codigo: string }): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`${this.base}/universidades/${universidadId}/facultades`, datos),
    );
  }

  crearAsignatura(facultadId: string, datos: { nombre: string; codigo: string }): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`${this.base}/facultades/${facultadId}/asignaturas`, datos),
    );
  }

  crearGrupo(
    asignaturaId: string,
    datos: { nombre: string; codigo: string; periodo: string },
  ): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`${this.base}/asignaturas/${asignaturaId}/grupos`, datos),
    );
  }

  renombrar(nivel: NivelTaxonomia, id: string, nombre: string): Promise<void> {
    return firstValueFrom(
      this.http.patch<void>(`${this.base}/${this.rutaPorNivel[nivel]}/${id}`, { nombre }),
    );
  }

  cambiarEstado(nivel: NivelTaxonomia, id: string, activa: boolean): Promise<void> {
    return firstValueFrom(
      this.http.patch<void>(`${this.base}/${this.rutaPorNivel[nivel]}/${id}/estado`, { activa }),
    );
  }

  /** Catálogo de municipios para ubicar una universidad nueva. */
  async obtenerMunicipios(): Promise<MunicipioCatalogo[]> {
    // El backend limita cada página a 200 y el catálogo vigente contiene 197.
    // Solicitar el máximo evita recortar silenciosamente los selectores.
    const params = new HttpParams().set('size', 200);
    const pagina = await firstValueFrom(
      this.http.get<Pagina<MunicipioCatalogo>>(`${environment.apiUrl}/geo/municipios`, { params }),
    );
    return pagina.content;
  }
}
