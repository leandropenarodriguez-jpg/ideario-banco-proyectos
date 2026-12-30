import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import { ResumenDashboard } from '../models/modelos';

/**
 * Resumen del panel del administrador (RF-024).
 *
 * El backend entrega el objeto ya agregado —conteos por estado y categoría,
 * serie mensual, actividad y recientes— porque calcularlo en el cliente
 * obligaría a descargar todos los proyectos, y el cliente solo debe recibir
 * lo que su rol autoriza a ver.
 */
@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  obtenerResumen(): Promise<ResumenDashboard> {
    return firstValueFrom(
      this.http.get<ResumenDashboard>(`${environment.apiUrl}/dashboard/resumen`),
    );
  }
}
