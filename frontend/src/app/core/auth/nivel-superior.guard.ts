import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';

import { AutenticacionService } from './autenticacion.service';
import { SesionService } from './sesion.service';

/**
 * Reserva el área de cuentas al administrador de nivel superior.
 *
 * Es una comodidad de navegación, **no una barrera de seguridad**: quien
 * autoriza es el backend contra la fila del usuario.
 */
export const nivelSuperiorGuard: CanMatchFn = () => {
  const sesion = inject(SesionService);
  const router = inject(Router);
  const evaluar = () => (sesion.esNivelSuperior() ? true : router.createUrlTree(['/admin/panel']));

  if (sesion.autenticado() && !sesion.usuario()) {
    return inject(AutenticacionService).recuperarIdentidad().then(evaluar);
  }
  return evaluar();
};
