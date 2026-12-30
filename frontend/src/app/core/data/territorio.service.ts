import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';

export interface MunicipioTerritorial {
  readonly id: number;
  readonly nombre: string;
  readonly codigoDane: string;
}

export interface DepartamentoTerritorial {
  readonly id: number;
  readonly nombre: string;
  readonly codigoDane: string;
  readonly municipios: MunicipioTerritorial[];
}

/**
 * Una región cerrada llega igual que una abierta, con `habilitada` en falso y
 * sin departamentos: la lista las enseña todas y deshabilita las que no operan.
 */
export interface RegionTerritorial {
  readonly id: number;
  readonly nombre: string;
  readonly clave: string;
  readonly habilitada: boolean;
  readonly departamentos: DepartamentoTerritorial[];
}

interface ArbolTerritorial {
  readonly regiones: RegionTerritorial[];
}

/**
 * El territorio en tres niveles para los filtros de zona.
 *
 * <p>Llega entero de una vez y se guarda: son seis regiones, ocho departamentos
 * y menos de doscientos municipios de división oficial DANE, que no cambian
 * entre peticiones. Pedirlo por niveles obligaría a esperar a la red cada vez
 * que alguien abre una región del acordeón, y abrir un acordeón tiene que ser
 * inmediato.
 */
@Injectable({ providedIn: 'root' })
export class TerritorioService {
  private readonly http = inject(HttpClient);

  /**
   * La promesa se reutiliza a propósito: si dos pantallas piden el árbol a la
   * vez, comparten la misma petición en lugar de lanzar dos.
   */
  private pendiente?: Promise<RegionTerritorial[]>;

  regiones(): Promise<RegionTerritorial[]> {
    this.pendiente ??= firstValueFrom(
      this.http.get<ArbolTerritorial>(`${environment.apiUrl}/geo/territorio`),
    )
      .then((arbol) => arbol.regiones)
      .catch((error) => {
        // Si falla no se guarda el fallo: el siguiente intento vuelve a pedirlo.
        this.pendiente = undefined;
        throw error;
      });
    return this.pendiente;
  }
}
