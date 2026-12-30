import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { SesionService } from '../../core/auth/sesion.service';
import { Shell } from './shell';

/**
 * La escala compacta es del puesto de trabajo, no de la cara pública. Quien la
 * enciende es este armazón —se monta con la sesión y se destruye al salir—, así
 * que la marca de la raíz tiene que aparecer y desaparecer con él. Si se quedara
 * puesta, el acceso y la portada se dibujarían al 80 % después de cerrar sesión.
 */
describe('Shell · escala y navegación del área autenticada', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    document.documentElement.removeAttribute('data-escala');
  });

  it('marca la raíz mientras está montado y la limpia al destruirse', () => {
    const fixture = TestBed.createComponent(Shell);
    fixture.detectChanges();

    expect(document.documentElement.getAttribute('data-escala')).toBe('compacta');

    fixture.destroy();
    expect(document.documentElement.hasAttribute('data-escala')).toBe(false);
  });

  it('muestra la sección Revisión docente al profesor sin ocultar Mi trabajo', () => {
    TestBed.inject(SesionService).iniciar('tok-prof', {
      id: '9',
      nombre: 'Marta Villalba',
      correo: 'marta.villalba@unimagdalena.edu.co',
      rol: 'profesor',
      nivelSuperior: false,
    });

    const fixture = TestBed.createComponent(Shell);
    fixture.detectChanges();
    const texto = fixture.nativeElement.textContent as string;

    expect(texto).toContain('Revisión docente');
    expect(texto).toContain('Proyectos de estudiantes');
    expect(texto).toContain('Cola de revisión');
    expect(texto).toContain('Mis proyectos');
    expect(texto).toContain('Nuevo proyecto');
    expect(texto).not.toContain('Panel de control');
  });

  it('oculta Revisión docente y Administración a un estudiante', () => {
    TestBed.inject(SesionService).iniciar('tok-est', {
      id: '1',
      nombre: 'Laura Meza',
      correo: 'laura.meza@unimagdalena.edu.co',
      rol: 'estudiante',
      nivelSuperior: false,
    });

    const fixture = TestBed.createComponent(Shell);
    fixture.detectChanges();
    const texto = fixture.nativeElement.textContent as string;

    expect(texto).toContain('Mis proyectos');
    expect(texto).toContain('Repositorio público');
    expect(texto).not.toContain('Revisión docente');
    expect(texto).not.toContain('Proyectos de estudiantes');
    expect(texto).not.toContain('Panel de control');
  });
});
