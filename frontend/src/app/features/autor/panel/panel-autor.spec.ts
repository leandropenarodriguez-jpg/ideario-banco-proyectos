import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { CatalogosService } from '../../../core/data/catalogos.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { TerritorioService } from '../../../core/data/territorio.service';
import { ProyectoDeAutor } from '../../../core/models/modelos';
import { PanelAutor } from './panel-autor';

const ENVIADO: ProyectoDeAutor = {
  id: '7',
  codigo: 'PRY-2026-0007',
  titulo: 'Desalinizador solar para comunidades dispersas',
  estado: 'en_revision',
  ano: 2026,
  categoria: 'Ingeniería y Tecnología',
  ubicacion: { departamento: 'La Guajira', municipio: 'Riohacha' },
  paso: { clave: 'envio', numero: 5, total: 5 },
  creadoEl: '2026-08-01T10:00:00Z',
  actualizadoEl: '2026-08-03T10:00:00Z',
  recibidoEl: '2026-08-03T10:00:00Z',
};

const BORRADOR: ProyectoDeAutor = {
  id: '9',
  codigo: 'PRY-2026-0009',
  titulo: 'Sin terminar',
  estado: 'borrador',
  ano: null,
  categoria: null,
  ubicacion: null,
  paso: { clave: 'ubicacion', numero: 3, total: 5 },
  creadoEl: '2026-08-10T10:00:00Z',
  actualizadoEl: '2026-08-10T12:00:00Z',
  recibidoEl: null,
};

/** Lo que devuelve el servidor para cada bandeja en cada prueba. */
function paginaCon(proyectos: ProyectoDeAutor[]) {
  return { content: proyectos, page: { totalElements: proyectos.length, totalPages: 1 } };
}

