import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';

import { MiniaturaProyecto } from './miniatura-proyecto';

describe('MiniaturaProyecto', () => {
  const montar = (imagen: { url: string; descripcion: string } | null, tamano = 38) => {
    const fixture = TestBed.createComponent(MiniaturaProyecto);
    fixture.componentRef.setInput('imagen', imagen);
    fixture.componentRef.setInput('tamano', tamano);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  /**
   * Sin imagen no dice nada que el título no diga ya, así que no puede aparecer
   * dos veces en un lector de pantalla.
   */
  it('sin imagen pinta el hueco del sistema y se retira del árbol accesible', () => {
    const raiz = montar(null);

    const hueco = raiz.querySelector('.miniatura--vacia');
    expect(hueco).not.toBeNull();
    expect(hueco?.getAttribute('aria-hidden')).toBe('true');
    expect(raiz.querySelector('svg')).not.toBeNull();
    expect(raiz.querySelector('img')).toBeNull();
  });

  it('con imagen la pinta con la descripción de quien la subió', () => {
    const raiz = montar({ url: 'https://ideario.test/portada.jpg', descripcion: 'Huerta escolar' });

    const imagen = raiz.querySelector('img');
    expect(imagen?.getAttribute('src')).toBe('https://ideario.test/portada.jpg');
    expect(imagen?.getAttribute('alt')).toBe('Huerta escolar');
    expect(imagen?.getAttribute('loading')).toBe('lazy');
    expect(raiz.querySelector('.miniatura--vacia')).toBeNull();
  });

  /** La estampa mide lo que le pidan; el glifo va dentro y no la manda. */
  it('el tamaño manda sobre la caja en las dos formas', () => {
    expect(montar(null, 48).querySelector<HTMLElement>('.miniatura')?.style.width).toBe('48px');
    expect(
      montar({ url: 'https://ideario.test/p.jpg', descripcion: 'Portada' }, 48).querySelector<HTMLElement>(
        '.miniatura',
      )?.style.height,
    ).toBe('48px');
  });
});
