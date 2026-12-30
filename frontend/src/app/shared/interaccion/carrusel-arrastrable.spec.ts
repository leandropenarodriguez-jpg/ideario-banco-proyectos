import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it, vi } from 'vitest';

import { CarruselArrastrable } from './carrusel-arrastrable';

@Component({
  standalone: true,
  imports: [CarruselArrastrable],
  template: `
    <div class="pista" appCarrusel #carrusel="carrusel">
      @for (bloque of bloques(); track bloque) {
        <button type="button" class="bloque" (click)="pulsados.push(bloque)">{{ bloque }}</button>
      }
    </div>
    <p class="lectura">{{ carrusel.indiceVisible() }}|{{ carrusel.hayCarrusel() }}</p>
  `,
})
class Anfitrion {
  readonly bloques = signal(['a', 'b', 'c']);
  readonly pulsados: string[] = [];
}

/**
 * La geometría se falsea porque el entorno de pruebas no maqueta: sin maqueta,
 * `scrollWidth` y `clientWidth` valen cero y no habría nada que medir. Lo que se
 * prueba es la ARITMÉTICA sobre esas medidas, que es lo que se equivoca.
 */
function medidas(
  pista: HTMLElement,
  { visible, total }: { visible: number; total: number },
): void {
  Object.defineProperty(pista, 'clientWidth', { value: visible, configurable: true });
  Object.defineProperty(pista, 'scrollWidth', { value: total, configurable: true });
  Object.defineProperty(pista, 'scrollLeft', { value: 0, writable: true, configurable: true });
  // Tres bloques de 176 con 8 de hueco, que es la medida real de la bandeja.
  Array.from(pista.querySelectorAll<HTMLElement>('.bloque')).forEach((bloque, indice) => {
    Object.defineProperty(bloque, 'offsetLeft', { value: indice * 184, configurable: true });
    Object.defineProperty(bloque, 'offsetWidth', { value: 176, configurable: true });
  });
}

const puntero = (tipo: string, x: number) =>
  new PointerEvent(tipo, {
    clientX: x,
    button: 0,
    bubbles: true,
    pointerId: 1,
    pointerType: 'mouse',
  });

/**
 * Desplaza y refresca. Lo segundo no es un adorno del entorno de pruebas: la
 * aplicación es sin zona, así que un cambio de señal marca la vista y hay que
 * pedirle que se dibuje. Sin esto el texto leído es el del primer render y la
 * comprobación no vale nada.
 */
function desplazar(pista: HTMLElement, a: number): void {
  pista.scrollLeft = a;
  pista.dispatchEvent(new Event('scroll'));
}

function arrastrar(pista: HTMLElement, desde: number, hasta: number): void {
  pista.dispatchEvent(puntero('pointerdown', desde));
  pista.dispatchEvent(puntero('pointermove', hasta));
  pista.dispatchEvent(puntero('pointerup', hasta));
}

