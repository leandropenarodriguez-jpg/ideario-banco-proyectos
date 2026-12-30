import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { SesionService } from '../../../core/auth/sesion.service';
import { CatalogosService } from '../../../core/data/catalogos.service';
import { DashboardService } from '../../../core/data/dashboard.service';
import { ExportacionService } from '../../../core/data/exportacion.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { ValidacionService } from '../../../core/data/validacion.service';
import { PanelAdmin } from './panel-admin';

/**
 * El resumen global del servidor. Ninguna de sus cifras se puede recortar —el
 * endpoint no acepta parámetros—, así que es lo que el panel enseña **sin**
 * filtros y lo que tiene que dejar de enseñar en cuanto haya uno.
 */
const RESUMEN = {
  indicadores: [
    { etiqueta: 'Proyectos totales', valor: 40, nota: '+5 en agosto' },
    { etiqueta: 'Pendientes de revisión', valor: 9, nota: '6 enviados · 3 en revisión' },
    { etiqueta: 'Aprobados', valor: 20, nota: '12 ya publicados' },
    { etiqueta: 'Usuarios registrados', valor: 77, nota: '2 profesores por aprobar' },
  ],
  enviosPorMes: [
    { mes: 'jul', valor: 14 },
    { mes: 'ago', valor: 26 },
  ],
  porEstado: [
    { clave: 'borrador', etiqueta: 'Borrador', valor: 11 },
    { clave: 'enviado', etiqueta: 'Enviado', valor: 6 },
    { clave: 'aprobado', etiqueta: 'Aprobado', valor: 8 },
    { clave: 'publicado', etiqueta: 'Publicado', valor: 12 },
  ],
  porCategoria: [
    { clave: 'edu', etiqueta: 'Educación', valor: 25 },
    { clave: 'salud', etiqueta: 'Ciencias de la Salud', valor: 15 },
  ],
  actividadReciente: [
    { id: 'a1', tipo: 'envio', descripcion: 'Ana envió «Acueducto»', codigoProyecto: 'PRY-1', fecha: '2026-08-16T10:00:00Z' },
  ],
  proyectosRecientes: [
    {
      id: '90',
      codigo: 'PRY-90',
      titulo: 'Proyecto global del resumen',
      categoria: 'Educación',
      ubicacion: { departamento: 'Magdalena', municipio: 'Santa Marta' },
      estado: 'publicado',
      autor: { id: '1', nombre: 'Ana Rivera', tipoAutor: 'estudiante' },
      recibidoEl: '2026-08-15T10:00:00Z',
    },
  ],
};

/** El catálogo recortado por categoría. Dos filas, en dos estados distintos. */
const CATALOGO = {
  content: [
    {
      id: '1',
      codigo: 'PRY-1',
      titulo: 'Acueducto de Ciénaga',
      estado: 'enviado',
      categoria: 'Ciencias de la Salud',
      ubicacion: { departamento: 'Magdalena', municipio: 'Ciénaga' },
      autor: { id: '2', nombre: 'Luz Pérez', tipoAutor: 'profesor' },
      creadoEl: '2026-08-01T00:00:00Z',
      recibidoEl: '2026-08-02T00:00:00Z',
    },
    {
      id: '2',
      codigo: 'PRY-2',
      titulo: 'Huerta escolar',
      estado: 'publicado',
      categoria: 'Ciencias de la Salud',
      ubicacion: null,
      autor: null,
      creadoEl: '2026-08-03T00:00:00Z',
      recibidoEl: '2026-08-04T00:00:00Z',
    },
  ],
  page: { totalElements: 2, totalPages: 1 },
};

const BANDEJA = [
  {
    id: '1',
    codigo: 'PRY-1',
    titulo: 'Acueducto de Ciénaga',
    estado: 'enviado',
    autor: 'Luz Pérez',
    grupo: null,
    facultad: null,
    categoria: 'Ciencias de la Salud',
    recibidoEl: '2026-08-02T00:00:00Z',
    adjuntos: 1,
  },
  {
    id: '3',
    codigo: 'PRY-3',
    titulo: 'Sensor de caudal',
    estado: 'en_revision',
    autor: 'Ana Rivera',
    grupo: null,
    facultad: null,
    categoria: 'Ingeniería y Tecnología',
    recibidoEl: '2026-08-05T00:00:00Z',
    adjuntos: 0,
  },
];

