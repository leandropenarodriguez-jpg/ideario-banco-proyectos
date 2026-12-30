import {
  ApplicationConfig,
  LOCALE_ID,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import localeEsCo from '@angular/common/locales/es-CO';

import { AutenticacionService } from './core/auth/autenticacion.service';
import { autenticacionInterceptor } from './core/auth/autenticacion.interceptor';
import { routes } from './app.routes';

registerLocaleData(localeEsCo);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([autenticacionInterceptor])),
    // Inicia la reposición de identidad en segundo plano sin bloquear el
    // arranque de las rutas públicas (`/inicio`, `/repositorio`, `/mapa`, `/ods`)
    // durante un arranque en frío; las rutas protegidas la esperan en sus guards.
    provideAppInitializer(() => {
      void inject(AutenticacionService).recuperarIdentidad();
    }),
    { provide: LOCALE_ID, useValue: 'es-CO' },
  ],
};
