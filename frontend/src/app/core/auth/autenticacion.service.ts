import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import { NotificacionesService } from '../data/notificaciones.service';
import { SesionService, UsuarioSesion } from './sesion.service';

interface RespuestaAcceso {
  readonly accessToken: string;
  readonly refreshToken: string | null;
  readonly usuario: UsuarioSesion;
}

@Injectable({ providedIn: 'root' })
export class AutenticacionService {
  private readonly http = inject(HttpClient);
  private readonly sesion = inject(SesionService);
  private readonly notificaciones = inject(NotificacionesService);
  private renovacionEnCurso: Promise<string | null> | null = null;
  private recuperacionEnCurso: Promise<void> | null = null;

  async acceder(correo: string, contrasena: string): Promise<void> {
    const respuesta = await firstValueFrom(
      this.http.post<RespuestaAcceso>(`${environment.apiUrl}/auth/login`, {
        email: correo,
        password: contrasena,
      }),
    );
    this.sesion.iniciar(respuesta.accessToken, respuesta.usuario, respuesta.refreshToken);
  }

  /**
   * Revoca el token de refresco en el servidor (mejor esfuerzo) y limpia el
   * estado local de sesión y notificaciones para que no se filtre a otra cuenta.
   */
  async cerrarSesion(): Promise<void> {
    const refresco = this.sesion.refresco();
    if (refresco) {
      try {
        await firstValueFrom(
          this.http.post<void>(`${environment.apiUrl}/auth/logout`, {
            refreshToken: refresco,
          }),
        );
      } catch {
        // Si la red falla o el token ya había caducado, la salida local siempre se completa.
      }
    }
    this.notificaciones.reiniciar();
    this.sesion.cerrar();
  }

  /**
   * Renueva el par de tokens.
   *
   * Devuelve el token nuevo o `null` si el refresco ya no sirve. No cierra la
   * sesión por su cuenta: quién debe cerrarla depende de qué petición falló, y
   * eso lo sabe el interceptor.
   */
  async renovarAcceso(): Promise<string | null> {
    // Una sola renovación en vuelo: al caducar el token, el mapa dispara seis
    // peticiones a la vez y seis refrescos en paralelo rotarían el token de
    // refresco entre ellos, invalidándose unos a otros.
    this.renovacionEnCurso ??= this.renovar().finally(() => {
      this.renovacionEnCurso = null;
    });
    return this.renovacionEnCurso;
  }

  private async renovar(): Promise<string | null> {
    const refresco = this.sesion.refresco();
    if (!refresco) {
      return null;
    }
    try {
      const respuesta = await firstValueFrom(
        this.http.post<RespuestaAcceso>(`${environment.apiUrl}/auth/refresh`, {
          refreshToken: refresco,
        }),
      );
      this.sesion.renovar(respuesta.accessToken, respuesta.refreshToken);
      return respuesta.accessToken;
    } catch {
      return null;
    }
  }

  /**
   * Repone la identidad desde el token guardado.
   *
   * Solo cierra la sesión cuando el servidor responde 401/403 (token inválido o
   * cuenta sin acceso): un corte de red o un 502/503 de arranque en frío no
   * destruye una sesión válida.
   */
  async recuperarIdentidad(): Promise<void> {
    if (!this.sesion.token() || this.sesion.usuario()) {
      return;
    }
    this.recuperacionEnCurso ??= this.cargarIdentidad().finally(() => {
      this.recuperacionEnCurso = null;
    });
    return this.recuperacionEnCurso;
  }

  private async cargarIdentidad(): Promise<void> {
    try {
      const usuario = await firstValueFrom(
        this.http.get<UsuarioSesion>(`${environment.apiUrl}/auth/yo`),
      );
      this.sesion.restaurarIdentidad(usuario);
    } catch (error) {
      if (error instanceof HttpErrorResponse && (error.status === 401 || error.status === 403)) {
        this.notificaciones.reiniciar();
        this.sesion.cerrar();
      }
    }
  }
}
