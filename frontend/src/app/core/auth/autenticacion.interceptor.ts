import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AutenticacionService } from './autenticacion.service';
import { SesionService } from './sesion.service';

/**
 * Marca una petición como lectura de una ruta declarada pública.
 *
 * Un 401 en una de ellas no dice «tu sesión caducó», dice «esa ruta no está
 * abierta»: cerrar la sesión por eso echa a un visitante anónimo de una
 * pantalla abierta y le pide credenciales que no necesita para verla. Ya pasó
 * una vez con el catálogo de categorías y el síntoma es engañoso —parece que
 * la ruta no existe—.
 */
export const LECTURA_PUBLICA = new HttpContextToken<boolean>(() => false);

const RUTAS_SIN_TOKEN = ['/auth/login', '/auth/refresh', '/auth/registro'];

/**
 * Adjunta el token a las llamadas a nuestra API, lo renueva cuando caduca y
 * cierra la sesión solo cuando ya no hay forma de recuperarla.
 *
 * El token solo viaja a `environment.apiUrl`: enviarlo a cualquier host que
 * apareciera en una URL lo filtraría a terceros. Las rutas públicas de acceso
 * (`/auth/login`, `/auth/refresh`, `/auth/registro`) no llevan `Authorization`
 * para que un token caducado no haga fallar el inicio de sesión ni el refresco.
 */
export const autenticacionInterceptor: HttpInterceptorFn = (peticion, siguiente) => {
  const sesion = inject(SesionService);
  const autenticacion = inject(AutenticacionService);
  const router = inject(Router);

  const esNuestraApi = peticion.url.startsWith(environment.apiUrl);
  const esRutaSinToken = RUTAS_SIN_TOKEN.some((ruta) => peticion.url.includes(ruta));

  const conToken = (solicitud: HttpRequest<unknown>, token: string | null) =>
    token && esNuestraApi && !esRutaSinToken
      ? solicitud.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : solicitud;

  return siguiente(conToken(peticion, sesion.token())).pipe(
    catchError((error: unknown) => {
      const esLecturaPublica = peticion.context.get(LECTURA_PUBLICA);
      const caducada =
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        esNuestraApi &&
        !esRutaSinToken;

      if (!caducada) {
        return throwError(() => error);
      }

      // El refresco no se intenta si no hay con qué: un anónimo que recibe 401
      // en una ruta pública tiene un problema de configuración, no de sesión.
      if (!sesion.refresco()) {
        if (!esLecturaPublica) {
          sesion.cerrar();
          void router.navigate(['/acceso']);
        }
        return throwError(() => error);
      }

      return from(autenticacion.renovarAcceso()).pipe(
        switchMap((token) => {
          if (token) {
            return siguiente(conToken(peticion, token));
          }
          sesion.cerrar();
          if (!esLecturaPublica) {
            void router.navigate(['/acceso']);
          }
          return throwError(() => error);
        }),
      );
    }),
  );
};
