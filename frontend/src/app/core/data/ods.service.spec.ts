import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { OdsService } from './ods.service';

describe('OdsService', () => {
  let servicio: OdsService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(OdsService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lee el catálogo oficial usando color como contrato público', async () => {
    const promesa = servicio.catalogo();
    const solicitud = http.expectOne((request) => request.url.endsWith('/ods'));
    solicitud.flush([{ numero: 4, nombre: 'Educación de calidad', color: '#C5192D' }]);

    await expect(promesa).resolves.toEqual([
      { numero: 4, nombre: 'Educación de calidad', color: '#C5192D' },
    ]);
  });

  it('crea la primera declaración con versión esperada nula y sin campos automáticos', async () => {
    const contribuciones = [
      { numeroOds: 4, principal: true, contribucion: 'Fortalece la permanencia.' },
    ];
    const promesa = servicio.guardar('9007199254740993', null, contribuciones);
    const solicitud = http.expectOne((request) =>
      request.url.endsWith('/proyectos/9007199254740993/ods'),
    );

    expect(solicitud.request.method).toBe('PUT');
    expect(solicitud.request.body).toEqual({ versionEsperada: null, contribuciones });
    expect(solicitud.request.body.contribuciones[0].automatica).toBeUndefined();
    solicitud.flush({ declaracionId: '12', version: 1, contribuciones: [] });
    await promesa;
  });
});
