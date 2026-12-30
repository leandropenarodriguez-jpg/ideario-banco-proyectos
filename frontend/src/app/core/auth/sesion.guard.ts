import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';

import { AutenticacionService } from './autenticacion.service';
import { SesionService } from './sesion.service';

/**
 * Evita cargar el área autenticada sin sesión. Es una comodidad de navegación,
 * no una barrera de seguridad: quien autoriza cada petición es el backend.
 */
export const sesionGuard: CanMatchFn = () => {
  const sesion = inject(SesionService);
  const router = inject(Router);
  const evaluar = () => (sesion.autenticado() ? true : router.createUrlTree(['/acceso']));

  if (sesion.autenticado() && !sesion.usuario()) {
    return inject(AutenticacionService).recuperarIdentidad().then(evaluar);
  }
  return evaluar();
};
