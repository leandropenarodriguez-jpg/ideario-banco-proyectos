import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import { BandejaDeNotificaciones, Notificacion } from '../models/modelos';

/**
 * Avisos del usuario en curso (bloque 2.C).
 *
 * <p>El conteo de no leídas vive aquí y no en la campana porque lo consultan
 * dos sitios —el icono y el panel— y tener dos copias garantiza que una quede
 * desfasada tras marcar algo como leído.
 */
@Injectable({ providedIn: 'root' })
export class NotificacionesService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/notificaciones`;

  /** Lo que pinta la campana. Cero significa cero: sin punto. */
  readonly noLeidas = signal(0);

  async listar(size = 20): Promise<Notificacion[]> {
    const params = new HttpParams().set('size', size);
    const bandeja = await firstValueFrom(
      this.http.get<BandejaDeNotificaciones>(this.base, { params }),
    );
    this.noLeidas.set(bandeja.noLeidas);
    return bandeja.content;
  }

  /** Solo el conteo, para la carga inicial de la cabecera. */
  async refrescarConteo(): Promise<void> {
    const params = new HttpParams().set('size', 1);
    const bandeja = await firstValueFrom(
      this.http.get<BandejaDeNotificaciones>(this.base, { params }),
    );
    this.noLeidas.set(bandeja.noLeidas);
  }

  async marcarLeida(id: string): Promise<void> {
    await firstValueFrom(this.http.post<void>(`${this.base}/${id}/lectura`, {}));
    this.noLeidas.update((actual) => Math.max(0, actual - 1));
  }

  async eliminar(id: string, leida: boolean): Promise<void> {
    await firstValueFrom(this.http.delete<void>(`${this.base}/${id}`));
    if (!leida) {
      this.noLeidas.update((actual) => Math.max(0, actual - 1));
    }
  }
  async eliminarTodas(): Promise<void> {
    await firstValueFrom(this.http.delete<void>(this.base));
    this.noLeidas.set(0);
  }
  async marcarTodasLeidas(): Promise<void> {
    await firstValueFrom(this.http.post<void>(`${this.base}/lectura`, {}));
    this.noLeidas.set(0);
  }

  reiniciar(): void {
    this.noLeidas.set(0);
  }
}
