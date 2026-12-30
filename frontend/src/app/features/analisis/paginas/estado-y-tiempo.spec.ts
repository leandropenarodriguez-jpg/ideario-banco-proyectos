import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';

import { DashboardService } from '../../../core/data/dashboard.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { TableroService } from '../tablero.service';
import { EstadoYTiempo } from './estado-y-tiempo';

const RESUMEN = {
  indicadores: [],
  enviosPorMes: [
    { mes: 'jul', valor: 4 },
    { mes: 'ago', valor: 9 },
  ],
  porEstado: [
    { clave: 'publicado', etiqueta: 'Publicado', valor: 12 },
    { clave: 'enviado', etiqueta: 'Enviado', valor: 3 },
    { clave: 'borrador', etiqueta: 'Borrador', valor: 7 },
  ],
  porCategoria: [],
  actividadReciente: [],
  proyectosRecientes: [],
};

const EN_COLA = {
  content: [
    {
      id: '1',
      codigo: 'PRY-1',
      titulo: 'Acueducto',
      estado: 'enviado',
      creadoEl: '2026-08-01T00:00:00Z',
      recibidoEl: new Date(Date.now() - 5 * 60 * 60 * 1000).toISOString(),
    },
  ],
  page: { totalElements: 1, totalPages: 1 },
};

describe('EstadoYTiempo', () => {
  let dashboard: { obtenerResumen: ReturnType<typeof vi.fn> };
  let proyectos: { catalogo: ReturnType<typeof vi.fn> };

  const montar = async (): Promise<ComponentFixture<EstadoYTiempo>> => {
    const fixture = TestBed.createComponent(EstadoYTiempo);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  };

  const texto = (fixture: ComponentFixture<EstadoYTiempo>) =>
    fixture.nativeElement.textContent as string;

  beforeEach(() => {
    dashboard = { obtenerResumen: vi.fn().mockResolvedValue(RESUMEN) };
    proyectos = { catalogo: vi.fn().mockResolvedValue(EN_COLA) };

    TestBed.configureTestingModule({
      providers: [
        TableroService,
        { provide: DashboardService, useValue: dashboard },
        { provide: ProyectosService, useValue: proyectos },
      ],
    });
  });

  it('ordena los estados por el flujo y no por tamaño', async () => {
    // Los estados son una secuencia. Ordenarlos por cuántos hay convertiría el
    // recorrido de un proyecto en un ranking, que no significa nada.
    const fixture = await montar();

    const nombres = Array.from(
      fixture.nativeElement.querySelectorAll('.fila-nombre') as NodeListOf<HTMLElement>,
    ).map((nodo) => nodo.textContent?.trim());

    expect(nombres.slice(0, 3)).toEqual(['Borrador', 'Enviado', 'Publicado']);
  });

  it('cada barra lleva su nombre, así que el color no es lo que distingue', async () => {
    const fixture = await montar();

    expect(fixture.nativeElement.querySelectorAll('.fila-nombre').length).toBeGreaterThan(0);
    expect(texto(fixture)).toContain('Publicado');
  });

  it('ofrece los datos en tabla además de en barras', async () => {
    const fixture = await montar();

    const tablas = fixture.nativeElement.querySelectorAll('.tabla-alterna table');
    expect(tablas.length).toBe(2);
  });

  describe('estados vacíos', () => {
    it('sin proyectos, el reparto por estado lo dice en vez de dibujar nada', async () => {
      dashboard.obtenerResumen.mockResolvedValue({ ...RESUMEN, porEstado: [], enviosPorMes: [] });

      const fixture = await montar();

      expect(texto(fixture)).toContain('Todavía no hay proyectos en el sistema.');
      expect(texto(fixture)).toContain('Todavía no se ha enviado ningún proyecto.');
    });

    it('sin cola, la espera lo dice y no finge un histograma', async () => {
      proyectos.catalogo.mockResolvedValue({
        content: [],
        page: { totalElements: 0, totalPages: 0 },
      });

      const fixture = await montar();

      expect(texto(fixture)).toContain('No hay ningún proyecto esperando validación.');
    });
  });

  describe('cada gráfica falla por su cuenta', () => {
    it('si la cola no se puede calcular, el reparto por estado sigue en pie', async () => {
      proyectos.catalogo.mockRejectedValue(new Error('caído'));

      const fixture = await montar();

      expect(texto(fixture)).toContain('Publicado');
      expect(texto(fixture)).toContain('No se pudo calcular la cola de validación');
    });

    it('si el resumen falla, la cola se sigue enseñando', async () => {
      dashboard.obtenerResumen.mockRejectedValue(new Error('caído'));

      const fixture = await montar();

      expect(texto(fixture)).toContain('No se pudo calcular el reparto por estado');
      expect(texto(fixture)).toContain('Menos de 24 h');
    });
  });

  it('marca la hora en la que llegaron los datos, no en la que se pidieron', async () => {
    const tablero = TestBed.inject(TableroService);
    expect(tablero.ultimaActualizacion()).toBeNull();

    await montar();

    expect(tablero.ultimaActualizacion()).toBeInstanceOf(Date);
  });

  it('recargar desde el armazón vuelve a consultar', async () => {
    const fixture = await montar();
    expect(dashboard.obtenerResumen).toHaveBeenCalledTimes(1);

    TestBed.inject(TableroService).recargar();
    await fixture.whenStable();

    expect(dashboard.obtenerResumen).toHaveBeenCalledTimes(2);
  });
});
