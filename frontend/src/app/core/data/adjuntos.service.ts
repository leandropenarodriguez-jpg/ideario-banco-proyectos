import { HttpClient, HttpEvent, HttpEventType } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, firstValueFrom, map } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AdjuntoProyecto } from '../models/modelos';

/** Formatos y tope que el backend acepta; se muestran ANTES de intentar subir. */
export const TIPOS_ADMITIDOS = [
  '.pdf',
  '.doc',
  '.docx',
  '.xls',
  '.xlsx',
  '.ppt',
  '.pptx',
  '.jpg',
  '.jpeg',
  '.png',
] as const;
export const TAMANO_MAXIMO_BYTES = 20 * 1024 * 1024;

/** Progreso de una subida en curso, para poder pintarlo. */
export interface ProgresoSubida {
  readonly porcentaje: number;
  readonly terminado: AdjuntoProyecto | null;
}

@Injectable({ providedIn: 'root' })
export class AdjuntosService {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiUrl;

  listar(proyectoId: string): Promise<AdjuntoProyecto[]> {
    return firstValueFrom(
      this.http.get<AdjuntoProyecto[]>(`${this.base}/proyectos/${proyectoId}/adjuntos`),
    );
  }

  /**
   * Sube con reporte de progreso. El backend vuelve a validar tipo real y
   * tamaño: lo que se comprueba aquí es cortesía para el usuario, no seguridad.
   */
  subir(proyectoId: string, archivo: File): Observable<ProgresoSubida> {
    const cuerpo = new FormData();
    cuerpo.append('archivo', archivo);

    return this.http
      .post<AdjuntoProyecto>(`${this.base}/proyectos/${proyectoId}/adjuntos`, cuerpo, {
        reportProgress: true,
        observe: 'events',
      })
      .pipe(map((evento) => this.comoProgreso(evento)));
  }

  eliminar(adjuntoId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${this.base}/adjuntos/${adjuntoId}`));
  }

  cambiarVisibilidad(adjuntoId: string, publico: boolean): Promise<AdjuntoProyecto> {
    return firstValueFrom(
      this.http.patch<AdjuntoProyecto>(`${this.base}/adjuntos/${adjuntoId}/visibilidad`, {
        publico,
      }),
    );
  }

  /** La descarga va autenticada por el interceptor; nunca es un enlace directo. */
  async descargar(adjunto: AdjuntoProyecto): Promise<void> {
    const contenido = await firstValueFrom(
      this.http.get(`${this.base}/adjuntos/${adjunto.id}/contenido`, {
        responseType: 'blob',
      }),
    );
    const url = URL.createObjectURL(contenido);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = adjunto.nombre;
    enlace.click();
    URL.revokeObjectURL(url);
  }

  private comoProgreso(evento: HttpEvent<AdjuntoProyecto>): ProgresoSubida {
    if (evento.type === HttpEventType.UploadProgress) {
      const total = evento.total ?? 0;
      return {
        porcentaje: total > 0 ? Math.round((evento.loaded / total) * 100) : 0,
        terminado: null,
      };
    }
    if (evento.type === HttpEventType.Response) {
      return { porcentaje: 100, terminado: evento.body };
    }
    return { porcentaje: 0, terminado: null };
  }
}
