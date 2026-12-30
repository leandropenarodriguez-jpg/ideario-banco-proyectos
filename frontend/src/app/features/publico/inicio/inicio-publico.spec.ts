import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { vi } from 'vitest';

import { SesionService } from '../../../core/auth/sesion.service';
import { RepositorioPublicoService } from '../../../core/data/repositorio-publico.service';
import { InicioPublico } from './inicio-publico';
import { MapaPortada } from './mapa-portada';

@Component({ selector: 'app-mapa-portada', template: '' })
class MapaPortadaStub {
  readonly class = input('');
}

describe('InicioPublico', () => {
  const listar = vi.fn();

  beforeEach(() => {
    listar.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'repositorio', component: MapaPortadaStub }]),
        { provide: RepositorioPublicoService, useValue: { listar } },
        {
          provide: SesionService,
          useValue: { autenticado: () => false, usuario: () => null },
        },
      ],
    });
    TestBed.overrideComponent(InicioPublico, {
      remove: { imports: [MapaPortada] },
      add: { imports: [MapaPortadaStub] },
    });
  });

  it('ofrece reintentar cuando falla la carga de proyectos destacados', async () => {
    listar.mockRejectedValueOnce(new Error('Sin conexión'));
    listar.mockResolvedValueOnce({
      proyectos: [
        {
          codigo: 'PRY-2026-0001',
          titulo: 'Acueducto solar comunitario',
          resumen: 'Abastecimiento limpio.',
          categoria: 'Ingeniería',
          autor: 'Laura Meza',
          ano: 2026,
          municipio: 'Santa Marta',
          departamento: 'Magdalena',
        },
      ],
      total: 1,
    });

    const fixture = TestBed.createComponent(InicioPublico);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('No se pudieron cargar los proyectos recientes');
    const reintentar = fixture.nativeElement.querySelector('app-estado-error button') as HTMLButtonElement;
    reintentar.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Acueducto solar comunitario');
    expect(fixture.nativeElement.textContent).toContain('Santa Marta, Magdalena');
  });

  it('navega al repositorio con el término al pulsar una búsqueda rápida', async () => {
    listar.mockResolvedValue({ proyectos: [], total: 0 });
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    const fixture = TestBed.createComponent(InicioPublico);
    await fixture.whenStable();
    fixture.detectChanges();

    const primerAtajo = fixture.nativeElement.querySelector('.atajo') as HTMLButtonElement;
    primerAtajo.click();

    expect(navigateSpy).toHaveBeenCalledWith(['/repositorio'], {
      queryParams: { texto: 'Agua' },
    });
  });
});
