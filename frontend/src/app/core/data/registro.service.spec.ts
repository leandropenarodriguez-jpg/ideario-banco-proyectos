import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { RegistroService } from './registro.service';

describe('RegistroService', () => {
  let servicio: RegistroService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(RegistroService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('envía juntos todos los datos escritos y seleccionados en el registro', async () => {
    const respuesta = servicio.registrar({
      nombre: '  Laura Meza  ',
      correo: '  laura.meza@unimagdalena.edu.co  ',
      contrasena: 'Ideario.2026.Segura',
      rol: 'profesor',
      institucion: '  Universidad del Magdalena  ',
      programa: '  Ingeniería Ambiental  ',
      municipioId: '9007199254740993',
      aceptaTerminos: true,
      autorizaTratamiento: true,
    });

    const solicitud = http.expectOne((request) => request.url.endsWith('/auth/registro'));
    expect(solicitud.request.method).toBe('POST');
    expect(solicitud.request.body).toEqual({
      nombre: 'Laura Meza',
      email: 'laura.meza@unimagdalena.edu.co',
      password: 'Ideario.2026.Segura',
      rol: 'PROFESOR',
      institucion: 'Universidad del Magdalena',
      programa: 'Ingeniería Ambiental',
      municipioId: '9007199254740993',
      aceptaTerminos: true,
      autorizaTratamiento: true,
    });

    solicitud.flush(null);
    await respuesta;
  });
});
