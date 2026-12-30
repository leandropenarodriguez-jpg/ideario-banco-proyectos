import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import { EstadoProyecto } from '../models/modelos';

export interface FiltroExportacion {
  estado?: EstadoProyecto;
  categoriaId?: string;
  grupoId?: string;
  texto?: string;
}

/** Descarga el CSV administrativo que el backend genera en streaming. */
@Injectable({ providedIn: 'root' })
export class ExportacionService {
  private readonly http = inject(HttpClient);
  private readonly url = environment.apiUrl + '/proyectos/exportacion';

  async descargar(filtro: FiltroExportacion = {}): Promise<void> {
    let params = new HttpParams();
    for (const [clave, valor] of Object.entries(filtro)) {
      if (valor !== undefined && valor !== null && String(valor).length > 0) {
        params = params.set(clave, String(valor));
      }
    }

    const respuesta = await firstValueFrom(
      this.http.get(this.url, { params, responseType: 'blob', observe: 'response' }),
    );
    if (!respuesta.body) {
      throw new Error('La exportación no devolvió ningún archivo.');
    }

    const nombre = this.nombreDesde(respuesta.headers.get('content-disposition'));
    const objeto = URL.createObjectURL(respuesta.body);
    const enlace = document.createElement('a');
    enlace.href = objeto;
    enlace.download = nombre;
    document.body.appendChild(enlace);
    enlace.click();
    enlace.remove();
    setTimeout(() => URL.revokeObjectURL(objeto), 0);
  }

  private nombreDesde(disposicion: string | null): string {
    const encontrado = disposicion?.match(/filename="([^"]+)"/i);
    return encontrado?.[1] ?? 'ideario-proyectos.csv';
  }
}
