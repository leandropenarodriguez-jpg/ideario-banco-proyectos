import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { MapaService } from '../../../core/data/mapa.service';
import { ConteoOdsAgregado, FiltroTerritorial } from '../../../core/models/modelos';
import { FichaOds } from './ficha-ods';

const ODS: ConteoOdsAgregado = {
  numero: 4,
  nombre: 'Educación de calidad',
  color: '#C5192D',
  proyectos: 3,
  principales: 2,
  secundarios: 1,
  originadosEnSugerenciaAutomatica: 1,
};

const PAGINA = {
  content: [
    {
      id: '7',
      codigo: 'PRY-7',
      titulo: 'Aula digital rural',
      estado: 'publicado',
      categoria: { id: '4', nombre: 'Educación', slug: 'educacion' },
      municipio: { id: '2', nombre: 'Ciénaga', latitud: 11, longitud: -74 },
      departamento: 'Magdalena',
      resumen: null,
      autor: 'Laura Meza',
      tipo: 'investigación',
      ano: 2026,
    },
  ],
  page: { size: 100, number: 0, totalElements: 1, totalPages: 1 },
};

/**
 * Las dos cosas que la tira de fichas no puede decir: qué es ese objetivo y
 * cuáles son esos proyectos. Y la que no se ve pero rompe la confianza: que la
 * lista se pida con la misma vara con la que se contó.
 */
