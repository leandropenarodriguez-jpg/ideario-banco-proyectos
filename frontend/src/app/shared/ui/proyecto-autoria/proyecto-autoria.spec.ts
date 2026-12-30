import { TestBed } from '@angular/core/testing';

import { ProyectoAutoria } from './proyecto-autoria';

describe('ProyectoAutoria', () => {
  it('presenta el autor y el año como una sola firma', () => {
    const fixture = TestBed.createComponent(ProyectoAutoria);
    fixture.componentRef.setInput('autor', 'Camilo Barros');
    fixture.componentRef.setInput('ano', 'PRY-2025-0015');
    fixture.detectChanges();

    const elementos = fixture.nativeElement.querySelectorAll('span') as NodeListOf<HTMLElement>;
    const partes = Array.from(elementos).map((elemento) => elemento.textContent?.trim());

    expect(partes).toEqual(['Camilo Barros', '·', '2025']);
  });

  it('no deja un separador huérfano cuando no hay año', () => {
    const fixture = TestBed.createComponent(ProyectoAutoria);
    fixture.componentRef.setInput('autor', 'Camilo Barros');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent.trim()).toBe('Camilo Barros');
  });
});
