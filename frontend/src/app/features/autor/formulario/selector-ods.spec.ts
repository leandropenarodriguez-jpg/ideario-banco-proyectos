import { WritableSignal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { OdsService } from '../../../core/data/ods.service';
import { ContribucionOdsEnviada, DeclaracionOdsProyecto } from '../../../core/models/modelos';
import { SelectorOds } from './selector-ods';

function diferida<T>() {
  let resolver!: (valor: T) => void;
  const promise = new Promise<T>((resolve) => (resolver = resolve));
  return { promise, resolver };
}

const declaracion = (id: string, numeroOds: number): DeclaracionOdsProyecto => ({
  declaracionId: id,
  version: 1,
  requiereDeclaracion: false,
  declaradaPorId: '10',
  declaradaEl: '2026-08-01T10:00:00Z',
  estadoValidacion: 'sin_validar',
  validadaEl: null,
  validadaPorId: null,
  validadaPor: null,
  via: null,
  contribuciones: [
    {
      id: `${id}-1`,
      numeroOds,
      nombreOds: 'Objetivo',
      color: '#C5192D',
      principal: true,
      contribucion: `Contribución ${id}`,
      automatica: false,
      analisisId: null,
      estadoValidacion: 'sin_validar',
      observacion: null,
    },
  ],
});

describe('SelectorOds', () => {
  it('considera válida y guardada una selección vacía', async () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: OdsService,
          useValue: {
            catalogo: () => Promise.resolve([]),
            declaracion: () =>
              Promise.resolve({ ...declaracion('vacia', 4), contribuciones: [] }),
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(SelectorOds);
    const componente = fixture.componentInstance as unknown as {
      seleccionValida(): boolean;
      guardado: WritableSignal<string>;
    };

    fixture.componentRef.setInput('proyectoId', '1');
    fixture.detectChanges();
    await Promise.resolve();
    await Promise.resolve();

    expect(componente.seleccionValida()).toBe(true);
    expect(componente.guardado()).toBe('guardado');
  });

  it('una respuesta tardía del proyecto anterior no pisa el borrador visible', async () => {
    const primera = diferida<DeclaracionOdsProyecto>();
    const segunda = diferida<DeclaracionOdsProyecto>();
    TestBed.configureTestingModule({
      providers: [
        {
          provide: OdsService,
          useValue: {
            catalogo: () =>
              Promise.resolve([
                { numero: 4, nombre: 'Educación de calidad', color: '#C5192D' },
                { numero: 11, nombre: 'Ciudades y comunidades sostenibles', color: '#FD9D24' },
              ]),
            declaracion: (id: string) => (id === '1' ? primera.promise : segunda.promise),
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(SelectorOds);
    const componente = fixture.componentInstance as unknown as {
      declaracion: WritableSignal<DeclaracionOdsProyecto | null>;
      borrador: WritableSignal<ContribucionOdsEnviada[]>;
      guardado: WritableSignal<string>;
    };

    fixture.componentRef.setInput('proyectoId', '1');
    fixture.detectChanges();
    fixture.componentRef.setInput('proyectoId', '2');
    fixture.detectChanges();

    expect(componente.declaracion()).toBeNull();
    expect(componente.borrador()).toEqual([]);
    expect(componente.guardado()).toBe('guardando');

    segunda.resolver(declaracion('dos', 11));
    await Promise.resolve();
    await Promise.resolve();
    primera.resolver(declaracion('uno', 4));
    await Promise.resolve();
    await Promise.resolve();

    expect(componente.declaracion()?.declaracionId).toBe('dos');
    expect(componente.borrador()[0].numeroOds).toBe(11);
  });
});
