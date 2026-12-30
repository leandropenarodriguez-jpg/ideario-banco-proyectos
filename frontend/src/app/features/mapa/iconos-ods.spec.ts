import { TestBed } from '@angular/core/testing';

import { Icono, NombreIcono } from '../../shared/ui/icono/icono';

const ICONOS_ODS = Array.from({ length: 17 }, (_, indice) => `ods-${indice + 1}` as NombreIcono);

describe('Iconografía ODS del mapa', () => {
  it('dibuja diecisiete pictogramas lineales propios y distintos', () => {
    TestBed.configureTestingModule({ imports: [Icono] });
    const dibujos = new Set<string>();

    for (const nombre of ICONOS_ODS) {
      const fixture = TestBed.createComponent(Icono);
      fixture.componentRef.setInput('nombre', nombre);
      fixture.detectChanges();

      const svg = fixture.nativeElement.querySelector('svg') as SVGElement;
      expect(svg.getAttribute('stroke-width')).toBe('1.7');
      expect(svg.querySelector('image')).toBeNull();
      expect(svg.querySelectorAll('path, circle, rect').length).toBeGreaterThan(0);
      dibujos.add(svg.innerHTML.replace(/ng-reflect-[^=]+="[^"]*"/g, ''));
    }

    expect(dibujos.size).toBe(17);
  });
});
