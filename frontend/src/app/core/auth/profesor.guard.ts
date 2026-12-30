import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';

import { AutenticacionService } from './autenticacion.service';
import { SesionService } from './sesion.service';

/**
 * Reserva las rutas de revisión docente (`/autor/estudiantes`, `/autor/validacion`)
 * a cuentas con rol `profesor`.
 *
 * Es una comodidad de navegación, **no una barrera de seguridad**: quien
 * autoriza es el backend contra la fila del usuario en cada petición.
 */
export const profesorGuard: CanMatchFn = () => {
  const sesion = inject(SesionService);
  const router = inject(Router);
  const evaluar = () => {
    if (!sesion.autenticado()) {
      return router.createUrlTree(['/acceso']);
    }
    if (sesion.esProfesor()) {
      return true;
    }
    return router.createUrlTree([sesion.esAdministrador() ? '/admin/panel' : '/autor/panel']);
  };

  if (sesion.autenticado() && !sesion.usuario()) {
    return inject(AutenticacionService).recuperarIdentidad().then(evaluar);
  }
  return evaluar();
};
