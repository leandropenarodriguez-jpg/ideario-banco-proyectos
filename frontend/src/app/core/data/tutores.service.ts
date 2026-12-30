import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { LECTURA_PUBLICA } from '../auth/autenticacion.interceptor';
import { environment } from '../../../environments/environment';
import { TutorDisponible } from '../models/modelos';

/**
 * Directorio de profesores vigentes disponibles como docentes a cargo.
 * El backend solo expone id, nombre, institución y programa (sin correo).
 */
@Injectable({ providedIn: 'root' })
export class TutoresService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/tutores`;

  listar(): Promise<TutorDisponible[]> {
    return firstValueFrom(
      this.http.get<TutorDisponible[]>(this.base, {
        context: new HttpContext().set(LECTURA_PUBLICA, true),
      }),
    );
  }
}
