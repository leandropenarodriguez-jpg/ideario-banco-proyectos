import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { CatalogosService } from './catalogos.service';

describe('CatalogosService', () => {
  let servicio: CatalogosService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(CatalogosService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta los inactivos solo cuando la pantalla administrativa los pide', async () => {
    const promesa = servicio.categoriasAdministrables(true);
    const peticion = http.expectOne(
      (req) =>
        req.url === `${environment.apiUrl}/catalogos/categorias` &&
        req.params.get('size') === '100' &&
        req.params.get('incluirInactivos') === 'true',
    );
    peticion.flush({
      content: [{ id: '4', nombre: 'Cultura', clave: 'cultura', activa: false }],
    });

    await expect(promesa).resolves.toEqual([
      { id: '4', nombre: 'Cultura', clave: 'cultura', activa: false },
    ]);
  });

  it('crea una categoría con el contrato del backend', async () => {
    const promesa = servicio.crearCategoria('Cultura y Patrimonio', 'cultura-patrimonio');
    const peticion = http.expectOne(`${environment.apiUrl}/catalogos/categorias`);

    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({
      nombre: 'Cultura y Patrimonio',
      clave: 'cultura-patrimonio',
    });
    peticion.flush({
      id: '9',
      nombre: 'Cultura y Patrimonio',
      clave: 'cultura-patrimonio',
      activa: true,
    });

    await expect(promesa).resolves.toMatchObject({ id: '9', activa: true });
  });

  it('envía el nombre semántico activa aunque el recurso sea un tipo', async () => {
    const promesa = servicio.cambiarEstadoDeTipo('3', false);
    const peticion = http.expectOne(`${environment.apiUrl}/catalogos/tipos-proyecto/3/estado`);

    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ activa: false });
    peticion.flush({ id: '3', nombre: 'Extensión', activo: false });

    await expect(promesa).resolves.toMatchObject({ activo: false });
  });
});
