import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { Shell } from './shell';

/**
 * La escala compacta es del puesto de trabajo, no de la cara pública. Quien la
 * enciende es este armazón —se monta con la sesión y se destruye al salir—, así
 * que la marca de la raíz tiene que aparecer y desaparecer con él. Si se quedara
 * puesta, el acceso y la portada se dibujarían al 80 % después de cerrar sesión.
 */
describe('Shell · escala del área autenticada', () => {
  beforeEach(() => {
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
});
