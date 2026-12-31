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

  it('muestra comunidad, equipo, cita APA 7 y constancia institucional verificable', async () => {
    const fichaEnriquecida: FichaPublica = {
      ...ficha,
      comunidad: 'Corregimiento de Taganga',
      aliadoComunitario: 'Junta de Acción Comunal de Taganga',
      beneficiarios: 420,
      periodoAcademico: '2026-I',
      coautores: 'Carlos Pineda, Andrea Soto',
      tutorNombre: 'Marta Villalba',
    };

    await TestBed.configureTestingModule({
      imports: [ProyectoPublico],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              paramMap: { get: () => 'PRY-2026-0042' },
              data: { dentroDeProyectos: false },
            },
          },
        },
        {
          provide: RepositorioPublicoService,
          useValue: { porCodigo: vi.fn().mockResolvedValue(fichaEnriquecida) },
        },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(ProyectoPublico);
    await fixture.whenStable();
    fixture.detectChanges();

    const contenido = fixture.nativeElement.textContent as string;
    expect(contenido).toContain('Corregimiento de Taganga');
    expect(contenido).toContain('420 personas');
    expect(contenido).toContain('Marta Villalba');
    expect(contenido).toContain('Carlos Pineda, Andrea Soto');
    expect(contenido).toContain(
      'María Pérez, Carlos Pineda, Andrea Soto (2026). Proyecto publicado [PRY-2026-0042]. Banco de Proyectos Ideario, Universidad del Magdalena.',
    );

    const botones = Array.from(
      fixture.nativeElement.querySelectorAll('.cita-acciones button') as NodeListOf<HTMLButtonElement>,
    );
    botones[1].click();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('UNIMAG-PRY-2026-0042');
  });
});
