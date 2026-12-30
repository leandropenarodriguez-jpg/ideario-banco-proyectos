import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { environment } from '../../../environments/environment';
import { NotificacionesService } from '../data/notificaciones.service';
import { AutenticacionService } from './autenticacion.service';
import { SesionService, UsuarioSesion } from './sesion.service';

const USUARIO: UsuarioSesion = {
  id: '10',
  nombre: 'Laura Meza',
  correo: 'laura@unimagdalena.edu.co',
  rol: 'estudiante',
  nivelSuperior: false,
};

describe('AutenticacionService', () => {
  let servicio: AutenticacionService;
  let sesion: SesionService;
  let notificaciones: NotificacionesService;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(AutenticacionService);
    sesion = TestBed.inject(SesionService);
    notificaciones = TestBed.inject(NotificacionesService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('conserva el token si /auth/yo falla con 503 durante un arranque en frío', async () => {
    sesion.renovar('token-vigente', 'refresco-vigente');

    const promesa = servicio.recuperarIdentidad();
    const req = http.expectOne(`${environment.apiUrl}/auth/yo`);
    req.flush('arrancando', { status: 503, statusText: 'Service Unavailable' });
    await promesa;

    expect(sesion.token()).toBe('token-vigente');
    expect(sesion.refresco()).toBe('refresco-vigente');
  });

  it('cierra la sesión y limpia notificaciones cuando /auth/yo responde 401', async () => {
    sesion.renovar('token-invalido', 'refresco-invalido');
    notificaciones.noLeidas.set(4);

    const promesa = servicio.recuperarIdentidad();
    const req = http.expectOne(`${environment.apiUrl}/auth/yo`);
    req.flush('no autorizado', { status: 401, statusText: 'Unauthorized' });
    await promesa;

    expect(sesion.token()).toBeNull();
    expect(notificaciones.noLeidas()).toBe(0);
  });

  it('deduplica llamadas simultáneas a recuperarIdentidad', async () => {
    sesion.renovar('token-vigente', 'refresco-vigente');

    const p1 = servicio.recuperarIdentidad();
    const p2 = servicio.recuperarIdentidad();
    const req = http.expectOne(`${environment.apiUrl}/auth/yo`);
    req.flush(USUARIO);
    await Promise.all([p1, p2]);

    expect(sesion.usuario()).toEqual(USUARIO);
  });

  it('al cerrar sesión revoca el token de refresco en el servidor y reinicia notificaciones', async () => {
    sesion.iniciar('token-activo', USUARIO, 'refresco-activo');
    notificaciones.noLeidas.set(3);

    const promesa = servicio.cerrarSesion();
    const req = http.expectOne(`${environment.apiUrl}/auth/logout`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ refreshToken: 'refresco-activo' });
    req.flush(null, { status: 204, statusText: 'No Content' });
    await promesa;

    expect(sesion.token()).toBeNull();
    expect(sesion.usuario()).toBeNull();
    expect(notificaciones.noLeidas()).toBe(0);
  });
});
