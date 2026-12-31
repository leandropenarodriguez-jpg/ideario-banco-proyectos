import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  DecisionProyecto,
  FilaBandeja,
  FiltroBandeja,
  ObservacionProyecto,
  PasoHistorial,
  RevisionOdsEnviada,
} from '../models/modelos';

interface Pagina<T> {
  readonly content: T[];
  readonly page?: { readonly totalElements?: number };
}

/**
 * Validación de proyectos (UC-03, UC-05).
 *
 * <p>La bandeja tiene endpoint propio y no se deriva de ningún otro listado: el
 * panel la calculaba filtrando los proyectos recientes y por eso la insignia y
 * la lista podían contradecirse.
 */
@Injectable({ providedIn: 'root' })
export class ValidacionService {
  private readonly http = inject(HttpClient);

  async bandeja(filtro: FiltroBandeja = {}, size = 50): Promise<FilaBandeja[]> {
    let params = new HttpParams().set('size', size);
    if (filtro.estado) {
      params = params.set('estado', filtro.estado);
    }
    if (filtro.categoriaId) {
      params = params.set('categoriaId', filtro.categoriaId);
    }
    if (filtro.facultadId) {
      params = params.set('facultadId', filtro.facultadId);
    }
    if (filtro.grupoId) {
      params = params.set('grupoId', filtro.grupoId);
    }
    const pagina = await firstValueFrom(
      this.http.get<Pagina<FilaBandeja>>(`${environment.apiUrl}/validacion/bandeja`, { params }),
    );
    return pagina.content;
  }

  tomarParaRevision(proyectoId: string): Promise<{ estado: string }> {
    return firstValueFrom(
      this.http.post<{ estado: string }>(
        `${environment.apiUrl}/proyectos/${proyectoId}/revision`,
        {},
      ),
    );
  }

  decidir(
    proyectoId: string,
    decision: DecisionProyecto,
    observacion?: string,
    revisionOds?: RevisionOdsEnviada,
    rubrica?: {
      pertinencia: number;
      metodologia: number;
      evidencia: number;
      documentacion: number;
    },
  ): Promise<{ estado: string }> {
    return firstValueFrom(
      this.http.post<{ estado: string }>(`${environment.apiUrl}/proyectos/${proyectoId}/decision`, {
        decision,
        observacion: observacion?.trim() || null,
        revisionOds: revisionOds ?? null,
        ...(rubrica ? { rubrica } : {}),
      }),
    );
  }

  publicar(proyectoId: string, revisionOds?: RevisionOdsEnviada): Promise<{ estado: string }> {
    return firstValueFrom(
      this.http.post<{ estado: string }>(
        `${environment.apiUrl}/proyectos/${proyectoId}/publicacion`,
        { revisionOds: revisionOds ?? null },
      ),
    );
  }

  retirarPublicacion(proyectoId: string): Promise<{ estado: string }> {
    return firstValueFrom(
      this.http.delete<{ estado: string }>(
        `${environment.apiUrl}/proyectos/${proyectoId}/publicacion`,
      ),
    );
  }

  observaciones(proyectoId: string): Promise<ObservacionProyecto[]> {
    return firstValueFrom(
      this.http.get<ObservacionProyecto[]>(
        `${environment.apiUrl}/proyectos/${proyectoId}/observaciones`,
      ),
    );
  }

  observar(proyectoId: string, contenido: string): Promise<ObservacionProyecto> {
    return firstValueFrom(
      this.http.post<ObservacionProyecto>(
        `${environment.apiUrl}/proyectos/${proyectoId}/observaciones`,
        { contenido: contenido.trim() },
      ),
    );
  }
  revertir(proyectoId: string, motivo: string): Promise<{ estado: string }> {
    return firstValueFrom(
      this.http.post<{ estado: string }>(
        `${environment.apiUrl}/proyectos/${proyectoId}/reversion`,
        { motivo: motivo.trim() },
      ),
    );
  }
  historial(proyectoId: string): Promise<PasoHistorial[]> {
    return firstValueFrom(
      this.http.get<PasoHistorial[]>(`${environment.apiUrl}/proyectos/${proyectoId}/historial`),
    );
  }
}
