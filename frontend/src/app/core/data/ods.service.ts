import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  ContribucionOdsEnviada,
  DeclaracionOdsProyecto,
  ObjetivoDesarrolloSostenible,
} from '../models/modelos';

/** Declaración y catálogo ODS; la validación pertenece al flujo de revisión. */
@Injectable({ providedIn: 'root' })
export class OdsService {
  private readonly http = inject(HttpClient);

  catalogo(): Promise<ObjetivoDesarrolloSostenible[]> {
    return firstValueFrom(
      this.http.get<ObjetivoDesarrolloSostenible[]>(`${environment.apiUrl}/ods`),
    );
  }

  declaracion(proyectoId: string): Promise<DeclaracionOdsProyecto> {
    return firstValueFrom(
      this.http.get<DeclaracionOdsProyecto>(`${environment.apiUrl}/proyectos/${proyectoId}/ods`),
    );
  }

  guardar(
    proyectoId: string,
    versionEsperada: number | null,
    contribuciones: ContribucionOdsEnviada[],
  ): Promise<DeclaracionOdsProyecto> {
    return firstValueFrom(
      this.http.put<DeclaracionOdsProyecto>(`${environment.apiUrl}/proyectos/${proyectoId}/ods`, {
        versionEsperada,
        contribuciones,
      }),
    );
  }
}
