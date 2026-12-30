import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';

import { NavegacionDeslizante, PaginaDeAnalisis } from './navegacion-deslizante';

const PAGINAS: PaginaDeAnalisis[] = [
  { id: 'estado-y-tiempo', etiqueta: 'Estado y tiempo' },
  { id: 'territorio', etiqueta: 'Territorio' },
  { id: 'calidad', etiqueta: 'Calidad' },
];

/** Anfitrión mínimo: sostiene la página activa como haría el armazón. */
@Component({
  selector: 'app-anfitrion-de-prueba',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [NavegacionDeslizante],
  template: `
    <app-navegacion-deslizante
      [paginas]="paginas"
      [activa]="activa()"
      (activaChange)="activa.set($event)"
      [contenido]="contenido"
    />
    <ng-template #contenido let-pagina>
      <p class="contenido-de-prueba">Contenido de {{ pagina.etiqueta }}</p>
    </ng-template>
  `,
})
class Anfitrion {
  readonly paginas = PAGINAS;
  readonly activa = signal('estado-y-tiempo');
}

describe('NavegacionDeslizante', () => {
  let fixture: ComponentFixture<Anfitrion>;
  let carril: HTMLElement;
  let desplazamientos: { left: number }[];

  const pestanas = () =>
    Array.from(
      fixture.nativeElement.querySelectorAll('[role="tab"]') as NodeListOf<HTMLButtonElement>,
    );

  const activa = () => fixture.componentInstance.activa();

  /** jsdom no desplaza de verdad: se fija la geometría y se avisa a mano. */
  const deslizarHasta = (indice: number) => {
    Object.defineProperty(carril, 'scrollLeft', {
      value: indice * 300,
      writable: true,
      configurable: true,
    });
    carril.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();
  };

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Anfitrion] });
    fixture = TestBed.createComponent(Anfitrion);
    await fixture.whenStable();
    fixture.detectChanges();

    carril = fixture.nativeElement.querySelector('.carril') as HTMLElement;
    Object.defineProperty(carril, 'clientWidth', { value: 300, configurable: true });
    desplazamientos = [];
    carril.scrollTo = vi.fn((opciones: ScrollToOptions) => {
      desplazamientos.push({ left: opciones.left ?? 0 });
    }) as unknown as typeof carril.scrollTo;
  });

  describe('los dos sentidos están sincronizados', () => {
    it('pulsar un botón desliza el carril hasta esa página', async () => {
      pestanas()[2].click();
      await fixture.whenStable();
      fixture.detectChanges();

      expect(activa()).toBe('calidad');
      expect(desplazamientos.at(-1)?.left).toBe(600);
    });

    it('deslizar cambia el botón activo, sin volver a desplazar', async () => {
      deslizarHasta(1);
      await fixture.whenStable();

      expect(activa()).toBe('territorio');
      expect(pestanas()[1].getAttribute('aria-selected')).toBe('true');
      expect(pestanas()[0].getAttribute('aria-selected')).toBe('false');
      // Si el gesto provocara además un desplazamiento programado, el carril
      // pelearía contra el dedo.
      expect(desplazamientos).toHaveLength(0);
    });
  });

  describe('teclado', () => {
    it('las flechas recorren las pestañas y dan la vuelta', async () => {
      const lista = fixture.nativeElement.querySelector('[role="tablist"]') as HTMLElement;

      lista.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));
      await fixture.whenStable();
      expect(activa()).toBe('territorio');

      lista.dispatchEvent(new KeyboardEvent('keydown', { key: 'End', bubbles: true }));
      await fixture.whenStable();
      expect(activa()).toBe('calidad');

      lista.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));
      await fixture.whenStable();
      expect(activa()).toBe('estado-y-tiempo');
    });

    it('solo la pestaña activa entra en el recorrido del tabulador', () => {
      // Foco itinerante: se tabula una vez a la fila y se cambia con flechas,
      // no se tabula seis veces para llegar a la última.
      expect(pestanas().map((boton) => boton.getAttribute('tabindex'))).toEqual(['0', '-1', '-1']);
    });

    it('las páginas que no se ven quedan inertes', () => {
      const paneles = Array.from(
        fixture.nativeElement.querySelectorAll('[role="tabpanel"]') as NodeListOf<HTMLElement>,
      );

      expect(paneles[0].hasAttribute('inert')).toBe(false);
      expect(paneles[1].hasAttribute('inert')).toBe(true);
      expect(paneles[2].hasAttribute('inert')).toBe(true);
    });
  });

  it('no avanza solo', async () => {
    // La misma lección del carrusel de los ODS: un panel que se mueve sin que
    // nadie lo pida le quita el control al lector.
    vi.useFakeTimers();
    try {
      vi.advanceTimersByTime(30_000);
    } finally {
      vi.useRealTimers();
    }
    fixture.detectChanges();

    expect(activa()).toBe('estado-y-tiempo');
    expect(desplazamientos).toHaveLength(0);
  });

  it('monta la página visible y sus vecinas, no las seis', async () => {
    // Seis tableros vivos a la vez convierten el deslizamiento en una animación
    // a tirones, y entonces el patrón deja de tener sentido.
    const montadas = () =>
      (fixture.nativeElement.querySelectorAll('.contenido-de-prueba') as NodeListOf<HTMLElement>)
        .length;

    expect(montadas()).toBe(2);

    pestanas()[2].click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(montadas()).toBe(3);
  });

  it('la posición se dice con número y con nombre', () => {
    const posicion = fixture.nativeElement.querySelector('.posicion') as HTMLElement;

    expect(posicion.textContent).toContain('1 de 3');
    expect(posicion.textContent).toContain('Estado y tiempo');
  });

  it('el cambio de página se anuncia', async () => {
    pestanas()[1].click();
    await fixture.whenStable();
    fixture.detectChanges();

    const anuncio = fixture.nativeElement.querySelector('[role="status"]') as HTMLElement;
    expect(anuncio.textContent).toContain('Página 2 de 3: Territorio');
  });
});
