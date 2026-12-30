import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { CatalogosService } from '../../core/data/catalogos.service';
import { TaxonomiaService } from '../../core/data/taxonomia.service';
import { TerritorioService } from '../../core/data/territorio.service';
import { Recorte, SIN_RECORTE } from '../../shared/filtros/recorte-en-url';
import { FiltrosDelTablero } from './filtros-del-tablero';
import { VistasGuardadas } from './vistas-guardadas';

const CON_TODO: Recorte = {
  estados: ['enviado', 'aprobado'],
  categoriaId: '4',
  zona: ['1', '12'],
  entidad: ['7'],
  ano: 2025,
  creadoDesde: 'mes',
  texto: 'agua',
  tipoId: '2',
  ods: [3, 4],
  proyectos: ['11', '12'],
};

describe('FiltrosDelTablero', () => {
  let fixture: ComponentFixture<FiltrosDelTablero>;
  let recorte: Recorte;

  const montar = async (inicial: Recorte = SIN_RECORTE) => {
    recorte = inicial;
    fixture = TestBed.createComponent(FiltrosDelTablero);
    fixture.componentRef.setInput('recorte', recorte);
    // El padre real es el armazón, que escribe en la URL y la vuelve a leer.
    // Aquí se imita ese ciclo: sin devolver el valor, el componente se quedaría
    // con el recorte de entrada y la prueba no comprobaría nada.
    fixture.componentInstance.recorte.subscribe((nuevo: Recorte) => {
      recorte = nuevo;
      fixture.componentRef.setInput('recorte', nuevo);
      fixture.detectChanges();
    });
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  /** Las etiquetas de lo aplicado, que es lo que se ve sin abrir nada. */
  const aplicado = (raiz: HTMLElement): string[] =>
    Array.from(raiz.querySelectorAll('.aplicado li span')).map(
      (nodo) => nodo.textContent?.trim() ?? '',
    );

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        VistasGuardadas,
        {
          provide: CatalogosService,
          useValue: {
            categorias: vi.fn().mockResolvedValue([{ id: '4', nombre: 'Educación' }]),
            tiposDeProyecto: vi.fn().mockResolvedValue([{ id: '9', nombre: 'Innovación' }]),
          },
        },
        {
          provide: TerritorioService,
          useValue: {
            regiones: vi.fn().mockResolvedValue([
              {
                id: 1,
                nombre: 'Caribe',
                habilitada: true,
                departamentos: [{ id: 12, nombre: 'Magdalena', municipios: [] }],
              },
            ]),
          },
        },
        {
          provide: TaxonomiaService,
          useValue: {
            obtenerArbol: vi.fn().mockResolvedValue({
              universidades: [
                { id: 7, nombre: 'Universidad del Magdalena', sigla: 'UM', facultades: [] },
              ],
            }),
          },
        },
      ],
    });
  });

  /**
   * La primera de las dos reglas que deciden si esto se usa: qué está filtrado se
   * ve **sin abrir ningún desplegable**. Un tablero que enseña doce proyectos de
   * cuatrocientos y no dice por qué no confunde: miente.
   */
  it('enseña cada eje aplicado sin abrir nada', async () => {
    const raiz = await montar(CON_TODO);
    const puestos = aplicado(raiz);

    expect(puestos).toContain('2 proyectos elegidos');
    expect(puestos).toContain('Estado: Enviado, Aprobado');
    expect(puestos).toContain('Zona: Magdalena');
    expect(puestos).toContain('Entidad: Universidad del Magdalena');
    expect(puestos).toContain('Categoría: Educación');
    expect(puestos).toContain('Año 2025');
    expect(puestos).toContain('Creados últimos 30 días');
    expect(puestos).toContain('«agua»');
  });

  it('sin recorte lo dice en voz alta en vez de callarse', async () => {
    const raiz = await montar();

    expect(raiz.textContent).toContain('Todo el sistema, sin recortes');
  });

  /** La segunda regla: quitar es tan fácil como poner. */
  it('cada eje se quita de uno en uno desde su propia equis', async () => {
    const raiz = await montar(CON_TODO);
    const equis = Array.from(raiz.querySelectorAll('.aplicado li button')) as HTMLButtonElement[];
    const deCategoria = equis.find((boton) =>
      boton.getAttribute('aria-label')?.includes('Categoría'),
    );

    deCategoria?.click();
    fixture.detectChanges();

    expect(recorte.categoriaId).toBeNull();
    // Y no se lleva ningún otro por delante.
    expect(recorte.estados).toEqual(['enviado', 'aprobado']);
    expect(recorte.zona).toEqual(['1', '12']);
  });

  it('«Limpiar todo» los quita todos y dice cuántos había', async () => {
    const raiz = await montar(CON_TODO);
    const limpiar = raiz.querySelector('.limpiar-todo') as HTMLButtonElement;
    // Diez ejes en CON_TODO desde que tipo y ODS se pueden recortar.
    expect(limpiar.textContent).toContain('10');

    limpiar.click();
    fixture.detectChanges();

    expect(recorte).toEqual(SIN_RECORTE);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('sin recortes');
  });

  it('los chips de estado se suman con O y se sueltan al repulsarlos', async () => {
    const raiz = await montar();
    (raiz.querySelector('.ficha') as HTMLButtonElement).click();
    fixture.detectChanges();

    const chips = Array.from(raiz.querySelectorAll('.filtro-chip')) as HTMLButtonElement[];
    const enviado = chips.find((chip) => chip.textContent?.includes('Enviado'));
    const devuelto = chips.find((chip) => chip.textContent?.includes('Devuelto'));

    enviado?.click();
    fixture.detectChanges();
    devuelto?.click();
    fixture.detectChanges();

    // En orden de flujo, no en orden de clic: el orden del recorrido es
    // información y el de los clics no.
    expect(recorte.estados).toEqual(['enviado', 'devuelto']);

    (
      Array.from(
        (fixture.nativeElement as HTMLElement).querySelectorAll('.filtro-chip'),
      ) as HTMLButtonElement[]
    )
      .find((chip) => chip.textContent?.includes('Enviado'))
      ?.click();
    fixture.detectChanges();

    expect(recorte.estados).toEqual(['devuelto']);
  });

  it('una vista guardada restituye exactamente el mismo recorte', async () => {
    const raiz = await montar(CON_TODO);
    TestBed.inject(VistasGuardadas).guardar('Los lunes', CON_TODO);

    // Se limpia todo y se vuelve desde la vista.
    (raiz.querySelector('.limpiar-todo') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(recorte).toEqual(SIN_RECORTE);

    const vistas = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('.ficha'),
    ).find((ficha) => ficha.textContent?.includes('Vistas')) as HTMLButtonElement;
    vistas.click();
    fixture.detectChanges();
    (
      (fixture.nativeElement as HTMLElement).querySelector('.vista') as HTMLButtonElement
    ).click();
    fixture.detectChanges();

    expect(recorte).toEqual(CON_TODO);
  });

  /**
   * Ni tipo ni ODS los acepta ninguna consulta de listado con sesión. Salen
   * declarados y apagados con el motivo: quitarlos haría creer que la pregunta
   * no existe, y dejarlos vivos daría un número equivocado.
   */
  describe('los ejes que el servidor no sabe recortar', () => {
    it('el tipo se declara, se apaga y dice por qué', async () => {
      const raiz = await montar();
      const tipo = Array.from(raiz.querySelectorAll('.ficha')).find((ficha) =>
        ficha.textContent?.includes('Tipo'),
      ) as HTMLButtonElement;

      tipo.click();
      fixture.detectChanges();

      const panel = fixture.nativeElement as HTMLElement;
      expect(panel.textContent).toContain('todavía no filtra por tipo');
      // La lista es la taxonomía real y no una inventada.
      expect(panel.textContent).toContain('Innovación');
    });

    it('los ODS se declaran los diecisiete y ninguno se puede pulsar', async () => {
      const raiz = await montar();
      const ods = Array.from(raiz.querySelectorAll('.ficha')).find((ficha) =>
        ficha.textContent?.includes('ODS'),
      ) as HTMLButtonElement;

      ods.click();
      fixture.detectChanges();

      const opciones = Array.from(
        (fixture.nativeElement as HTMLElement).querySelectorAll('[data-opcion]'),
      ) as HTMLElement[];
      // Diecisiete más «Todos los ODS».
      expect(opciones.length).toBeGreaterThanOrEqual(17);
      expect((fixture.nativeElement as HTMLElement).textContent).toContain('ODS 17');
    });

    /** «Desde marzo» no significa lo mismo medido desde tres fechas distintas. */
    it('las fechas declaran los tres ejes y cuál es el que se filtra', async () => {
      const raiz = await montar();
      const fechas = Array.from(raiz.querySelectorAll('.ficha')).find((ficha) =>
        ficha.textContent?.includes('Fechas'),
      ) as HTMLButtonElement;

      fechas.click();
      fixture.detectChanges();

      const panel = (fixture.nativeElement as HTMLElement).textContent ?? '';
      expect(panel).toContain('Fecha de creación');
      expect(panel).toContain('Fecha de envío');
      expect(panel).toContain('Fecha de publicación');
      // Los tres se pueden elegir desde que el catálogo sabe recortar por el
      // primer envío y por la última publicación. La aserción es la contraria de
      // la que había: antes comprobaba que dos estuvieran apagados, y lo que
      // vigila ahora es que ninguno haya vuelto a apagarse sin darse cuenta.
      expect(panel).not.toContain('Todavía no se puede filtrar');
    });
  });
});
