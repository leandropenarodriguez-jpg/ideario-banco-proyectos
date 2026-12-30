import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { vi } from 'vitest';

import { AdjuntosService } from '../../../core/data/adjuntos.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { ValidacionService } from '../../../core/data/validacion.service';
import { ProyectoDetalle as FichaProyecto } from '../../../core/models/modelos';
import { ProyectoDetalle } from './proyecto-detalle';

const ficha: FichaProyecto = {
  id: '42',
  codigo: 'IDE-42',
  estado: 'aprobado',
  grupoId: '7',
  autorId: '11',
  autorPrincipal: 'María Pérez',
  pasoGuardado: 'envio',
  recibidoEl: '2026-08-01T10:00:00Z',
  creadoEl: '2026-07-01T10:00:00Z',
  titulo: 'Proyecto territorial',
  categoriaId: '2',
  tipoId: '3',
  municipioId: '4',
  resumen: 'Resumen',
  planteamientoProblema: 'Problema',
  justificacion: 'Justificación',
  objetivoGeneral: 'Objetivo',
  objetivosEspecificos: ['Objetivo específico'],
  metodologia: 'Metodología',
  impacto: 'Aporte esperado',
  palabrasClave: ['territorio'],
  ano: 2026,
  autorizaPublicacion: true,
  ubicaciones: [],
};

describe('ProyectoDetalle: consulta privada', () => {
  it('no mezcla el análisis por IA con la ficha abierta desde Proyectos', async () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: { get: () => '42' }, data: {} } },
        },
        { provide: ProyectosService, useValue: { detalle: vi.fn().mockResolvedValue(ficha) } },
        { provide: AdjuntosService, useValue: { listar: vi.fn().mockResolvedValue([]) } },
        {
          provide: ValidacionService,
          useValue: {
            historial: vi.fn().mockResolvedValue([]),
            observaciones: vi.fn().mockResolvedValue([]),
          },
        },
      ],
    });

    const fixture = TestBed.createComponent(ProyectoDetalle);
    await fixture.whenStable();
    fixture.detectChanges();

    const contenido = fixture.nativeElement.textContent as string;
    expect(contenido).toContain('Ficha privada de consulta');
    expect(contenido).not.toContain('Análisis por IA');
  });
});
