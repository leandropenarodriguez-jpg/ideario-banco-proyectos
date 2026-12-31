import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  CuentaDeDirectorio,
  EstadoCuenta,
  FiltroCuentas,
  GradoSuspension,
  Rol,
} from '../models/modelos';

interface Pagina<T> {
  readonly content: T[];
}

export interface ResolucionDeCuenta {
  readonly estadoCuenta: EstadoCuenta;
  readonly activa: boolean;
  readonly suspension: GradoSuspension;
}

/**
 * Cuentas del sistema (bloque 1.F). Todas estas operaciones son exclusivas del
 * administrador de nivel superior; el backend lo comprueba por identidad y
 * responde 403 a cualquier otro, así que la interfaz solo decide qué ofrecer.
 *
 * No hay método para conceder ni retirar la marca de nivel superior: **no
 * existe endpoint** que lo haga, a propósito.
 */
@Injectable({ providedIn: 'root' })
export class CuentasService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/cuentas`;

  async listar(filtro: FiltroCuentas): Promise<CuentaDeDirectorio[]> {
    let params = new HttpParams().set('size', 100);
    if (filtro.rol) {
      params = params.set('rol', filtro.rol.toUpperCase());
    }
    if (filtro.estadoCuenta) {
      params = params.set('estadoCuenta', filtro.estadoCuenta);
    }
    if (filtro.suspension) {
      params = params.set('suspension', filtro.suspension);
    }
    if (filtro.texto?.trim()) {
      params = params.set('texto', filtro.texto.trim());
    }
    const pagina = await firstValueFrom(
      this.http.get<Pagina<CuentaDeDirectorio>>(this.base, { params }),
    );
    return pagina.content;
  }

  cambiarRol(id: string, rol: Rol): Promise<CuentaDeDirectorio> {
    return firstValueFrom(
      this.http.patch<CuentaDeDirectorio>(`${this.base}/${id}/rol`, {
        rol: rol.toUpperCase(),
      }),
    );
  }

  /** El motivo es obligatorio: queda en la bitácora de auditoría. */
  cambiarSuspension(
    id: string,
    grado: GradoSuspension,
    motivo: string,
  ): Promise<CuentaDeDirectorio> {
    return firstValueFrom(
      this.http.patch<CuentaDeDirectorio>(`${this.base}/${id}/suspension`, {
        grado: grado.toUpperCase(),
        motivo,
      }),
    );
  }

  resolverCuenta(id: string, aprobar: boolean): Promise<ResolucionDeCuenta> {
    return firstValueFrom(
      this.http.post<ResolucionDeCuenta>(`${this.base}/${id}/aprobacion`, { aprobar }),
    );
  }

  registrarDocente(datos: {
    nombre: string;
    correo: string;
    password: string;
    programa?: string;
  }): Promise<CuentaDeDirectorio> {
    return firstValueFrom(
      this.http.post<CuentaDeDirectorio>(`${this.base}/docentes`, {
        nombre: datos.nombre.trim(),
        correo: datos.correo.trim(),
        password: datos.password,
        programa: datos.programa?.trim() || null,
      }),
    );
  }
}
