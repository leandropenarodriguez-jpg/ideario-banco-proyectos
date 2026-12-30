import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AutorrevisionAuditoria } from '../models/modelos';

@Injectable({ providedIn: 'root' })
export class AuditoriaService {
  private readonly http = inject(HttpClient);

  autorrevisiones(limite = 50): Promise<AutorrevisionAuditoria[]> {
    const params = new HttpParams().set('limite', limite);
    return firstValueFrom(
      this.http.get<AutorrevisionAuditoria[]>(`${environment.apiUrl}/auditoria/autorrevisiones`, {
        params,
      }),
    );
  }
}