describe('CarruselArrastrable', () => {
  let fixture: ComponentFixture<Anfitrion>;

  async function montar() {
    fixture = TestBed.createComponent(Anfitrion);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const raiz = fixture.nativeElement as HTMLElement;
    return { raiz, pista: raiz.querySelector<HTMLElement>('.pista')! };
  }

  it('deja de prometer arrastre en cuanto el contenido cabe a la vista', async () => {
    const { pista } = await montar();
    medidas(pista, { visible: 400, total: 700 });
    pista.setPointerCapture = vi.fn();
    pista.hasPointerCapture = () => true;
    pista.releasePointerCapture = vi.fn();
    desplazar(pista, 0);

    arrastrar(pista, 300, 200);
    expect(pista.scrollLeft).toBe(100);

    // Mismo carrusel, contenido que ahora cabe. Se comprueba el CAMBIO y no el
    // estado: con las medidas a cero —o sea, sin haber medido nada— «cabe todo»
    // también sería cierto, y la prueba pasaría sin probar nada.
    Object.defineProperty(pista, 'scrollWidth', { value: 400, configurable: true });
    desplazar(pista, 0);

    arrastrar(pista, 300, 200);
    expect(pista.scrollLeft).toBe(0);

    fixture.destroy();
  });

  /**
   * El umbral existe porque el temblor de una mano al hacer clic mueve uno o dos
   * píxeles. Contarlo como arrastre haría que pulsar fallara de vez en cuando,
   * que es el fallo más difícil de reproducir que existe.
   */
  it('un movimiento por debajo del umbral sigue siendo un clic', async () => {
    const { pista } = await montar();
    medidas(pista, { visible: 400, total: 700 });
    pista.dispatchEvent(new Event('scroll'));
    const capturar = vi.fn();
    pista.setPointerCapture = capturar;

    arrastrar(pista, 100, 102);
    pista.querySelector<HTMLButtonElement>('.bloque')!.click();

    expect(capturar).not.toHaveBeenCalled();
    expect(fixture.componentInstance.pulsados).toEqual(['a']);

    fixture.destroy();
  });

  /**
   * Y pasado el umbral, dos cosas a la vez: la tira se mueve y el clic con el
   * que termina el gesto NO abre el bloque que quedó debajo del cursor.
   *
   * <p>La captura se comprueba con un espía y no se sustituye por una función
   * vacía: mockearla en silencio es lo que escondió en su día que capturar
   * demasiado pronto mataba el clic. Un espía deja el fallo a la vista.
   */
  it('arrastra la tira y no abre el bloque en el que se suelta', async () => {
    const { pista } = await montar();
    medidas(pista, { visible: 400, total: 700 });
    pista.dispatchEvent(new Event('scroll'));
    const capturar = vi.fn();
    pista.setPointerCapture = capturar;
    pista.hasPointerCapture = () => true;
    pista.releasePointerCapture = vi.fn();

    arrastrar(pista, 300, 200);

    expect(capturar).toHaveBeenCalledTimes(1);
    // El contenido sigue a la mano: se tiró 100 px hacia la izquierda, así que la
    // tira se desplaza 100 px hacia la derecha.
    expect(pista.scrollLeft).toBe(100);

    const bloque = pista.querySelector<HTMLButtonElement>('.bloque')!;
    bloque.click();
    expect(fixture.componentInstance.pulsados).toEqual([]);

    // Y solo ese clic: el siguiente vuelve a valer, o el carrusel quedaría muerto
    // después del primer arrastre.
    bloque.click();
    expect(fixture.componentInstance.pulsados).toEqual(['a']);

    fixture.destroy();
  });

  /**
   * El punto que se enciende es el del bloque que ocupa el CENTRO, no el del
   * primero que se asome: con dos bloques a la vista y uno cortado por la mitad,
   * el primero visible es el que se está abandonando.
   */
  it('señala el bloque del centro, y en los extremos el del extremo', async () => {
    const { raiz, pista } = await montar();
    // Tres bloques de 176 con 8 de hueco: 544 de contenido en 400 de ventana, o
    // sea 144 de recorrido.
    medidas(pista, { visible: 400, total: 544 });
    const leer = () => {
      fixture.detectChanges();
      return raiz.querySelector('.lectura')!.textContent;
    };

    desplazar(pista, 0);
    expect(leer()).toContain('0|true');

    // Centro en 272, que es justo el punto medio del bloque «b».
    desplazar(pista, 72);
    expect(leer()).toContain('1|true');

    // Al tope: el centro caería en «b» (distancia 56 contra 88 de «c»), pero «c»
    // está entero delante, así que el punto es el suyo.
    desplazar(pista, 144);
    expect(leer()).toContain('2|true');

    fixture.destroy();
  });

  /**
   * La directiva no ve las entradas del componente que la usa, así que mira el
   * DOM. Sin esto, quitar un bloque dejaría los puntos contando los de antes.
   */
  it('vuelve a medir cuando cambia el contenido, sin que nadie se desplace', async () => {
    const { raiz, pista } = await montar();
    medidas(pista, { visible: 400, total: 736 });
    desplazar(pista, 0);
    fixture.detectChanges();
    expect(raiz.querySelector('.lectura')!.textContent).toContain('|true');

    // Se queda un solo bloque, así que ya cabe todo. NO se dispara ningún
    // `scroll`: si la remedida por contenido no funcionara, los puntos seguirían
    // prometiendo tira que ya no existe.
    fixture.componentInstance.bloques.set(['a']);
    fixture.detectChanges();
    Object.defineProperty(pista, 'scrollWidth', { value: 176, configurable: true });
    // El observador de mutaciones avisa en una microtarea.
    await Promise.resolve();
    await Promise.resolve();
    fixture.detectChanges();

    expect(raiz.querySelector('.lectura')!.textContent).toContain('|false');

    fixture.destroy();
  });
});
