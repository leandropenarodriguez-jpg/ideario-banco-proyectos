import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';

import { ConteoOdsAgregado } from '../../../core/models/modelos';
import { TiraOds } from './tira-ods';

const conteo = (parcial: Partial<ConteoOdsAgregado>): ConteoOdsAgregado => ({
  numero: 4,
  nombre: 'Educación de calidad',
  color: '#C5192D',
  proyectos: 3,
  principales: 2,
  secundarios: 1,
  originadosEnSugerenciaAutomatica: 0,
  ...parcial,
});

/**
 * Lo que estas pruebas defienden es lo que hacía ilegible la fila anterior: dos
 * números pegados sin nada que dijera cuál era cuál, y el color como única
 * forma de saber de qué objetivo se hablaba.
 */
describe('TiraOds · fichas de dominó', () => {
  let fixture: ComponentFixture<TiraOds>;

  async function montar(contribuciones: ConteoOdsAgregado[], zona = 'Magdalena') {
    await TestBed.configureTestingModule({ imports: [TiraOds] }).compileComponents();
    fixture = TestBed.createComponent(TiraOds);
    fixture.componentRef.setInput('contribuciones', contribuciones);
    fixture.componentRef.setInput('zona', zona);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  /**
   * El color no puede ser el único portador del significado. Con diecisiete
   * objetivos, nadie recuerda los colores, y quien no distingue rojos de verdes
   * no tenía ninguna vía.
   */
  it('escribe el objetivo con letras, no solo con color', async () => {
    const raiz = await montar([conteo({})]);

    const ficha = raiz.querySelector('.ficha-domino')!;
    expect(ficha.querySelector('.sigla')!.textContent).toContain('ODS');
    expect(ficha.querySelector('.numero')!.textContent).toContain('4');
  });

  /**
   * Sin la unidad escrita, «4» sobre «3» se lee como una fracción o como el
   * número 43. La unidad es lo que separa las dos mitades del dominó.
   */
  it('la cantidad lleva su unidad', async () => {
    const raiz = await montar([conteo({ proyectos: 3 })]);

    expect(raiz.querySelector('.mitad-cuenta')!.textContent).toContain('3');
    expect(raiz.querySelector('.unidad')!.textContent).toBe('proyectos');
  });

  it('y concuerda en singular con un solo proyecto', async () => {
    const raiz = await montar([conteo({ proyectos: 1 })]);

    expect(raiz.querySelector('.unidad')!.textContent).toBe('proyecto');
  });

  /**
   * La tinta sale del cálculo WCAG, no de la fórmula de brillo que el mapa
   * usaba antes: sobre el verde del ODS 3 aquella elegía blanco, y blanco sobre
   * ese verde da 3,3:1, por debajo de la AA.
   */
  it('la tinta sobre el color oficial se calcula, no se elige a ojo', async () => {
    const raiz = await montar([conteo({ numero: 3, color: '#4C9F38' })]);

    const ficha = raiz.querySelector<HTMLElement>('.ficha-domino')!;
    expect(ficha.style.getPropertyValue('--ods-tinta')).toBe('#0d1b2e');
  });

  /** Quien no ve la pantalla necesita la frase entera, no «ODS 4 3». */
  it('la etiqueta accesible dice objetivo, nombre, cuenta y zona', async () => {
    const raiz = await montar([conteo({})], 'Magdalena');

    const etiqueta = raiz.querySelector('.ficha-domino')!.getAttribute('aria-label')!;
    expect(etiqueta).toContain('ODS 4');
    expect(etiqueta).toContain('Educación de calidad');
    expect(etiqueta).toContain('3 proyectos');
    expect(etiqueta).toContain('Magdalena');
  });

  /**
   * Se abre con un clic. El doble clic no existe en táctil, no tiene ninguna
   * señal que lo anuncie y no es alcanzable con teclado.
   */
  it('una sola pulsación abre el objetivo', async () => {
    const raiz = await montar([conteo({ numero: 11 })]);
    let abierto: ConteoOdsAgregado | null = null;
    fixture.componentInstance.abrir.subscribe((ods) => (abierto = ods));

    raiz.querySelector<HTMLButtonElement>('.ficha-domino')!.click();

    expect(abierto).not.toBeNull();
    expect(abierto!.numero).toBe(11);
  });

  /** Cada ficha es un botón: el tabulador las recorre sin ayuda de nadie. */
  it('cada ficha es un botón de verdad', async () => {
    const raiz = await montar([conteo({ numero: 4 }), conteo({ numero: 11 })]);

    const fichas = raiz.querySelectorAll('.ficha-domino');
    expect(fichas.length).toBe(2);
    for (const ficha of Array.from(fichas)) {
      expect(ficha.tagName).toBe('BUTTON');
      expect(ficha.getAttribute('type')).toBe('button');
    }
  });

  /**
   * Un par de flechas siempre presentes que a veces no hacen nada enseña a
   * desconfiar de los controles. Sin desbordamiento medido, no hay flechas.
   */
  it('no saca las flechas si no hay nada fuera de la vista', async () => {
    const raiz = await montar([conteo({})]);

    expect(raiz.querySelector('.mando-tira')).toBeNull();
  });

  /**
   * Desplazar la tira tiene que apagar y encender las flechas de los extremos.
   *
   * <p>Se prueba aquí porque en el navegador no se puede: el panel de vista
   * previa no compone fotogramas y **no entrega eventos de desplazamiento a
   * nadie** —se comprobó con un oyente propio puesto desde la consola, que
   * tampoco los recibió—. Esta prueba es lo único que sostiene la afirmación de
   * que el enganche existe, y falla si alguien quita el `(scroll)` de la
   * plantilla.
   */
  it('al desplazar, la flecha del extremo que se deja atrás se enciende', async () => {
    const raiz = await montar([
      conteo({ numero: 4 }),
      conteo({ numero: 6 }),
      conteo({ numero: 11 }),
    ]);

    const pista = raiz.querySelector<HTMLElement>('.pista-ods')!;
    Object.defineProperty(pista, 'clientWidth', { value: 200, configurable: true });
    Object.defineProperty(pista, 'scrollWidth', { value: 508, configurable: true });
    Object.defineProperty(pista, 'scrollLeft', { value: 0, writable: true, configurable: true });

    // Un primer desplazamiento de cero solo sirve para que se mida el ancho.
    pista.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();

    let flechas = raiz.querySelectorAll<HTMLButtonElement>('.mando-tira button');
    expect(flechas.length, 'la tira desborda y no salieron flechas').toBe(2);
    expect(flechas[0].disabled, 'al principio no hay nada a la izquierda').toBe(true);

    (pista as unknown as { scrollLeft: number }).scrollLeft = 150;
    pista.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();

    flechas = raiz.querySelectorAll<HTMLButtonElement>('.mando-tira button');
    expect(flechas[0].disabled, 'se desplazó y la flecha de volver sigue apagada').toBe(false);

    // Y al llegar al final se apaga la de avanzar: 150 + 200 = 350 < 508 todavía,
    // así que se lleva hasta el tope real.
    (pista as unknown as { scrollLeft: number }).scrollLeft = 308;
    pista.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();

    flechas = raiz.querySelectorAll<HTMLButtonElement>('.mando-tira button');
    expect(flechas[1].disabled, 'llegó al final y la flecha de avanzar sigue viva').toBe(true);
    expect(flechas[0].disabled).toBe(false);
  });

  describe('arrastrar la tira con el ratón', () => {
    let capturas: number[] = [];

    /** Deja la pista desbordada y devuelve sus elementos. */
    async function tiraDesbordada() {
      const raiz = await montar([
        conteo({ numero: 4 }),
        conteo({ numero: 6 }),
        conteo({ numero: 11 }),
      ]);
      const pista = raiz.querySelector<HTMLElement>('.pista-ods')!;
      Object.defineProperty(pista, 'clientWidth', { value: 200, configurable: true });
      Object.defineProperty(pista, 'scrollWidth', { value: 508, configurable: true });
      Object.defineProperty(pista, 'scrollLeft', { value: 0, writable: true, configurable: true });
      capturas = [];
      pista.setPointerCapture = (id: number) => {
        capturas.push(id);
      };
      pista.releasePointerCapture = () => undefined;
      pista.hasPointerCapture = () => true;
      pista.dispatchEvent(new Event('scroll'));
      fixture.detectChanges();
      return { raiz, pista };
    }

    const puntero = (tipo: string, x: number) =>
      new PointerEvent(tipo, {
        clientX: x,
        button: 0,
        bubbles: true,
        pointerId: 1,
        pointerType: 'mouse',
      });

    it('mueve la tira al arrastrar, siguiendo a la mano', async () => {
      const { pista } = await tiraDesbordada();

      pista.dispatchEvent(puntero('pointerdown', 300));
      pista.dispatchEvent(puntero('pointermove', 220));
      fixture.detectChanges();

      // La mano va a la izquierda 80 px, el contenido avanza 80: se agarra la
      // tira, no se empuja una barra.
      expect(pista.scrollLeft).toBe(80);
    });

    /**
     * Lo que más fácil se rompe de un carrusel arrastrable: soltar sobre una
     * ficha abre esa ficha. Deslizar acabaría abriendo un objetivo al azar.
     */
    it('soltar después de arrastrar NO abre el objetivo', async () => {
      const { raiz, pista } = await tiraDesbordada();
      let abierto: ConteoOdsAgregado | null = null;
      fixture.componentInstance.abrir.subscribe((ods) => (abierto = ods));

      pista.dispatchEvent(puntero('pointerdown', 300));
      pista.dispatchEvent(puntero('pointermove', 220));
      pista.dispatchEvent(puntero('pointerup', 220));
      raiz.querySelector<HTMLButtonElement>('.ficha-domino')!.click();

      expect(abierto, 'un arrastre abrió una ficha').toBeNull();
    });

    /** Y un clic de verdad sigue abriendo: el temblor de la mano no cuenta. */
    it('un clic quieto abre el objetivo, aunque la mano tiemble un píxel', async () => {
      const { raiz, pista } = await tiraDesbordada();
      let abierto: ConteoOdsAgregado | null = null;
      fixture.componentInstance.abrir.subscribe((ods) => (abierto = ods));

      pista.dispatchEvent(puntero('pointerdown', 300));
      pista.dispatchEvent(puntero('pointermove', 301));
      pista.dispatchEvent(puntero('pointerup', 301));
      raiz.querySelector<HTMLButtonElement>('.ficha-domino')!.click();

      expect(abierto).not.toBeNull();
      expect(abierto!.numero).toBe(4);
    });

    /** El siguiente clic vuelve a funcionar: la marca no se queda pegada. */
    it('tras un arrastre, el clic siguiente vuelve a abrir', async () => {
      const { raiz, pista } = await tiraDesbordada();
      const abiertos: number[] = [];
      fixture.componentInstance.abrir.subscribe((ods) => abiertos.push(ods.numero));

      pista.dispatchEvent(puntero('pointerdown', 300));
      pista.dispatchEvent(puntero('pointermove', 220));
      pista.dispatchEvent(puntero('pointerup', 220));
      raiz.querySelector<HTMLButtonElement>('.ficha-domino')!.click();
      raiz.querySelector<HTMLButtonElement>('.ficha-domino')!.click();

      expect(abiertos).toEqual([4]);
    });

    /**
     * La regla que hace que el clic siga funcionando, y que ya se rompió una
     * vez: **no se captura el puntero al pulsar**, solo al arrastrar.
     *
     * <p>Capturar en `pointerdown` redirige a la pista todo lo que venga
     * después, el `pointerup` incluido, así que el navegador calcula el `click`
     * sobre la pista y no sobre la ficha: pulsar un objetivo dejaba de abrir
     * nada y no aparecía ningún error por ninguna parte.
     *
     * <p>El comportamiento del navegador no se puede reproducir aquí —jsdom no
     * reencamina el clic—, así que lo que se fija es la regla: al pulsar, cero
     * capturas; al pasar del umbral, una.
     */
    it('no captura el puntero al pulsar, solo al empezar a arrastrar', async () => {
      const { pista } = await tiraDesbordada();

      pista.dispatchEvent(puntero('pointerdown', 300));
      expect(capturas, 'capturar al pulsar deja el clic sin destino').toEqual([]);

      pista.dispatchEvent(puntero('pointermove', 299));
      expect(capturas, 'un píxel todavía es una pulsación').toEqual([]);

      pista.dispatchEvent(puntero('pointermove', 250));
      expect(capturas, 'ya es un arrastre: ahora sí se captura').toEqual([1]);
    });

    /** Sin desbordamiento no hay nada que arrastrar, y el cursor no lo promete. */
    it('sin desbordamiento no se arrastra ni se ofrece la mano', async () => {
      const raiz = await montar([conteo({ numero: 4 })]);
      const pista = raiz.querySelector<HTMLElement>('.pista-ods')!;
      Object.defineProperty(pista, 'scrollLeft', { value: 0, writable: true, configurable: true });

      expect(pista.classList.contains('arrastrable')).toBe(false);
      pista.dispatchEvent(puntero('pointerdown', 300));
      pista.dispatchEvent(puntero('pointermove', 200));
      expect(pista.scrollLeft).toBe(0);
    });
  });

  /**
   * El caso que se escapaba: el componente NO se recrea al entrar en otro
   * departamento, solo cambia su entrada. Si la medida solo se tomara en el
   * primer render o al desplazar, las flechas seguirían contando los objetivos
   * del departamento anterior —o no aparecerían nunca en el nuevo—.
   *
   * En jsdom todos los anchos son cero, así que se fijan a mano sobre la pista:
   * lo que se prueba es que algo vuelve a medir, no cuánto mide jsdom.
   */
  it('vuelve a medir cuando cambian los objetivos, sin desplazar ni redimensionar', async () => {
    const raiz = await montar([conteo({ numero: 4 })]);
    expect(raiz.querySelector('.mando-tira')).toBeNull();

    const pista = raiz.querySelector<HTMLElement>('.pista-ods')!;
    Object.defineProperty(pista, 'clientWidth', { value: 200, configurable: true });
    Object.defineProperty(pista, 'scrollWidth', { value: 508, configurable: true });

    fixture.componentRef.setInput('contribuciones', [
      conteo({ numero: 4 }),
      conteo({ numero: 6 }),
      conteo({ numero: 11 }),
    ]);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const mando = raiz.querySelector('.mando-tira');
    expect(mando, 'la tira desborda y nadie volvió a medirla').not.toBeNull();
    const flechas = mando!.querySelectorAll('button');
    expect(flechas[0].getAttribute('aria-label')).toBe('Ver los objetivos anteriores');
    // Al principio no hay nada a la izquierda: esa flecha nace apagada.
    expect((flechas[0] as HTMLButtonElement).disabled).toBe(true);
    expect((flechas[1] as HTMLButtonElement).disabled).toBe(false);
  });
});
