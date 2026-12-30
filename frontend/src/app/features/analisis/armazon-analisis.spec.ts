import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { SesionService } from '../../core/auth/sesion.service';
import { CatalogosService } from '../../core/data/catalogos.service';
import { DashboardService } from '../../core/data/dashboard.service';
import { ProyectosService } from '../../core/data/proyectos.service';
import { TaxonomiaService } from '../../core/data/taxonomia.service';
import { TerritorioService } from '../../core/data/territorio.service';
import { ArmazonAnalisis } from './armazon-analisis';

const RESUMEN = {
  indicadores: [],
  enviosPorMes: [{ mes: 'ago', valor: 3 }],
  porEstado: [{ clave: 'publicado', etiqueta: 'Publicado', valor: 5 }],
  porCategoria: [],
  actividadReciente: [],
  proyectosRecientes: [],
};

const CATALOGO = {
  content: [
    {
      id: '7',
      codigo: 'PRY-7',
      titulo: 'Acueducto',
      estado: 'enviado',
      categoria: 'Educación',
      creadoEl: '2026-08-01T00:00:00Z',
      recibidoEl: '2026-08-02T00:00:00Z',
    },
  ],
  page: { totalElements: 1, totalPages: 1 },
};

/**
 * El armazón es lo que traduce entre la URL y el recorte, en los dos sentidos.
 * Por eso se prueba con el enrutador de verdad y no con un doble: lo que hay que
 * comprobar es justamente que la dirección quede escrita.
 */
