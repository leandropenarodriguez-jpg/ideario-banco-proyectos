import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { RepositorioPublicoService } from '../../../core/data/repositorio-publico.service';
import { FichaPublica } from '../../../core/models/modelos';
import { ProyectoPublico } from './proyecto-publico';

const ficha: FichaPublica = {
  codigo: 'PRY-2026-0042',
  titulo: 'Proyecto publicado',
  resumen: 'Resumen público',
  categoria: 'Educación',
  tipo: 'Investigación',
  departamento: 'Magdalena',
  municipio: 'Santa Marta',
  autor: 'María Pérez',
  tipoDeAutor: 'estudiante',
  ano: 2026,
  publicadoEl: '2026-08-12T10:00:00Z',
  documentoPrincipal: null,
  planteamientoProblema: 'Problema',
  justificacion: 'Justificación',
  objetivoGeneral: 'Objetivo',
  objetivosEspecificos: [],
  metodologia: 'Metodología',
  impacto: 'Impacto',
  palabrasClave: [],
  universidad: 'Universidad del Magdalena',
  facultad: 'Facultad de Ingeniería',
  adjuntos: [],
};

describe('ProyectoPublico dentro del catálogo administrativo', () => {
  it('mantiene el shell y vuelve a Proyectos', async () => {
    await TestBed.configureTestingModule({
      imports: [ProyectoPublico],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              paramMap: { get: () => 'PRY-2026-0042' },
              data: { dentroDeProyectos: true },
            },
          },
        },
        {
          provide: RepositorioPublicoService,
          useValue: { porCodigo: vi.fn().mockResolvedValue(ficha) },
        },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(ProyectoPublico);
    await fixture.whenStable();
    fixture.detectChanges();

    const volver = fixture.nativeElement.querySelector('.volver') as HTMLAnchorElement;
    expect(volver.textContent).toContain('Volver a proyectos');
    expect(volver.getAttribute('href')).toBe('/admin/proyectos');
    expect(fixture.nativeElement.querySelector('app-cabecera-publica')).toBeNull();
  });
});