describe('PanelAdmin · la barra de filtros global', () => {
  let dashboard: { obtenerResumen: ReturnType<typeof vi.fn> };
  let proyectos: { catalogo: ReturnType<typeof vi.fn> };
  let validacion: { bandeja: ReturnType<typeof vi.fn> };

  const montar = async (): Promise<ComponentFixture<PanelAdmin>> => {
    const fixture = TestBed.createComponent(PanelAdmin);
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  };

  const texto = (fixture: ComponentFixture<PanelAdmin>) =>
    fixture.nativeElement.textContent as string;

  /** Los chips de estado, que ahora viven en la barra y no en la leyenda. */
  const chips = (fixture: ComponentFixture<PanelAdmin>): HTMLButtonElement[] =>
    Array.from(fixture.nativeElement.querySelectorAll('app-filtros-del-panel .filtro-chip'));

  const chip = (fixture: ComponentFixture<PanelAdmin>, etiqueta: string): HTMLButtonElement => {
    const encontrado = chips(fixture).find((boton) => boton.textContent?.includes(etiqueta));
    if (!encontrado) {
      throw new Error(`No hay chip de «${etiqueta}»`);
    }
    return encontrado;
  };

  const pulsar = async (fixture: ComponentFixture<PanelAdmin>, boton: HTMLElement) => {
    boton.click();
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  beforeEach(() => {
    dashboard = { obtenerResumen: vi.fn().mockResolvedValue(RESUMEN) };
    proyectos = { catalogo: vi.fn().mockResolvedValue(CATALOGO) };
    validacion = { bandeja: vi.fn().mockResolvedValue(BANDEJA) };

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: DashboardService, useValue: dashboard },
        { provide: ProyectosService, useValue: proyectos },
        { provide: ValidacionService, useValue: validacion },
        { provide: ExportacionService, useValue: { descargar: vi.fn() } },
        {
          provide: CatalogosService,
          useValue: {
            categorias: vi.fn().mockResolvedValue([
              { id: '1', nombre: 'Educación' },
              { id: '2', nombre: 'Ciencias de la Salud' },
            ]),
            tiposDeProyecto: vi.fn().mockResolvedValue([{ id: '5', nombre: 'Investigación' }]),
          },
        },
        {
          provide: SesionService,
          useValue: { usuario: () => ({ nombre: 'Ana Karina', rol: 'administrador' }) },
        },
      ],
    });
  });

  it('los chips de estado están en la barra de arriba y no en la leyenda del flujo', async () => {
    const fixture = await montar();

    expect(chips(fixture).length).toBe(8);
    // La leyenda del flujo ya no tiene botones: filtrar se hace en un solo sitio.
    expect(
      fixture.nativeElement.querySelectorAll('.pipeline-leyenda button').length,
    ).toBe(0);
  });

  /**
   * El alcance es lo que se decidió: **todo** lo de abajo, no solo la tabla de
   * recientes. Sin filtro las cifras son las del resumen; con filtro, ninguna de
   * las de proyectos puede seguir siéndolo.
   */
  it('un filtro recorta la banda, el flujo, la gráfica, la bandeja y los recientes', async () => {
    const fixture = await montar();
    const componente = fixture.componentInstance as unknown as {
      categoriaElegida: { set(valor: string | null): void };
      indicadores(): readonly { etiqueta: string; valor: number; nota: string }[];
      porEstado(): readonly { clave: string; valor: number }[];
      enviosPorMes(): readonly { mes: string; valor: number }[];
      porCategoria(): readonly { etiqueta: string; valor: number }[];
      proyectosVisibles(): readonly { titulo: string }[];
      pendientes(): number;
    };

    // Sin recorte: las cifras del servidor, tal cual.
    expect(componente.indicadores()[0].valor).toBe(40);
    expect(texto(fixture)).toContain('Proyecto global del resumen');

    componente.categoriaElegida.set('2');
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    // Banda: el total pasa a ser el del recorte, exacto.
    expect(componente.indicadores()[0].valor).toBe(2);
    // Flujo: los ocho estados con las cifras del recorte.
    expect(componente.porEstado().find((fila) => fila.clave === 'borrador')?.valor).toBe(0);
    expect(componente.porEstado().find((fila) => fila.clave === 'enviado')?.valor).toBe(1);
    // Gráfica: la serie se rehace, ya no es la del servidor.
    expect(componente.enviosPorMes().reduce((suma, punto) => suma + punto.valor, 0)).toBe(2);
    // Por categoría: solo la que se filtró.
    expect(componente.porCategoria()).toHaveLength(1);
    // Recientes: los del recorte, no el del resumen global.
    expect(componente.proyectosVisibles().map((fila) => fila.titulo)).toEqual([
      'Huerta escolar',
      'Acueducto de Ciénaga',
    ]);
    // Bandeja: el servidor la recorta por su parámetro propio.
    expect(validacion.bandeja).toHaveBeenLastCalledWith({ categoriaId: '2' });
  });

  /**
   * La cifra del cuarto indicador no es de proyectos —son usuarios— y por eso no
   * se recorta. Que no se recorte tiene que estar escrito: una cifra global en una
   * banda recortada se lee como recortada, y nadie sospecha de un número que no
   * da error.
   */
  it('el indicador de usuarios se queda global y lo dice', async () => {
    const fixture = await montar();
    const componente = fixture.componentInstance as unknown as {
      categoriaElegida: { set(valor: string | null): void };
      indicadores(): readonly { valor: number; nota: string }[];
    };

    componente.categoriaElegida.set('2');
    await fixture.whenStable();
    fixture.detectChanges();

    const usuarios = componente.indicadores()[3];
    expect(usuarios.valor).toBe(77);
    expect(usuarios.nota).toContain('no depende del recorte');
  });

  /** Una consulta por cambio de filtro, no seis. */
  it('no dispara una consulta por bloque de la pantalla', async () => {
    const fixture = await montar();
    const componente = fixture.componentInstance as unknown as {
      categoriaElegida: { set(valor: string | null): void };
    };
    proyectos.catalogo.mockClear();
    validacion.bandeja.mockClear();

    componente.categoriaElegida.set('2');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(proyectos.catalogo).toHaveBeenCalledTimes(1);
    expect(validacion.bandeja).toHaveBeenCalledTimes(1);
  });

  describe('lo que los chips ya tenían resuelto y no se pierde al subirlos', () => {
    it('selección múltiple, que se suma con O', async () => {
      const fixture = await montar();

      await pulsar(fixture, chip(fixture, 'Enviado'));
      await pulsar(fixture, chip(fixture, 'Publicado'));

      expect(chip(fixture, 'Enviado').getAttribute('aria-pressed')).toBe('true');
      expect(chip(fixture, 'Publicado').getAttribute('aria-pressed')).toBe('true');
      expect(chip(fixture, 'Borrador').getAttribute('aria-pressed')).toBe('false');
    });

    it('el grupo se anuncia como tal y cada chip dice si está pulsado', async () => {
      const fixture = await montar();
      const grupo = fixture.nativeElement.querySelector(
        'app-filtros-del-panel [role="group"]',
      ) as HTMLElement;

      expect(grupo.getAttribute('aria-label')).toBeTruthy();
      expect(chips(fixture).every((boton) => boton.hasAttribute('aria-pressed'))).toBe(true);
    });

    it('volver a pulsar el mismo chip lo suelta', async () => {
      const fixture = await montar();

      await pulsar(fixture, chip(fixture, 'Enviado'));
      await pulsar(fixture, chip(fixture, 'Enviado'));

      expect(chip(fixture, 'Enviado').getAttribute('aria-pressed')).toBe('false');
    });

    it('los segmentos del flujo que no están elegidos se atenúan, no desaparecen', async () => {
      const fixture = await montar();

      await pulsar(fixture, chip(fixture, 'Enviado'));

      const segmentos = Array.from(
        fixture.nativeElement.querySelectorAll('.pipeline-barra .seg'),
      ) as HTMLElement[];
      expect(segmentos).toHaveLength(8);
      expect(segmentos.filter((seg) => seg.classList.contains('atenuado'))).toHaveLength(7);
    });

    it('«Limpiar N» dice cuántos hay puestos y los quita de verdad', async () => {
      const fixture = await montar();

      await pulsar(fixture, chip(fixture, 'Enviado'));
      const limpiar = fixture.nativeElement.querySelector(
        'app-filtros-del-panel .limpiar',
      ) as HTMLButtonElement;
      expect(limpiar.textContent).toContain('1');

      await pulsar(fixture, limpiar);

      expect(chips(fixture).some((boton) => boton.getAttribute('aria-pressed') === 'true')).toBe(
        false,
      );
      expect(fixture.nativeElement.querySelector('app-filtros-del-panel .limpiar')).toBeNull();
    });

    /**
     * Un estado vacío que solo dice «no hay nada» deja al usuario buscando el
     * filtro que lo provocó. El que trae el botón lo deshace donde ocurrió.
     */
    it('el estado vacío por filtro trae su propia forma de deshacerlo', async () => {
      proyectos.catalogo.mockResolvedValue({
        content: [],
        page: { totalElements: 0, totalPages: 0 },
      });
      const fixture = await montar();

      await pulsar(fixture, chip(fixture, 'Archivado'));

      expect(texto(fixture)).toContain('Quitar filtros');
      const quitar = Array.from(
        fixture.nativeElement.querySelectorAll('button'),
      ).find((boton) => (boton as HTMLElement).textContent?.trim() === 'Quitar filtros') as
        | HTMLButtonElement
        | undefined;
      expect(quitar).toBeTruthy();

      await pulsar(fixture, quitar as HTMLButtonElement);

      expect(chips(fixture).some((boton) => boton.getAttribute('aria-pressed') === 'true')).toBe(
        false,
      );
    });
  });

  /**
   * El tipo existe en la base y se captura al crear el proyecto, pero ninguna
   * consulta de listado con sesión lo acepta. Sale declarado y apagado, con el
   * motivo: un control que no hace nada y no dice por qué es una falsa promesa.
   */
  it('el eje de tipo se declara con su motivo a la vista', async () => {
    const fixture = await montar();
    const fichas = Array.from(
      fixture.nativeElement.querySelectorAll('app-filtros-del-panel .ficha'),
    ) as HTMLElement[];
    const tipo = fichas.find((ficha) => ficha.textContent?.includes('Tipo'));

    expect(tipo).toBeTruthy();
    await pulsar(fixture, tipo as HTMLElement);

    expect(texto(fixture)).toContain('todavía no filtra por tipo');
    // Y su lista es la taxonomía real, no una inventada, con todo inhabilitado.
    const opciones = Array.from(
      fixture.nativeElement.querySelectorAll('app-filtros-del-panel [data-opcion]'),
    ) as HTMLElement[];
    expect(opciones.some((opcion) => opcion.textContent?.includes('Investigación'))).toBe(true);
  });
});
