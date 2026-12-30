import { HttpContext, HttpErrorResponse, HttpRequest, HttpResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Observable, firstValueFrom, of, throwError } from 'rxjs';
import { type Mock, beforeEach, describe, expect, it, vi } from 'vitest';

import { environment } from '../../../environments/environment';
import { AutenticacionService } from './autenticacion.service';
import { LECTURA_PUBLICA, autenticacionInterceptor } from './autenticacion.interceptor';
import { SesionService } from './sesion.service';

/**
 * Lo que puede romperse en silencio no es el cableado, es la decisión: renovar,
 * reintentar o cerrar. Equivocarse ahí fue lo que dejó el mapa apagándose solo
 * a los quince minutos sin que la sesión se cerrara.
 */
describe('renovación de la sesión ante un 401', () => {
  const url = `${environment.apiUrl}/mapa/calor`;
  let cerrar: Mock<() => void>;
  let navegar: Mock<(comandos: string[]) => void>;
  let renovarAcceso: Mock<() => Promise<string | null>>;
  let token: string | null;
  let refresco: string | null;

  beforeEach(() => {
    cerrar = vi.fn<() => void>(() => {
      token = null;
      refresco = null;
    });
    navegar = vi.fn<(comandos: string[]) => void>();
    renovarAcceso = vi.fn<() => Promise<string | null>>(async () => null);
    token = 'caducado';
    refresco = 'refresco-valido';

    TestBed.configureTestingModule({
      providers: [
        {
          provide: SesionService,
          useValue: { token: () => token, refresco: () => refresco, cerrar },
        },
        { provide: AutenticacionService, useValue: { renovarAcceso: () => renovarAcceso() } },
        { provide: Router, useValue: { navigate: navegar } },
      ],
    });
  });

  function ejecutar(respuestas: Array<'401' | 'ok'>, publica = false) {
    const enviadas: Array<string | null> = [];
    let indice = 0;
    const siguiente = (solicitud: HttpRequest<unknown>): Observable<HttpResponse<unknown>> => {
      enviadas.push(solicitud.headers.get('Authorization'));
      return respuestas[indice++] === 'ok'
        ? of(new HttpResponse({ status: 200 }))
        : throwError(() => new HttpErrorResponse({ status: 401 }));
    };
    const peticion = new HttpRequest('GET', url, {
      context: new HttpContext().set(LECTURA_PUBLICA, publica),
    });
    const flujo = autenticacionInterceptor(peticion, siguiente as never);
    return { flujo, enviadas };
  }

  it('reintenta con el token nuevo en vez de tumbar la sesión', async () => {
    renovarAcceso.mockImplementation(async () => {
      token = 'renovado';
      return 'renovado';
    });

    const { flujo, enviadas } = TestBed.runInInjectionContext(() => ejecutar(['401', 'ok']));
    const respuesta = (await firstValueFrom(flujo)) as HttpResponse<unknown>;

    expect(respuesta.status).toBe(200);
    expect(enviadas).toEqual(['Bearer caducado', 'Bearer renovado']);
    expect(cerrar).not.toHaveBeenCalled();
    expect(navegar).not.toHaveBeenCalled();
  });

  it('cierra la sesión cuando el refresco tampoco sirve', async () => {
    const { flujo } = TestBed.runInInjectionContext(() => ejecutar(['401']));

    await expect(firstValueFrom(flujo)).rejects.toBeInstanceOf(HttpErrorResponse);
    expect(renovarAcceso).toHaveBeenCalledTimes(1);
    expect(cerrar).toHaveBeenCalled();
    expect(navegar).toHaveBeenCalledWith(['/acceso']);
  });

  it('no manda a la pantalla de acceso por una lectura pública', async () => {
    refresco = null;
    token = null;

    const { flujo } = TestBed.runInInjectionContext(() => ejecutar(['401'], true));

    await expect(firstValueFrom(flujo)).rejects.toBeInstanceOf(HttpErrorResponse);
    expect(renovarAcceso).not.toHaveBeenCalled();
    expect(navegar).not.toHaveBeenCalled();
  });

  it('no adjunta Bearer caducado ni intenta refrescar en /auth/login ni en /auth/refresh', async () => {
    for (const ruta of ['/auth/login', '/auth/refresh']) {
      renovarAcceso.mockClear();
      cerrar.mockClear();
      const enviadas: Array<string | null> = [];
      const siguiente = (solicitud: HttpRequest<unknown>): Observable<HttpResponse<unknown>> => {
        enviadas.push(solicitud.headers.get('Authorization'));
        return throwError(() => new HttpErrorResponse({ status: 401 }));
      };
      const peticion = new HttpRequest('POST', `${environment.apiUrl}${ruta}`, {});
      const flujo = TestBed.runInInjectionContext(() =>
        autenticacionInterceptor(peticion, siguiente as never),
      );

      await expect(firstValueFrom(flujo)).rejects.toBeInstanceOf(HttpErrorResponse);
      expect(enviadas).toEqual([null]);
      expect(renovarAcceso).not.toHaveBeenCalled();
      expect(cerrar).not.toHaveBeenCalled();
    }
  });
});
