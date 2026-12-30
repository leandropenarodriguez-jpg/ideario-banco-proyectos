import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ProyectoEnTarjeta, TarjetaProyecto } from './tarjeta-proyecto';

const COMPLETO: ProyectoEnTarjeta = {
  id: '22',
  codigo: 'PRY-2026-0005',
  titulo: 'Lectura crítica y oralidad en comunidades afrodescendientes',
  ano: 2026,
  categoria: 'Educación',
  ubicacion: { departamento: 'Atlántico', municipio: 'Barranquilla' },
  estado: 'en_revision',
  autor: { nombre: 'Jhon Movilla', tipoAutor: 'estudiante' },
  recibidoEl: '2026-08-09T04:34:10.830Z',
} as ProyectoEnTarjeta;

/**
 * Lo que devuelve el catálogo para un proyecto a medio llenar. No es un caso
 * raro: es el que un administrador más necesita encontrar, y el contrato manda
 * esos campos en nulo a propósito.
 */
const A_MEDIAS: ProyectoEnTarjeta = {
  id: '31',
  codigo: 'PRY-2026-0031',
  titulo: 'Borrador sin terminar',
  ano: null,
  categoria: null,
  ubicacion: null,
  estado: 'borrador',
  autor: null,
  recibidoEl: null,
} as unknown as ProyectoEnTarjeta;

describe('tarjeta de proyecto', () => {
  let fixture: ComponentFixture<TarjetaProyecto>;

  async function montar(proyecto: ProyectoEnTarjeta) {
    await TestBed.configureTestingModule({
      imports: [TarjetaProyecto],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(TarjetaProyecto);
    fixture.componentRef.setInput('proyecto', proyecto);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('pinta la ficha completa tal como llega', async () => {
    const raiz = await montar(COMPLETO);

    expect(raiz.textContent).toContain('Educación');
    expect(raiz.textContent).toContain('Jhon Movilla');
    expect(raiz.textContent).toContain('Estudiante · Barranquilla');
    expect(raiz.textContent).toContain('En revisión');
  });

  /** El hueco se dice; no se rellena ni se deduce de otro campo. */
  it('sobrevive a un proyecto a medio llenar y enseña el hueco', async () => {
    const raiz = await montar(A_MEDIAS);

    expect(raiz.textContent).toContain('Borrador sin terminar');
    expect(raiz.textContent).toContain('Sin categoría');
    expect(raiz.textContent).toContain('Sin enviar');
    expect(raiz.textContent).toContain('Procedencia sin indicar');
  });

  /**
   * Sin autor no puede quedar un punto de separación suelto: «· Barranquilla»
   * o «Estudiante ·» se leen como un dato roto, no como uno ausente.
   */
  it('no deja el separador suelto cuando falta una de las dos partes', async () => {
    const raiz = await montar({
      ...COMPLETO,
      autor: null,
      ubicacion: { departamento: 'Atlántico', municipio: 'Barranquilla' },
    } as ProyectoEnTarjeta);

    const texto = raiz.textContent ?? '';
    expect(texto).toContain('Barranquilla');
    expect(texto).not.toContain('· Barranquilla');
  });

  it('es un enlace de superficie completa al detalle', async () => {
    const raiz = await montar(COMPLETO);

    const enlace = raiz.querySelector('a');
    expect(enlace).not.toBeNull();
    expect(enlace?.getAttribute('href')).toContain('/admin/proyectos/22');
    expect(raiz.querySelector('button')).toBeNull();
  });

  it('no añade un atajo de doble clic oculto', async () => {
    const raiz = await montar(COMPLETO);

    expect(raiz.querySelector('a')?.getAttribute('title')).toBeNull();
  });
});

/**
 * El modo de elegir para el análisis (D2).
 *
 * <p>Lo que se comprueba no es que el botón exista: es que **se pueda usar sin
 * cursor**. En una pantalla táctil no existe «pasar por encima», así que una
 * acción que solo aparece en hover es una acción que en un móvil no existe.
 */
describe('tarjeta de proyecto · elegir para el análisis', () => {
  let fixture: ComponentFixture<TarjetaProyecto>;

  async function montar(seleccionado = false) {
    await TestBed.configureTestingModule({
      imports: [TarjetaProyecto],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(TarjetaProyecto);
    fixture.componentRef.setInput('proyecto', COMPLETO);
    fixture.componentRef.setInput('seleccionable', true);
    fixture.componentRef.setInput('seleccionado', seleccionado);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const boton = (raiz: HTMLElement) => raiz.querySelector('.seleccion') as HTMLButtonElement;

  it('sin el modo puesto no hay botón: las pantallas que ya la usan no cambian', async () => {
    await TestBed.configureTestingModule({
      imports: [TarjetaProyecto],
      providers: [provideRouter([])],
    }).compileComponents();
    const suelta = TestBed.createComponent(TarjetaProyecto);
    suelta.componentRef.setInput('proyecto', COMPLETO);
    suelta.detectChanges();

    expect((suelta.nativeElement as HTMLElement).querySelector('.seleccion')).toBeNull();
  });

  it('el botón está en el árbol sin haber pasado el cursor por encima', async () => {
    const raiz = await montar();

    // Ni `mouseenter`, ni `pointerover`, ni foco: recién pintada ya está ahí.
    expect(boton(raiz)).toBeTruthy();
  });

  it('añade y quita con una pulsación, sin pasar antes por la tarjeta', async () => {
    const raiz = await montar();
    const avisos: number[] = [];
    fixture.componentInstance.alternarSeleccion.subscribe(() => avisos.push(1));

    boton(raiz).click();
    fixture.componentRef.setInput('seleccionado', true);
    fixture.detectChanges();

    expect(avisos).toHaveLength(1);
    expect(boton(raiz).getAttribute('aria-pressed')).toBe('true');

    boton(raiz).click();

    expect(avisos).toHaveLength(2);
  });

  /** El texto cambia con el estado: es lo que hace entender la otra posición. */
  it('dice qué va a pasar según en qué posición esté', async () => {
    const raiz = await montar(false);
    expect(boton(raiz).textContent).toContain('Añadir');

    fixture.componentRef.setInput('seleccionado', true);
    fixture.detectChanges();

    expect(boton(raiz).textContent).toContain('Quitar');
  });

  /**
   * «Añadir» a secas no distingue nada en una rejilla de treinta: quien navega
   * con lector de pantalla oiría treinta botones idénticos.
   */
  it('el nombre accesible lleva el proyecto', async () => {
    const raiz = await montar();

    expect(boton(raiz).getAttribute('aria-label')).toContain(COMPLETO.titulo);
  });

  it('el botón no está dentro del enlace: anidarlo desanidaría media tarjeta', async () => {
    const raiz = await montar();

    expect(raiz.querySelector('a .seleccion')).toBeNull();
  });

  it('la tarjeta elegida se marca con el azul del sistema, no solo el botón', async () => {
    const raiz = await montar(true);

    expect((raiz as HTMLElement).classList.contains('tarjeta--seleccionada')).toBe(true);
  });

  /** El objetivo táctil del sistema entero, no un tamaño propio de esta tarjeta. */
  it('el botón declara el alto mínimo táctil', async () => {
    const raiz = await montar();

    expect(getComputedStyle(boton(raiz)).minHeight).not.toBe('0px');
  });
});
