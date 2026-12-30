import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { ProyectosService } from '../../../core/data/proyectos.service';
import { SeleccionDeProyectos } from './seleccion-de-proyectos';

const fila = (id: string, titulo: string) => ({
  id,
  codigo: `PRY-${id}`,
  titulo,
  estado: 'aprobado',
  categoria: 'Educación',
  ubicacion: { departamento: 'Magdalena', municipio: 'Ciénaga' },
  autor: { id: '9', nombre: 'Ana Rivera', tipoAutor: 'estudiante' },
  creadoEl: '2026-08-01T00:00:00Z',
  recibidoEl: '2026-08-02T00:00:00Z',
});

const PAGINA = {
  content: [fila('11', 'Acueducto'), fila('12', 'Huerta escolar')],
  page: { totalElements: 2, totalPages: 1 },
};

describe('SeleccionDeProyectos', () => {
  let fixture: ComponentFixture<SeleccionDeProyectos>;
  let proyectos: { catalogo: ReturnType<typeof vi.fn> };
  let elegidos: readonly string[];

  const montar = async (inicial: readonly string[] = []) => {
    elegidos = inicial;
    fixture = TestBed.createComponent(SeleccionDeProyectos);
    fixture.componentRef.setInput('elegidos', elegidos);
    fixture.componentInstance.elegidos.subscribe((nuevos: readonly string[]) => {
      elegidos = nuevos;
      fixture.componentRef.setInput('elegidos', nuevos);
      fixture.detectChanges();
    });
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  const botones = (raiz: HTMLElement): HTMLButtonElement[] =>
    Array.from(raiz.querySelectorAll('app-tarjeta-proyecto .seleccion'));

  beforeEach(() => {
    proyectos = { catalogo: vi.fn().mockResolvedValue(PAGINA) };
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: ProyectosService, useValue: proyectos }],
    });
  });

  /**
   * El catálogo entero, sin recortar por estado: un análisis puede querer mirar
   * borradores igual que publicados, y este panel no es el catálogo de lo
   * validado.
   */
  it('pide el catálogo completo, sin recorte de estado', async () => {
    await montar();

    expect(proyectos.catalogo).toHaveBeenCalledWith({ texto: null }, 0, 24);
  });

  it('añade y quita con una pulsación, sin depender del cursor', async () => {
    const raiz = await montar();

    botones(raiz)[0].click();
    fixture.detectChanges();
    expect(elegidos).toEqual(['11']);

    botones(raiz)[1].click();
    fixture.detectChanges();
    expect(elegidos).toEqual(['11', '12']);

    botones(raiz)[0].click();
    fixture.detectChanges();
    expect(elegidos).toEqual(['12']);
  });

  it('los ya elegidos llegan marcados y ofrecen quitar; los demás, añadir', async () => {
    const raiz = await montar(['12']);

    expect(botones(raiz)[0].textContent).toContain('Añadir');
    expect(botones(raiz)[1].textContent).toContain('Quitar');
    expect(botones(raiz)[1].getAttribute('aria-pressed')).toBe('true');
  });

  /**
   * Este panel es solo para elegir. Replicar la gestión —validar, editar,
   * publicar— obligaría a mantener dos sitios donde se hace lo mismo y a explicar
   * en cuál manda.
   */
  it('no replica la gestión de proyectos', async () => {
    const raiz = await montar();
    const texto = raiz.textContent ?? '';

    expect(texto).not.toContain('Aprobar');
    expect(texto).not.toContain('Publicar');
    expect(texto).not.toContain('Devolver');
    expect(texto).not.toContain('Editar');
  });

  /**
   * La ficha se abre en otra pestaña: navegar en la misma saca del apartado y deja
   * atrás una selección a medio armar.
   */
  it('abrir un proyecto no saca del apartado', async () => {
    const raiz = await montar();
    const enlace = raiz.querySelector('app-tarjeta-proyecto a') as HTMLAnchorElement;

    expect(enlace.getAttribute('target')).toBe('_blank');
    expect(enlace.getAttribute('rel')).toContain('noopener');
  });

  it('su buscador es suyo y no toca el recorte del tablero', async () => {
    const raiz = await montar(['11']);
    const campo = raiz.querySelector('input[type="search"]') as HTMLInputElement;

    campo.value = 'agua';
    campo.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    // La selección no se mueve: buscar sirve para encontrar, no para recortar.
    expect(elegidos).toEqual(['11']);
  });

  /**
   * Sin decirlo, la cuenta de arriba y lo que se ve marcado abajo se contradicen
   * y parece un fallo.
   */
  it('avisa de los elegidos que la lista no está enseñando', async () => {
    const raiz = await montar(['11', '99', '98']);

    expect(raiz.textContent).toContain('2 de los elegidos no están en esta lista');
    expect(raiz.textContent).toContain('3 proyectos en el análisis');
  });

  it('«Quitar todos» vacía la selección entera', async () => {
    const raiz = await montar(['11', '12']);
    const quitar = Array.from(raiz.querySelectorAll('button')).find((boton) =>
      boton.textContent?.includes('Quitar todos'),
    ) as HTMLButtonElement;

    quitar.click();
    fixture.detectChanges();

    expect(elegidos).toEqual([]);
  });
});