describe('FichaOds · la ficha del objetivo, en dos pasos', () => {
  let fixture: ComponentFixture<FichaOds>;
  let proyectos: ReturnType<typeof vi.fn>;

  async function montar(
    filtro: FiltroTerritorial = { estado: 'publicado' },
    respuesta = of(PAGINA),
  ) {
    proyectos = vi.fn().mockReturnValue(respuesta);
    await TestBed.configureTestingModule({
      imports: [FichaOds],
      providers: [{ provide: MapaService, useValue: { proyectos } }],
    }).compileComponents();

    fixture = TestBed.createComponent(FichaOds);
    fixture.componentRef.setInput('ods', ODS);
    fixture.componentRef.setInput('zona', 'Magdalena');
    fixture.componentRef.setInput('departamentoId', '47');
    fixture.componentRef.setInput('filtro', filtro);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const pulsar = async (raiz: HTMLElement, texto: string) => {
    const boton = Array.from(raiz.querySelectorAll('button')).find((elemento) =>
      elemento.textContent?.includes(texto),
    );
    expect(boton, `no encuentro el botón «${texto}»`).toBeTruthy();
    boton!.click();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  it('el primer paso responde con el nombre completo y la cuenta en la zona', async () => {
    const raiz = await montar();

    expect(raiz.textContent).toContain('Educación de calidad');
    expect(raiz.querySelector('.recuento')!.textContent).toContain(
      'En Magdalena hay 3 proyectos visibles',
    );
    // El material de la guía, no una definición inventada aquí.
    expect(raiz.textContent).toContain('Qué persigue');
  });

  /**
   * La frase declina entera o no declina. Se comprueba porque ya salió mal:
   * «hay 1 proyecto visibles», con el número concordado y el adjetivo no.
   */
  it('la frase concuerda entera con un solo proyecto', async () => {
    proyectos = vi.fn().mockReturnValue(of(PAGINA));
    await TestBed.configureTestingModule({
      imports: [FichaOds],
      providers: [{ provide: MapaService, useValue: { proyectos } }],
    }).compileComponents();
    fixture = TestBed.createComponent(FichaOds);
    fixture.componentRef.setInput('ods', { ...ODS, proyectos: 1, principales: 1 });
    fixture.componentRef.setInput('zona', 'Magdalena');
    fixture.componentRef.setInput('departamentoId', '47');
    fixture.componentRef.setInput('filtro', {});
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    expect(raiz.querySelector('.recuento')!.textContent).toContain(
      'En Magdalena hay 1 proyecto visible con',
    );
    expect(raiz.textContent).not.toContain('proyecto visibles');
    expect(raiz.textContent).toContain('Ver 1 proyecto');
  });

  /**
   * Que una contribución partiera de una sugerencia automática no la invalida
   * —una persona la validó— pero callarlo vendería el número como más humano de
   * lo que es.
   */
  it('dice cuántas son principales y cuántas nacieron de una sugerencia automática', async () => {
    const raiz = await montar();

    expect(raiz.textContent).toContain('contribución principal');
    expect(raiz.textContent).toContain('sugerencia automática');
  });

  it('no repite el total disfrazado de matiz', async () => {
    proyectos = vi.fn().mockReturnValue(of(PAGINA));
    await TestBed.configureTestingModule({
      imports: [FichaOds],
      providers: [{ provide: MapaService, useValue: { proyectos } }],
    }).compileComponents();
    fixture = TestBed.createComponent(FichaOds);
    // Los tres son principales: «3 de ellos» sobraría, dice lo mismo que arriba.
    fixture.componentRef.setInput('ods', {
      ...ODS,
      principales: 3,
      originadosEnSugerenciaAutomatica: 0,
    });
    fixture.componentRef.setInput('zona', 'Magdalena');
    fixture.componentRef.setInput('departamentoId', '47');
    fixture.componentRef.setInput('filtro', {});
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    expect(raiz.textContent).not.toContain('contribución principal');
    expect(raiz.textContent).not.toContain('sugerencia automática');
  });

  /**
   * La vara importa: si la lista se pidiera sin el objetivo o sin el recorte del
   * mapa, la ficha diría tres y enseñaría trece.
   */
  it('el segundo paso pide la lista con el objetivo, el departamento y el recorte del mapa', async () => {
    const raiz = await montar({ estado: 'publicado', categoriaId: '4' });

    await pulsar(raiz, 'Ver 3 proyectos');

    expect(proyectos).toHaveBeenCalledTimes(1);
    const [recorte, filtro] = proyectos.mock.calls[0];
    expect(recorte).toEqual({ departamentoId: '47', numeroOds: 4 });
    expect(filtro).toEqual({ estado: 'publicado', categoriaId: '4' });
    expect(raiz.textContent).toContain('Aula digital rural');
    expect(raiz.textContent).toContain('Ciénaga');
  });

  /**
   * Cambiar de paso borra el botón que se acababa de pulsar. Sin llevar el foco
   * a alguna parte cae al `<body>` —fuera de la trampa, que solo retiene a
   * quien ya está dentro— y con teclado hay que tabular desde el principio de
   * la página para volver a un diálogo que sigue tapando la pantalla.
   */
  it('el foco entra en el paso nuevo y no se cae del diálogo', async () => {
    const raiz = await montar();

    await pulsar(raiz, 'Ver 3 proyectos');
    let activo = document.activeElement as HTMLElement;
    expect(activo.tagName).toBe('H2');
    expect(activo.textContent).toContain('Proyectos en Magdalena');

    await pulsar(raiz, 'Volver al objetivo');
    activo = document.activeElement as HTMLElement;
    expect(activo.tagName).toBe('H2');
    expect(activo.textContent).toContain('Educación de calidad');
  });

  /**
   * Lo que separa un proyecto del siguiente. Dos títulos de dos líneas seguidos
   * se leen como un solo bloque de texto, así que cada uno va en su propia
   * tarjeta; y la flecha es lo único que anuncia que la fila lleva a otro sitio,
   * porque el fondo del hover no existe en una pantalla táctil.
   */
  it('cada proyecto es una tarjeta suya y anuncia que lleva a otro sitio', async () => {
    const raiz = await montar();

    await pulsar(raiz, 'Ver 3 proyectos');

    const filas = raiz.querySelectorAll('.lista-proyectos-ods > li');
    expect(filas.length).toBe(1);
    const tarjeta = filas[0].querySelector('button')!;
    expect(tarjeta.querySelector('.cuerpo-proyecto strong')!.textContent).toContain(
      'Aula digital rural',
    );
    expect(tarjeta.querySelector('.cuerpo-proyecto .lugar')!.textContent).toContain('Ciénaga');
    expect(tarjeta.querySelector('app-icono'), 'falta la flecha que dice que abre').not.toBeNull();
  });

  it('vuelve al objetivo sin volver a pedir nada', async () => {
    const raiz = await montar();

    await pulsar(raiz, 'Ver 3 proyectos');
    await pulsar(raiz, 'Volver al objetivo');
    expect(raiz.textContent).toContain('Qué persigue');

    await pulsar(raiz, 'Ver 3 proyectos');
    expect(proyectos).toHaveBeenCalledTimes(1);
  });

  it('abrir un proyecto avisa con su código y deja de tapar la pantalla', async () => {
    const raiz = await montar();
    let codigo: string | null = null;
    fixture.componentInstance.abrirProyecto.subscribe((valor) => (codigo = valor));

    await pulsar(raiz, 'Ver 3 proyectos');
    raiz.querySelector<HTMLButtonElement>('.lista-proyectos-ods button')!.click();

    expect(codigo).toBe('PRY-7');
  });

  it('un fallo al traer la lista se puede reintentar sin cerrar la ficha', async () => {
    const raiz = await montar(
      {},
      throwError(() => new Error('sin red')),
    );

    await pulsar(raiz, 'Ver 3 proyectos');

    expect(raiz.textContent).toContain('No se pudieron cargar los proyectos');
    expect(raiz.querySelector('[role="dialog"]')).not.toBeNull();
  });

  /** Escape y la equis salen al mapa; no hay que buscar dónde se cierra. */
  it('la equis cierra la ficha entera', async () => {
    const raiz = await montar();
    let cerrada = false;
    fixture.componentInstance.cerrar.subscribe(() => (cerrada = true));

    raiz.querySelector<HTMLButtonElement>('.accion-icono')!.click();

    expect(cerrada).toBe(true);
  });
});