describe('bandejas del autor', () => {
  let fixture: ComponentFixture<PanelAutor>;
  let misProyectos: ReturnType<typeof vi.fn>;

  async function montar(porBandeja: Record<string, ProyectoDeAutor[]>) {
    misProyectos = vi.fn(async (bandeja: string) => paginaCon(porBandeja[bandeja] ?? []));

    await TestBed.configureTestingModule({
      imports: [PanelAutor],
      providers: [
        provideRouter([]),
        {
          provide: ProyectosService,
          useValue: {
            misProyectos,
            cupoDeBorradores: vi.fn().mockResolvedValue({ borradores: 2, maximo: 30 }),
          },
        },
        // Los catálogos de la barra de filtros no son objeto de estas pruebas,
        // pero sin ellos el componente pediría por red al construirse.
        { provide: CatalogosService, useValue: { categorias: vi.fn().mockResolvedValue([]) } },
        { provide: TerritorioService, useValue: { regiones: vi.fn().mockResolvedValue([]) } },
        {
          provide: TaxonomiaService,
          useValue: { obtenerArbol: vi.fn().mockResolvedValue({ universidades: [] }) },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(PanelAutor);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  /** Pulsar y esperar: la consulta de la otra bandeja va al servidor. */
  async function cambiarABorradores(raiz: HTMLElement): Promise<void> {
    const botones = [...raiz.querySelectorAll('.vista-cambio button')] as HTMLButtonElement[];
    botones.find((boton) => boton.textContent?.includes('Borradores'))?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  /** El conmutador arranca en la bandeja de lo enviado, no en los borradores. */
  it('abre en «Mis proyectos» y pide esa bandeja al servidor', async () => {
    const raiz = await montar({ proyectos: [ENVIADO] });

    expect(misProyectos).toHaveBeenCalledWith('proyectos', expect.anything(), 0, expect.any(Number));
    expect(raiz.textContent).toContain('Desalinizador solar');
  });

  /**
   * Cambiar de bandeja vuelve a consultar: al contrario que el conmutador de
   * caras del administrador, aquí la segunda lista no está en memoria porque no
   * se ha pedido nunca.
   */
  it('al pulsar «Borradores» consulta la otra bandeja y cambia lo que enseña', async () => {
    const raiz = await montar({ proyectos: [ENVIADO], borradores: [BORRADOR] });

    const botones = [...raiz.querySelectorAll('.vista-cambio button')] as HTMLButtonElement[];
    botones.find((b) => b.textContent?.includes('Borradores'))?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(misProyectos).toHaveBeenCalledWith(
      'borradores',
      expect.anything(),
      0,
      expect.any(Number),
    );
    expect(raiz.textContent).toContain('Sin terminar');
    expect(raiz.textContent).not.toContain('Desalinizador solar');
  });

  /**
   * Lo que el cliente señaló: en Borradores no pinta un estado. Todos son
   * borradores, así que la insignia repetía el rótulo de la pantalla en cada
   * ficha; y la que aparecía en la captura —«En revisión», «Publicado»— venía de
   * un servidor viejo que ignoraba la bandeja.
   */
  it('en Borradores no hay insignia de estado, hay paso y última escritura', async () => {
    const raiz = await montar({ proyectos: [ENVIADO], borradores: [BORRADOR] });
    await cambiarABorradores(raiz);

    expect(raiz.querySelector('app-estado-badge')).toBeNull();
    expect(raiz.textContent).toContain('Paso 3 de 5');
    expect(raiz.textContent).toContain('Guardado hace');
  });

  /** Y en la otra bandeja el estado sigue estando, que ahí sí distingue. */
  it('en Mis proyectos la insignia de estado se conserva', async () => {
    const raiz = await montar({ proyectos: [ENVIADO] });

    expect(raiz.querySelector('app-estado-badge')).not.toBeNull();
    expect(raiz.textContent).not.toContain('Paso ');
  });

  /**
   * El paso es un marcador de posición, no un progreso: sale del servidor con su
   * número y su total, y la pantalla no los cuenta por su cuenta. Si los contara,
   * el día que el formulario gane un paso diría «de 5» sobre seis.
   */
  it('el paso se pinta con el número y el total que manda el servidor', async () => {
    const raiz = await montar({
      proyectos: [],
      borradores: [{ ...BORRADOR, paso: { clave: 'formulacion', numero: 2, total: 6 } }],
    });
    await cambiarABorradores(raiz);

    expect(raiz.textContent).toContain('Paso 2 de 6');
  });

  /** El estado de pulsado no puede vivir solo en el color de la pastilla. */
  it('anuncia qué bandeja está puesta', async () => {
    const raiz = await montar({ proyectos: [ENVIADO] });

    const botones = [...raiz.querySelectorAll('.vista-cambio button')] as HTMLButtonElement[];
    const mios = botones.find((b) => b.textContent?.includes('Mis proyectos'));
    const borradores = botones.find((b) => b.textContent?.includes('Borradores'));

    expect(mios?.getAttribute('aria-pressed')).toBe('true');
    expect(borradores?.getAttribute('aria-pressed')).toBe('false');
  });

  /**
   * Los dos vacíos no dicen lo mismo, y el de «no has empezado» tiene que llevar
   * la salida: mandar a «probar con otros filtros» cuando no hay filtros puestos
   * es mandar a buscar lo que no existe.
   */
  it('el vacío de cada bandeja habla de esa bandeja y ofrece empezar', async () => {
    const raiz = await montar({ proyectos: [], borradores: [] });

    expect(raiz.textContent).toContain('Todavía no has enviado ningún proyecto');
    expect(raiz.textContent).toContain('Nuevo proyecto');

    const botones = [...raiz.querySelectorAll('.vista-cambio button')] as HTMLButtonElement[];
    botones.find((b) => b.textContent?.includes('Borradores'))?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(raiz.textContent).toContain('No tienes borradores');
    expect(raiz.textContent).not.toContain('Todavía no has enviado');
  });

  /**
   * El tope existe en el servidor; toparse con él sin haberlo visto venir es la
   * forma más rápida de acabar en soporte. Solo se enseña donde se aplica.
   */
  it('enseña el cupo en borradores y no en la otra bandeja', async () => {
    const raiz = await montar({ proyectos: [ENVIADO], borradores: [BORRADOR] });

    expect(raiz.textContent).not.toContain('de 30 borradores');

    const botones = [...raiz.querySelectorAll('.vista-cambio button')] as HTMLButtonElement[];
    botones.find((b) => b.textContent?.includes('Borradores'))?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(raiz.textContent).toContain('2 de 30 borradores');
  });

  /**
   * En la bandeja propia todos los proyectos son suyos: repetir su nombre en
   * cada tarjeta ocuparía media ficha para decir lo que ya dice la pantalla, y
   * el servidor ni siquiera lo manda.
   */
  it('las tarjetas no llevan bloque de autor y enlazan al formulario propio', async () => {
    const raiz = await montar({ proyectos: [ENVIADO] });

    expect(raiz.textContent).not.toContain('Procedencia sin indicar');
    expect(raiz.querySelector('app-avatar')).toBeNull();
    expect(raiz.querySelector('a')?.getAttribute('href')).toContain('/autor/proyectos/7/editar');
  });

  it('permite filtrar Mis proyectos por estado y oculta esos chips en Borradores', async () => {
    const raiz = await montar({ proyectos: [ENVIADO], borradores: [BORRADOR] });

    const chipDevueltos = Array.from(
      raiz.querySelectorAll('.estado-chip') as NodeListOf<HTMLButtonElement>,
    ).find((b) => b.textContent?.trim() === 'Devueltos');
    expect(chipDevueltos).toBeDefined();

    chipDevueltos?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(misProyectos).toHaveBeenLastCalledWith(
      'proyectos',
      expect.objectContaining({ estados: ['devuelto'] }),
      0,
      expect.any(Number),
    );

    await cambiarABorradores(raiz);
    expect(raiz.querySelector('.estados-rapidos')).toBeNull();
  });
});
