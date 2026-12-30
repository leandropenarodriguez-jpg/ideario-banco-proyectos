import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { CatalogosService } from '../../../core/data/catalogos.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { TerritorioService } from '../../../core/data/territorio.service';
import { ProyectosAdmin } from './proyectos-admin';

const CATALOGO = {
  content: [
    {
      id: '11',
      codigo: 'PRY-11',
      titulo: 'Acueducto de Ciénaga',
      estado: 'aprobado',
      categoria: 'Educación',
      ubicacion: { departamento: 'Magdalena', municipio: 'Ciénaga' },
      autor: { id: '2', nombre: 'Luz Pérez', tipoAutor: 'profesor' },
      creadoEl: '2026-08-01T00:00:00Z',
      recibidoEl: '2026-08-02T00:00:00Z',
    },
    {
      id: '12',
      codigo: 'PRY-12',
      titulo: 'Huerta escolar',
      estado: 'publicado',
      categoria: 'Educación',
      ubicacion: { departamento: 'Magdalena', municipio: 'Santa Marta' },
      autor: { id: '3', nombre: 'Ana Rivera', tipoAutor: 'estudiante' },
      creadoEl: '2026-08-03T00:00:00Z',
      recibidoEl: '2026-08-04T00:00:00Z',
    },
  ],
  page: { totalElements: 2, totalPages: 1 },
};

describe('ProyectosAdmin · elegir proyectos para analizar', () => {
  let fixture: ComponentFixture<ProyectosAdmin>;
  let router: Router;

  const montar = async () => {
    fixture = TestBed.createComponent(ProyectosAdmin);
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  const pulsar = async (boton: HTMLElement) => {
    boton.click();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  /** Los botones de elegir de cada tarjeta, siempre visibles y sin hover. */
  const botonesDeElegir = (raiz: HTMLElement): HTMLButtonElement[] =>
    Array.from(raiz.querySelectorAll('app-tarjeta-proyecto .seleccion'));

  const barra = (raiz: HTMLElement) => raiz.querySelector('app-barra-de-seleccion');

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ProyectosService, useValue: { catalogo: vi.fn().mockResolvedValue(CATALOGO) } },
        {
          provide: CatalogosService,
          useValue: {
            categorias: vi.fn().mockResolvedValue([]),
            tiposDeProyecto: vi.fn().mockResolvedValue([]),
          },
        },
        { provide: TerritorioService, useValue: { regiones: vi.fn().mockResolvedValue([]) } },
        {
          provide: TaxonomiaService,
          useValue: { obtenerArbol: vi.fn().mockResolvedValue({ universidades: [] }) },
        },
      ],
    });
    router = TestBed.inject(Router);
  });

  it('cada tarjeta trae su botón de elegir sin haber pasado el cursor', async () => {
    const raiz = await montar();

    expect(botonesDeElegir(raiz)).toHaveLength(2);
  });

  /**
   * La barra aparece al haber selección, dice **cuántos** y ofrece deshacer. Sin
   * el número hay que contar las tarjetas marcadas para saber qué se va a hacer,
   * y a partir de cinco ya nadie cuenta.
   */
  it('la barra de acciones aparece con la selección y dice cuántos hay', async () => {
    const raiz = await montar();
    expect(barra(raiz)).toBeNull();

    await pulsar(botonesDeElegir(raiz)[0]);
    expect(barra(raiz)?.textContent).toContain('1 proyecto elegido');

    await pulsar(botonesDeElegir(raiz)[1]);
    expect(barra(raiz)?.textContent).toContain('2 proyectos elegidos');
  });

  it('quitar la selección la vacía y hace desaparecer la barra', async () => {
    const raiz = await montar();
    await pulsar(botonesDeElegir(raiz)[0]);

    const quitar = Array.from(raiz.querySelectorAll('app-barra-de-seleccion button')).find(
      (boton) => boton.textContent?.includes('Quitar la selección'),
    ) as HTMLButtonElement;
    await pulsar(quitar);

    expect(barra(raiz)).toBeNull();
  });

  it('volver a pulsar el botón de una tarjeta la saca de la selección', async () => {
    const raiz = await montar();

    await pulsar(botonesDeElegir(raiz)[0]);
    await pulsar(botonesDeElegir(raiz)[0]);

    expect(barra(raiz)).toBeNull();
  });

  describe('la confirmación', () => {
    const abrirConfirmacion = async (raiz: HTMLElement) => {
      await pulsar(botonesDeElegir(raiz)[0]);
      await pulsar(botonesDeElegir(raiz)[1]);
      const analizar = Array.from(raiz.querySelectorAll('app-barra-de-seleccion button')).find(
        (boton) => boton.textContent?.includes('Analizar proyectos'),
      ) as HTMLButtonElement;
      await pulsar(analizar);
    };

    /** Aceptar saca de la pantalla; decir qué va a pasar es lo mínimo. */
    it('dice qué va a pasar y con cuántos proyectos', async () => {
      const raiz = await montar();

      await abrirConfirmacion(raiz);

      const modal = raiz.querySelector('app-confirmar-analisis');
      expect(modal?.textContent).toContain('2 proyectos');
      expect(modal?.textContent).toContain('apartado de análisis');
      // Y avisa de que no cuesta nada: es lo que se pregunta antes de aceptar.
      expect(modal?.textContent).toContain('no se gasta nada');
    });

    it('cancelar la cierra y no navega a ningún sitio', async () => {
      const raiz = await montar();
      const navegar = vi.spyOn(router, 'navigate');
      await abrirConfirmacion(raiz);

      const cancelar = Array.from(
        raiz.querySelectorAll('app-confirmar-analisis button'),
      ).find((boton) => boton.textContent?.trim() === 'Cancelar') as HTMLButtonElement;
      await pulsar(cancelar);

      expect(raiz.querySelector('app-confirmar-analisis')).toBeNull();
      expect(navegar).not.toHaveBeenCalled();
      // La selección sigue puesta: cancelar no la deshace.
      expect(barra(raiz)?.textContent).toContain('2 proyectos elegidos');
    });

    /**
     * La selección viaja **en la dirección** y no en un servicio: el apartado de
     * análisis vive fuera de este armazón, y un servicio no sobreviviría a
     * recargar ni permitiría compartir el enlace.
     */
    it('aceptar abre el análisis ya recortado a la selección', async () => {
      const raiz = await montar();
      const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
      await abrirConfirmacion(raiz);

      const aceptar = Array.from(
        raiz.querySelectorAll('app-confirmar-analisis button'),
      ).find((boton) => boton.textContent?.includes('Abrir el análisis')) as HTMLButtonElement;
      await pulsar(aceptar);

      expect(navegar).toHaveBeenCalledTimes(1);
      const [ruta, opciones] = navegar.mock.calls[0];
      expect(ruta).toEqual(['/analisis']);
      expect((opciones as { queryParams: Record<string, unknown> }).queryParams['proyectos']).toBe(
        '11,12',
      );
    });
  });
});
