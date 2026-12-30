import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';

import { MapaService } from './mapa.service';

describe('MapaService', () => {
  let servicio: MapaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(MapaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pide los agregados municipales al servidor y conserva todos los filtros', async () => {
    const respuesta = firstValueFrom(
      servicio.municipios({
        categoriaId: '9007199254740993',
        estado: 'publicado',
        grupoId: '7',
        ano: 2026,
        departamentoId: '20',
        municipioId: '20001',
      }),
    );
    const solicitud = http.expectOne((request) => request.url.endsWith('/mapa/municipios'));

    expect(solicitud.request.params.get('categoriaId')).toBe('9007199254740993');
    expect(solicitud.request.params.get('estado')).toBe('publicado');
    expect(solicitud.request.params.get('grupoId')).toBe('7');
    expect(solicitud.request.params.get('ano')).toBe('2026');
    expect(solicitud.request.params.get('departamentoId')).toBe('20');
    expect(solicitud.request.params.get('municipioId')).toBe('20001');
    expect(solicitud.request.params.get('size')).toBe('250');
    solicitud.flush({ content: [], page: {}, medicion: {}, cobertura: {} });
    await respuesta;
  });

  it('pide los marcadores progresivos con zoom y filtros', async () => {
    const respuesta = firstValueFrom(
      servicio.agregados({ categoriaId: '9', estado: 'publicado', ano: 2026 }, 8.375),
    );
    const solicitud = http.expectOne((request) => request.url.endsWith('/mapa/agregados'));

    expect(solicitud.request.params.get('zoom')).toBe('8.38');
    expect(solicitud.request.params.get('categoriaId')).toBe('9');
    expect(solicitud.request.params.get('estado')).toBe('publicado');
    expect(solicitud.request.params.get('ano')).toBe('2026');
    solicitud.flush({ resolucion: 1, ladoEnKilometros: 20, content: [] });
    await respuesta;
  });

  it('pagina marcadores sin inventar territorio y respeta el tope de 500', async () => {
    const respuesta = firstValueFrom(servicio.proyectos({}, {}, 2, 900));
    const solicitud = http.expectOne((request) => request.url.endsWith('/mapa/proyectos'));

    expect(solicitud.request.params.has('municipioId')).toBe(false);
    expect(solicitud.request.params.has('departamentoId')).toBe(false);
    expect(solicitud.request.params.get('page')).toBe('2');
    expect(solicitud.request.params.get('size')).toBe('500');
    solicitud.flush({
      content: [],
      page: { number: 2, size: 500, totalElements: 0, totalPages: 0 },
    });
    await respuesta;
  });

  it('recorta por departamento en el servidor y no en el navegador', async () => {
    const respuesta = firstValueFrom(servicio.proyectos({ departamentoId: '13' }, {}, 0, 500));
    const solicitud = http.expectOne((request) => request.url.endsWith('/mapa/proyectos'));

    expect(solicitud.request.params.get('departamentoId')).toBe('13');
    expect(solicitud.request.params.has('municipioId')).toBe(false);
    solicitud.flush({
      content: [],
      page: { number: 0, size: 500, totalElements: 0, totalPages: 0 },
    });
    await respuesta;
  });

  it('resuelve los adjuntos pÃºblicos contra el origen real de la API', async () => {
    const respuesta = firstValueFrom(servicio.detalle('PRY-MAPA-0001'));
    const solicitud = http.expectOne((request) =>
      request.url.endsWith('/mapa/proyectos/PRY-MAPA-0001'),
    );

    solicitud.flush({
      adjuntosPublicos: [
        {
          id: '9007199254740993',
          nombre: 'evidencia.pdf',
          tamano: 2048,
          contenidoUrl: '/api/v1/publico/adjuntos/9007199254740993/contenido',
        },
      ],
    });

    expect((await respuesta).adjuntosPublicos[0]?.contenidoUrl).toBe(
      'http://localhost:8080/api/v1/publico/adjuntos/9007199254740993/contenido',
    );
  });

  it('envía la dimensión y el ODS al agregado institucional', async () => {
    const respuesta = firstValueFrom(
      servicio.indicadores({ agruparPor: 'universidad', numeroOds: 4, ano: 2026 }, 3, 50),
    );
    const solicitud = http.expectOne((request) => request.url.endsWith('/ods/indicadores'));

    expect(solicitud.request.params.get('agruparPor')).toBe('universidad');
    expect(solicitud.request.params.get('numeroOds')).toBe('4');
    expect(solicitud.request.params.get('ano')).toBe('2026');
    expect(solicitud.request.params.get('page')).toBe('3');
    expect(solicitud.request.params.get('size')).toBe('50');
    solicitud.flush({ content: [], page: {}, criterio: {}, cobertura: {} });
    await respuesta;
  });

  it('consulta opciones permission-scoped con tope 100', async () => {
    const respuesta = firstValueFrom(servicio.filtros('grupo', '  ingeniería  '));
    const solicitud = http.expectOne((request) => request.url.endsWith('/mapa/filtros'));

    expect(solicitud.request.params.get('tipo')).toBe('grupo');
    expect(solicitud.request.params.get('page')).toBe('0');
    expect(solicitud.request.params.get('texto')).toBe('ingeniería');
    expect(solicitud.request.params.get('size')).toBe('100');
    solicitud.flush({
      content: [],
      page: { number: 0, size: 100, totalElements: 0, totalPages: 0 },
    });
    await respuesta;
  });
});
