import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';

import { AutenticacionService } from './autenticacion.service';
import { SesionService } from './sesion.service';

/**
 * Reserva el área de administración a quien tiene ese rol.
 *
 * Es una comodidad de navegación, **no una barrera de seguridad**: quien
 * autoriza es el backend contra la fila del usuario en cada petición.
 */
export const administradorGuard: CanMatchFn = () => {
  const sesion = inject(SesionService);
  const router = inject(Router);
  const evaluar = () => {
    if (!sesion.autenticado()) {
      return router.createUrlTree(['/acceso']);
    }
    return sesion.esAdministrador() ? true : router.createUrlTree(['/autor/panel']);
  };

  if (sesion.autenticado() && !sesion.usuario()) {
    return inject(AutenticacionService).recuperarIdentidad().then(evaluar);
  }
  return evaluar();
};
