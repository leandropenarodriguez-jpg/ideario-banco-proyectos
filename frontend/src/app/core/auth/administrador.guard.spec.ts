import { TestBed } from '@angular/core/testing';
import { Router, UrlTree } from '@angular/router';
import { signal } from '@angular/core';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AutenticacionService } from './autenticacion.service';
import { administradorGuard } from './administrador.guard';
import { SesionService, UsuarioSesion } from './sesion.service';

describe('acceso al área de administración', () => {
  let autenticado: ReturnType<typeof signal<boolean>>;
  let esAdministrador: ReturnType<typeof signal<boolean>>;
  let usuario: ReturnType<typeof signal<UsuarioSesion | null>>;
  let recuperarIdentidad: ReturnType<typeof vi.fn<() => Promise<void>>>;

  const ejecutar = (): Promise<boolean | UrlTree> =>
    Promise.resolve(
      TestBed.runInInjectionContext(
        () => administradorGuard({}, []) as boolean | UrlTree | Promise<boolean | UrlTree>,
      ),
    );

  const destino = (resultado: boolean | UrlTree): string =>
    resultado instanceof UrlTree ? resultado.toString() : '(paso)';

  beforeEach(() => {
    autenticado = signal(false);
    esAdministrador = signal(false);
    usuario = signal<UsuarioSesion | null>(null);
    recuperarIdentidad = vi.fn<() => Promise<void>>(async () => undefined);

    TestBed.configureTestingModule({
      providers: [
        {
          provide: SesionService,
          useValue: { autenticado, esAdministrador, usuario },
        },
        {
          provide: AutenticacionService,
          useValue: { recuperarIdentidad },
        },
      ],
    });
    TestBed.inject(Router);
  });

  it('deja pasar al administrador', async () => {
    autenticado.set(true);
    esAdministrador.set(true);
    usuario.set({
      id: '1',
      nombre: 'Adriana',
      correo: 'adriana@ideario.co',
      rol: 'administrador',
      nivelSuperior: false,
    });

    expect(await ejecutar()).toBe(true);
    expect(recuperarIdentidad).not.toHaveBeenCalled();
  });

  it('espera a recuperar la identidad tras recargar antes de evaluar el rol', async () => {
    autenticado.set(true);
    esAdministrador.set(false);
    usuario.set(null);
    recuperarIdentidad.mockImplementation(async () => {
      esAdministrador.set(true);
      usuario.set({
        id: '1',
        nombre: 'Adriana',
        correo: 'adriana@ideario.co',
        rol: 'administrador',
        nivelSuperior: false,
      });
    });

    expect(await ejecutar()).toBe(true);
    expect(recuperarIdentidad).toHaveBeenCalledTimes(1);
  });

  it('desvía al autor a su propio panel, no al acceso', async () => {
    autenticado.set(true);
    esAdministrador.set(false);
    usuario.set({
      id: '2',
      nombre: 'Laura',
      correo: 'laura@ideario.co',
      rol: 'estudiante',
      nivelSuperior: false,
    });

    expect(destino(await ejecutar())).toBe('/autor/panel');
  });

  it('manda a iniciar sesión a quien no tiene sesión', async () => {
    autenticado.set(false);
    esAdministrador.set(false);

    expect(destino(await ejecutar())).toBe('/acceso');
  });
});
