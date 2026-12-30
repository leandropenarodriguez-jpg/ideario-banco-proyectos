import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { describe, expect, it, vi } from 'vitest';

import { ProyectosService } from '../../../core/data/proyectos.service';
import { ProyectoDeCatalogo } from '../../../core/models/modelos';
import { EstudiantesProfesor } from './estudiantes-profesor';

const proyectoDeEstudiante = (parcial: Partial<ProyectoDeCatalogo> = {}): ProyectoDeCatalogo => ({
  id: '21',
  codigo: 'PRY-2026-0021',
  titulo: 'Energía fotovoltaica para centros de salud rurales',
  estado: 'enviado',
  ano: 2026,
  categoria: 'Ingeniería y Tecnología',
  ubicacion: { departamento: 'Magdalena', municipio: 'Santa Marta' },
  autor: { id: '5', nombre: 'Daniela Ospino', tipoAutor: 'estudiante' },
  creadoEl: '2026-08-01T10:00:00Z',
  recibidoEl: '2026-08-05T10:00:00Z',
  ...parcial,
});

describe('EstudiantesProfesor', () => {
  it('carga y muestra los proyectos de estudiantes asignados con enlace a revisión docente', async () => {
    const tutorados = vi.fn().mockResolvedValue({
      content: [
        proyectoDeEstudiante(),
        proyectoDeEstudiante({
          id: '22',
          codigo: 'PRY-2026-0022',
          titulo: 'Telemedicina para control prenatal',
          estado: 'borrador',
        }),
      ],
      page: { totalElements: 2, totalPages: 1 },
    });

    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: ProyectosService, useValue: { tutorados } }],
    });

    const fixture = TestBed.createComponent(EstudiantesProfesor);
    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(fixture.nativeElement.textContent).toContain('Energía fotovoltaica');
    });

    const texto = fixture.nativeElement.textContent as string;
    expect(texto).toContain('2 proyectos asignados');
    expect(texto).toContain('1 espera tu revisión');
    expect(texto).toContain('Daniela Ospino');
    expect(texto).toContain('Telemedicina para control prenatal');

    const enlaces = Array.from(
      fixture.nativeElement.querySelectorAll('a.fila') as NodeListOf<HTMLAnchorElement>,
    ).map((a) => a.getAttribute('href'));
    expect(enlaces).toEqual(['/autor/validacion/21', '/autor/validacion/22']);
  });

  it('filtra por estado y búsqueda reenviando la consulta al servidor', async () => {
    const tutorados = vi.fn().mockResolvedValue({
      content: [proyectoDeEstudiante()],
      page: { totalElements: 1, totalPages: 1 },
    });

    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: ProyectosService, useValue: { tutorados } }],
    });

    const fixture = TestBed.createComponent(EstudiantesProfesor);
    await vi.waitFor(() => expect(tutorados).toHaveBeenCalledTimes(1));
    fixture.detectChanges();

    const btnBorradores = Array.from(
      fixture.nativeElement.querySelectorAll('button.chip') as NodeListOf<HTMLButtonElement>,
    ).find((b) => b.textContent?.trim() === 'Borradores');
    btnBorradores?.click();
    await vi.waitFor(() => expect(tutorados).toHaveBeenCalledTimes(2));

    expect(tutorados).toHaveBeenLastCalledWith({ estados: ['borrador'] }, 0, 60);
  });
});
