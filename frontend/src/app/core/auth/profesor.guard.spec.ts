import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';
import { describe, expect, it, vi } from 'vitest';

import { AutenticacionService } from './autenticacion.service';
import { profesorGuard } from './profesor.guard';
import { SesionService } from './sesion.service';

describe('profesorGuard', () => {
  function configurar(
    rol: 'estudiante' | 'profesor' | 'administrador' | null,
    recuperar?: () => Promise<void>,
  ) {
    sessionStorage.clear();
    const autenticacion = {
      recuperarIdentidad: vi.fn(recuperar ?? (async () => undefined)),
    };

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: autenticacion },
      ],
    });

    const sesion = TestBed.inject(SesionService);
    if (rol) {
      sesion.iniciar('tok-prueba', {
        id: '10',
        nombre: 'Cuenta Prueba',
        correo: 'cuenta@uni.edu.co',
        rol,
        nivelSuperior: false,
      });
    }

    return { sesion, router: TestBed.inject(Router), autenticacion };
  }

  it('permite pasar a una cuenta con rol profesor', () => {
    configurar('profesor');
    const resultado = TestBed.runInInjectionContext(() => profesorGuard({} as never, []));
    expect(resultado).toBe(true);
  });

  it('redirige a un estudiante a /autor/panel', () => {
    const { router } = configurar('estudiante');
    const resultado = TestBed.runInInjectionContext(() => profesorGuard({} as never, []));
    expect(router.serializeUrl(resultado as UrlTree)).toBe('/autor/panel');
  });

  it('redirige a un administrador a /admin/panel', () => {
    const { router } = configurar('administrador');
    const resultado = TestBed.runInInjectionContext(() => profesorGuard({} as never, []));
    expect(router.serializeUrl(resultado as UrlTree)).toBe('/admin/panel');
  });

  it('redirige al acceso cuando no hay sesión', () => {
    const { router } = configurar(null);
    const resultado = TestBed.runInInjectionContext(() => profesorGuard({} as never, []));
    expect(router.serializeUrl(resultado as UrlTree)).toBe('/acceso');
  });

  it('recupera la identidad antes de evaluar cuando hay token sin usuario cargado', async () => {
    sessionStorage.setItem('ideario.token', 'tok-recargado');
    const autenticacion = {
      recuperarIdentidad: vi.fn(async () => {
        TestBed.inject(SesionService).restaurarIdentidad({
          id: '9',
          nombre: 'Marta Villalba',
          correo: 'marta@unimagdalena.edu.co',
          rol: 'profesor',
          nivelSuperior: false,
        });
      }),
    };

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: autenticacion },
      ],
    });

    const resultado = await TestBed.runInInjectionContext(() => profesorGuard({} as never, []));
    expect(autenticacion.recuperarIdentidad).toHaveBeenCalledOnce();
    expect(resultado).toBe(true);
  });
});
