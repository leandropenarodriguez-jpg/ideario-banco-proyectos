import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';

import { BandejaSeleccion, ProyectoSeleccionado } from './bandeja-seleccion';

const elegido = (parcial: Partial<ProyectoSeleccionado> = {}): ProyectoSeleccionado => ({
  codigo: 'PRY-0001',
  titulo: 'Aula ambiental del río Manzanares',
  estado: 'publicado',
  municipio: 'Santa Marta',
  departamento: 'Magdalena',
  ...parcial,
});

describe('BandejaSeleccion', () => {
  let fixture: ComponentFixture<BandejaSeleccion>;

  async function montar(
    proyectos: ProyectoSeleccionado[],
    activo: string | null,
    encabezado = '',
  ) {
    await TestBed.configureTestingModule({ imports: [BandejaSeleccion] }).compileComponents();
    fixture = TestBed.createComponent(BandejaSeleccion);
    fixture.componentRef.setInput('proyectos', proyectos);
    fixture.componentRef.setInput('activo', activo);
    fixture.componentRef.setInput('encabezado', encabezado);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  /** Un bloque por proyecto, y el abierto marcado con el azul plano del sistema. */
  it('pinta un bloque por proyecto y señala el que está abierto', async () => {
    const raiz = await montar(
      [
        elegido({ codigo: 'PRY-0001' }),
        elegido({ codigo: 'PRY-0002', titulo: 'Huerta escolar' }),
        elegido({ codigo: 'PRY-0003', titulo: 'Sendero del manglar' }),
      ],
      'PRY-0002',
    );

    const bloques = raiz.querySelectorAll('.pista-bandeja > li');
    expect(bloques).toHaveLength(3);
    expect(raiz.querySelectorAll('.pista-bandeja > li.activo')).toHaveLength(1);
    expect(bloques[1].classList.contains('activo')).toBe(true);
    expect(bloques[1].querySelector('.bloque-seleccion')!.getAttribute('aria-current')).toBe('true');
    expect(bloques[0].querySelector('.bloque-seleccion')!.getAttribute('aria-current')).toBeNull();
    expect(raiz.querySelector('h2')!.textContent).toContain('3 proyectos');
  });

  it('y concuerda en singular con un solo proyecto', async () => {
    const raiz = await montar([elegido({})], 'PRY-0001');

    expect(raiz.querySelector('h2')!.textContent).toContain('1 proyecto');
    expect(raiz.querySelector('h2')!.textContent).not.toContain('proyectos');
  });

  /**
   * La equis y el bloque son botones HERMANOS, no uno dentro de otro. Si se
   * anidaran, el clic en la equis también contaría como clic en el bloque y
   * quitar un proyecto lo abriría por el camino.
   */
  it('la equis quita sin abrir', async () => {
    const raiz = await montar([elegido({}), elegido({ codigo: 'PRY-0002' })], 'PRY-0001');
    const activados: string[] = [];
    const quitados: string[] = [];
    fixture.componentInstance.activar.subscribe((codigo) => activados.push(codigo));
    fixture.componentInstance.quitar.subscribe((codigo) => quitados.push(codigo));

    raiz.querySelectorAll<HTMLButtonElement>('.quitar-bloque')[1].click();

    expect(quitados).toEqual(['PRY-0002']);
    expect(activados).toEqual([]);
  });

  it('el bloque abre el proyecto que enseña', async () => {
    const raiz = await montar([elegido({}), elegido({ codigo: 'PRY-0002' })], 'PRY-0001');
    const activados: string[] = [];
    fixture.componentInstance.activar.subscribe((codigo) => activados.push(codigo));

    raiz.querySelectorAll<HTMLButtonElement>('.bloque-seleccion')[1].click();

    expect(activados).toEqual(['PRY-0002']);
  });

  /**
   * Un proyecto elegido desde el diálogo de un objetivo puede no estar en la
   * página cargada del panel. Poner ahí un estado por defecto haría que la
   * pastilla mintiera hasta que llegara la ficha.
   */
  it('no inventa la pastilla de estado cuando todavía no se sabe', async () => {
    const raiz = await montar(
      [elegido({ estado: null, municipio: '', titulo: 'Abriendo la ficha…' })],
      'PRY-0001',
    );

    expect(raiz.querySelector('app-estado-badge')).toBeNull();
    expect(raiz.querySelector('.zona-bloque')).toBeNull();
    expect(raiz.querySelector('.titulo-bloque')!.textContent).toContain('Abriendo');
  });

  /**
   * Los puntos sustituyen a la barra de desplazamiento, así que solo existen si
   * sobra tira que ver. Y son decorativos: para llegar a cualquier proyecto están
   * los bloques, que son botones de verdad.
   */
  it('los puntos solo aparecen si hay tira fuera de la vista, y son decorativos', async () => {
    const raiz = await montar([elegido({}), elegido({ codigo: 'PRY-0002' })], 'PRY-0001');
    const pista = raiz.querySelector<HTMLElement>('.pista-bandeja')!;

    // Todo a la vista: nada que indicar.
    Object.defineProperty(pista, 'clientWidth', { value: 400, configurable: true });
    Object.defineProperty(pista, 'scrollWidth', { value: 400, configurable: true });
    Object.defineProperty(pista, 'scrollLeft', { value: 0, writable: true, configurable: true });
    pista.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();
    expect(raiz.querySelector('.puntos-bandeja')).toBeNull();

    Object.defineProperty(pista, 'scrollWidth', { value: 736, configurable: true });
    pista.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();

    const puntos = raiz.querySelector('.puntos-bandeja')!;
    expect(puntos.getAttribute('aria-hidden')).toBe('true');
    expect(puntos.querySelectorAll('span')).toHaveLength(2);
    expect(puntos.querySelectorAll('button')).toHaveLength(0);
  });

  /**
   * Cuando lo elegido es exactamente lo que hay bajo una gota, el rótulo lo dice:
   * es lo que explica por qué han aparecido nueve de golpe y dónde están.
   */
  it('el rótulo cuenta de dónde salieron, si viene dado', async () => {
    const raiz = await montar(
      [elegido({}), elegido({ codigo: 'PRY-0002' })],
      'PRY-0001',
      '9 proyectos en este punto de Valledupar',
    );

    expect(raiz.querySelector('h2')!.textContent).toContain('en este punto de Valledupar');
  });

  /**
   * Por encima de diez, la fila de puntos ocupa lo mismo que la barra que venía a
   * sustituir. El número dice lo mismo en menos sitio.
   */
  it('con muchos bloques cambia los puntos por la cuenta', async () => {
    const muchos = Array.from({ length: 12 }, (_, i) =>
      elegido({ codigo: `PRY-00${i + 10}`, titulo: `Proyecto ${i}` }),
    );
    const raiz = await montar(muchos, 'PRY-0010');
    const pista = raiz.querySelector<HTMLElement>('.pista-bandeja')!;
    Object.defineProperty(pista, 'clientWidth', { value: 400, configurable: true });
    Object.defineProperty(pista, 'scrollWidth', { value: 2200, configurable: true });
    Object.defineProperty(pista, 'scrollLeft', { value: 0, writable: true, configurable: true });
    pista.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();

    expect(raiz.querySelector('.puntos-bandeja')).toBeNull();
    const cuenta = raiz.querySelector('.cuenta-bandeja')!;
    expect(cuenta.textContent).toContain('de 12');
    expect(cuenta.getAttribute('aria-hidden')).toBe('true');
  });
});