describe('ArmazonAnalisis · el recorte vive en la URL', () => {
  let router: Router;
  let harness: RouterTestingHarness;

  const abrir = async (url: string) => {
    harness = await RouterTestingHarness.create();
    const componente = await harness.navigateByUrl(url, ArmazonAnalisis);
    await harness.fixture.whenStable();
    harness.fixture.detectChanges();
    return componente as unknown as {
      recorte(): {
        estados: readonly string[];
        categoriaId: string | null;
        zona: readonly string[];
        proyectos: readonly string[];
      };
      cambiarRecorte(recorte: unknown): void;
      abrirPagina(id: string): void;
      abrirVista(vista: 'tablero' | 'seleccion'): void;
      hayQueEnsenarSeleccion(): boolean;
      vista(): string;
    };
  };

  const url = () => router.url;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'analisis', component: ArmazonAnalisis }]),
        { provide: DashboardService, useValue: { obtenerResumen: vi.fn().mockResolvedValue(RESUMEN) } },
        { provide: ProyectosService, useValue: { catalogo: vi.fn().mockResolvedValue(CATALOGO) } },
        {
          provide: CatalogosService,
          useValue: {
            categorias: vi.fn().mockResolvedValue([{ id: '4', nombre: 'Educación' }]),
            tiposDeProyecto: vi.fn().mockResolvedValue([]),
          },
        },
        { provide: TerritorioService, useValue: { regiones: vi.fn().mockResolvedValue([]) } },
        {
          provide: TaxonomiaService,
          useValue: { obtenerArbol: vi.fn().mockResolvedValue({ universidades: [] }) },
        },
        {
          provide: SesionService,
          useValue: { usuario: () => ({ nombre: 'Ana', rol: 'administrador' }) },
        },
      ],
    });
    router = TestBed.inject(Router);
    localStorage.clear();
  });

  /**
   * Lo que hace que un recorte se pueda compartir y sobreviva a recargar. Abrir
   * la dirección **es** el caso de recargar: el componente se construye de cero y
   * lo único que tiene es la URL.
   */
  it('un recorte escrito en la dirección se restituye al abrirla', async () => {
    const componente = await abrir(
      '/analisis?estados=enviado,aprobado&categoria=4&zona=1/12&proyectos=7,9',
    );

    expect(componente.recorte().estados).toEqual(['enviado', 'aprobado']);
    expect(componente.recorte().categoriaId).toBe('4');
    expect(componente.recorte().zona).toEqual(['1', '12']);
    expect(componente.recorte().proyectos).toEqual(['7', '9']);
  });

  it('cambiar el recorte lo escribe en la dirección', async () => {
    const componente = await abrir('/analisis');

    componente.cambiarRecorte({
      estados: ['devuelto'],
      categoriaId: '4',
      zona: [],
      entidad: [],
      ano: 2025,
      creadoDesde: null,
      texto: null,
      tipoId: null,
      ods: [],
      proyectos: [],
    });
    await harness.fixture.whenStable();

    expect(url()).toContain('estados=devuelto');
    expect(url()).toContain('categoria=4');
    expect(url()).toContain('ano=2025');
  });

  /**
   * Quitar un eje tiene que **borrarlo** de la dirección, no dejar de mencionarlo:
   * estas pantallas navegan fusionando parámetros, y el que no viene se queda como
   * estaba. Sin esto, «limpiar todo» parece funcionar hasta que se recarga.
   */
  it('limpiar todo los quita de la dirección de verdad', async () => {
    const componente = await abrir('/analisis?estados=enviado&categoria=4&ano=2025&proyectos=7');

    componente.cambiarRecorte({
      estados: [],
      categoriaId: null,
      zona: [],
      entidad: [],
      ano: null,
      creadoDesde: null,
      texto: null,
      tipoId: null,
      ods: [],
      proyectos: [],
    });
    await harness.fixture.whenStable();

    expect(url()).not.toContain('estados=');
    expect(url()).not.toContain('categoria=');
    expect(url()).not.toContain('ano=');
    expect(url()).not.toContain('proyectos=');
  });

  it('la selección se mantiene al cambiar de página del tablero', async () => {
    const componente = await abrir('/analisis?proyectos=7,9&categoria=4');

    componente.abrirPagina('estado-y-tiempo');
    await harness.fixture.whenStable();
    harness.fixture.detectChanges();

    expect(componente.recorte().proyectos).toEqual(['7', '9']);
    expect(componente.recorte().categoriaId).toBe('4');
    expect(url()).toContain('proyectos=7,9');
  });

  it('el recorte también sobrevive al pasar del tablero a la selección y volver', async () => {
    const componente = await abrir('/analisis?proyectos=7&estados=enviado');

    componente.abrirVista('seleccion');
    await harness.fixture.whenStable();
    harness.fixture.detectChanges();
    expect(componente.vista()).toBe('seleccion');

    componente.abrirVista('tablero');
    await harness.fixture.whenStable();
    harness.fixture.detectChanges();

    expect(componente.vista()).toBe('tablero');
    expect(componente.recorte().proyectos).toEqual(['7']);
    expect(componente.recorte().estados).toEqual(['enviado']);
  });

  describe('la entrada «Selección» del panel izquierdo', () => {
    it('no está al entrar sin proyectos elegidos', async () => {
      const componente = await abrir('/analisis');

      expect(componente.hayQueEnsenarSeleccion()).toBe(false);
      expect(harness.fixture.nativeElement.textContent).not.toContain('Selección');
    });

    it('aparece al llegar con una selección hecha desde el catálogo', async () => {
      const componente = await abrir('/analisis?proyectos=7,9');

      expect(componente.hayQueEnsenarSeleccion()).toBe(true);
      expect(harness.fixture.nativeElement.textContent).toContain('Selección');
    });

    /** Quien acaba de usar una entrada no debería tener que buscarla otra vez. */
    it('se queda puesta al volver al tablero', async () => {
      const componente = await abrir('/analisis');

      componente.abrirVista('seleccion');
      await harness.fixture.whenStable();
      componente.abrirVista('tablero');
      await harness.fixture.whenStable();
      harness.fixture.detectChanges();

      expect(componente.hayQueEnsenarSeleccion()).toBe(true);
    });
  });
});
