import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';

import { RepositorioPublicoService } from '../../../core/data/repositorio-publico.service';
import { ProyectoPublico } from '../../../core/models/modelos';
import { RepositorioPublico } from './repositorio';

const proyecto: ProyectoPublico = {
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
};

describe('RepositorioPublico incrustado en Proyectos', () => {
  it('abre la ficha publicada dentro del panel y conserva el origen', async () => {
    await TestBed.configureTestingModule({
      imports: [RepositorioPublico],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: { queryParamMap: { get: () => null }, data: {} },
            queryParamMap: of({ get: () => null }),
          },
        },
        {
          provide: RepositorioPublicoService,
          useValue: {
            listar: vi.fn().mockResolvedValue({ proyectos: [proyecto], total: 1 }),
            filtros: vi.fn().mockResolvedValue({}),
          },
        },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(RepositorioPublico);
    fixture.componentRef.setInput('incrustado', true);
    await fixture.whenStable();
    fixture.detectChanges();

    const enlace = fixture.nativeElement.querySelector('.fila-proyecto') as HTMLAnchorElement;
    expect(enlace.getAttribute('href')).toContain('/admin/proyectos/publico/PRY-2026-0042');
    expect(fixture.nativeElement.querySelector('app-cabecera-publica')).toBeNull();
  });
});
