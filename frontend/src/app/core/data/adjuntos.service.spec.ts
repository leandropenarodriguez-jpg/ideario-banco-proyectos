import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { AdjuntosService } from './adjuntos.service';

describe('AdjuntosService', () => {
  let servicio: AdjuntosService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(AdjuntosService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('cambia la visibilidad con PATCH y una elección explícita', async () => {
    const respuesta = servicio.cambiarVisibilidad('9007199254740993', true);
    const solicitud = http.expectOne((request) =>
      request.url.endsWith('/adjuntos/9007199254740993/visibilidad'),
    );

    expect(solicitud.request.method).toBe('PATCH');
    expect(solicitud.request.body).toEqual({ publico: true });
    solicitud.flush({
      id: '9007199254740993',
      nombre: 'evidencia.pdf',
      tipo: 'application/pdf',
      tamano: 2048,
      publico: true,
      subidoEl: '2026-08-12T15:00:00Z',
    });

    expect((await respuesta).publico).toBe(true);
  });
});
