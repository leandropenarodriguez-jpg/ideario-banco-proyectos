import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { SesionService } from '../../../core/auth/sesion.service';
import { CabeceraPublica } from './cabecera-publica';

describe('CabeceraPublica', () => {
  let autenticado: boolean;

  beforeEach(() => {
    autenticado = false;
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'inicio', component: CabeceraPublica },
          { path: 'repositorio', component: CabeceraPublica },
          { path: 'mapa', component: CabeceraPublica },
          { path: 'ods', component: CabeceraPublica },
        ]),
        {
          provide: SesionService,
          useValue: {
            autenticado: () => autenticado,
            usuario: () =>
              autenticado
                ? { id: '1', nombre: 'Laura Meza', correo: 'laura@test.co', rol: 'estudiante' }
                : null,
          },
        },
      ],
    });
  });

  it('marca como activo el enlace de la ruta actual y no deja fijo Inicio', async () => {
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/repositorio');

    const fixture = TestBed.createComponent(CabeceraPublica);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const enlaces = Array.from(
      fixture.nativeElement.querySelectorAll('.navegacion-publica a') as NodeListOf<HTMLAnchorElement>,
    );
    const inicio = enlaces.find((a) => a.textContent?.trim() === 'Inicio');
    const repositorio = enlaces.find((a) => a.textContent?.trim() === 'Repositorio');

    expect(inicio?.classList.contains('activo')).toBe(false);
    expect(repositorio?.classList.contains('activo')).toBe(true);
    expect(fixture.nativeElement.textContent).not.toContain('Tarifas');
  });

  it('abre y cierra el menú móvil accesible con el botón y con Escape', () => {
    const fixture = TestBed.createComponent(CabeceraPublica);
    fixture.detectChanges();

    const boton = fixture.nativeElement.querySelector('.menu-toggle') as HTMLButtonElement;
    expect(boton.getAttribute('aria-expanded')).toBe('false');
    expect(fixture.nativeElement.querySelector('#menu-movil-publico')).toBeNull();

    boton.click();
    fixture.detectChanges();
    expect(boton.getAttribute('aria-expanded')).toBe('true');
    expect(fixture.nativeElement.querySelector('#menu-movil-publico')).not.toBeNull();

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(boton.getAttribute('aria-expanded')).toBe('false');
    expect(fixture.nativeElement.querySelector('#menu-movil-publico')).toBeNull();
  });

  it('muestra acceso al panel del rol cuando existe sesión activa', () => {
    autenticado = true;
    const fixture = TestBed.createComponent(CabeceraPublica);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Laura Meza');
    expect(fixture.nativeElement.textContent).toContain('Ir al panel');
    expect(fixture.nativeElement.querySelector('.acceder')).toBeNull();
  });
});
