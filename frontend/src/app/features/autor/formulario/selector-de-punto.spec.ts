import { ComponentFixture, TestBed } from '@angular/core/testing';
import { NEVER } from 'rxjs';

import { MapaService } from '../../../core/data/mapa.service';
import { MunicipioCatalogo, UbicacionDeFicha } from '../../../core/models/modelos';
import { ubicacionNueva } from './coordenada';
import { SelectorDePunto } from './selector-de-punto';

/**
 * El mapa no se monta: `configuracion` se queda en `null` porque el servicio no
 * emite nunca, y la plantilla se queda en el esqueleto. Es lo mismo que hace la
 * prueba del mapa territorial, y por la misma razón: MapLibre necesita un
 * contexto WebGL que no existe aquí, y lo que hay que comprobar —qué lista sale
 * de cada gesto— no depende de que se dibuje nada.
 */
const MUNICIPIOS: MunicipioCatalogo[] = [
  { id: '1', nombre: 'Riohacha', codigoDane: '44001', latitud: 11.5448, longitud: -72.9072 },
  { id: '2', nombre: 'Maicao', codigoDane: '44430', latitud: 11.3778, longitud: -72.2394 },
  { id: '3', nombre: 'Sin centroide', codigoDane: '44999', latitud: null, longitud: null },
];

type BajoPrueba = {
  elegir(indice: number): void;
  situarEscrito(): void;
  escribirLatitud(texto: string): void;
  escribirLongitud(texto: string): void;
  quitarPunto(): void;
  agregar(municipioId: string): void;
  quitarLugar(indice: number): void;
  alPulsarMapa(evento: { lngLat: { lat: number; lng: number } }): void;
  latitudEscrita(): string;
  longitudEscrita(): string;
  errorCoordenada(): string;
  avisoDeDistancia(): number;
  situados(): number;
  municipiosDisponibles(): MunicipioCatalogo[];
  municipioPrincipalDisponible(): MunicipioCatalogo | null;
};

describe('SelectorDePunto', () => {
  let fixture: ComponentFixture<SelectorDePunto>;
  let emitido: UbicacionDeFicha[][];

  function montar(ubicaciones: UbicacionDeFicha[], principal: string | null = '1') {
    TestBed.configureTestingModule({
      imports: [SelectorDePunto],
      providers: [{ provide: MapaService, useValue: { configuracion: () => NEVER } }],
    });

    fixture = TestBed.createComponent(SelectorDePunto);
    fixture.componentRef.setInput('ubicaciones', ubicaciones);
    fixture.componentRef.setInput('municipios', MUNICIPIOS);
    fixture.componentRef.setInput('municipioPrincipal', principal);
    emitido = [];
    fixture.componentInstance.cambio.subscribe((lista) => {
      emitido.push(lista);
      fixture.componentRef.setInput('ubicaciones', lista);
    });
    fixture.detectChanges();
    return fixture.componentInstance as unknown as BajoPrueba;
  }

  it('propone empezar por el municipio de impacto cuando no hay ningún lugar', () => {
    const componente = montar([]);

    expect(componente.municipioPrincipalDisponible()?.nombre).toBe('Riohacha');
  });

  it('no propone nada si la ficha aún no tiene municipio', () => {
    const componente = montar([], null);

    expect(componente.municipioPrincipalDisponible()).toBeNull();
  });

  it('añade un lugar sin punto y lo deja elegido', () => {
    const componente = montar([]);

    componente.agregar('1');

    expect(emitido.at(-1)).toEqual([ubicacionNueva('1')]);
  });

  /** El índice único de la base rechaza dos filas del mismo municipio. */
  it('no ofrece un municipio que ya está en la lista', () => {
    const componente = montar([ubicacionNueva('1')]);

    expect(componente.municipiosDisponibles().map((m) => m.id)).toEqual(['2', '3']);
  });

  it('sitúa el lugar elegido al pulsar el mapa', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.alPulsarMapa({ lngLat: { lat: 11.5448, lng: -72.9072 } });

    expect(emitido.at(-1)).toEqual([
      { ...ubicacionNueva('1'), latitud: 11.5448, longitud: -72.9072 },
    ]);
  });

  it('sitúa solo el lugar elegido y deja los demás como estaban', () => {
    const componente = montar([ubicacionNueva('1'), ubicacionNueva('2')]);

    componente.elegir(1);
    componente.alPulsarMapa({ lngLat: { lat: 11.3778, lng: -72.2394 } });

    const lista = emitido.at(-1)!;
    expect(lista[0].latitud).toBeNull();
    expect(lista[1].latitud).toBe(11.3778);
  });

  it('recorta el punto a los seis decimales que admite la base', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.alPulsarMapa({ lngLat: { lat: 11.54481234567, lng: -72.90721234567 } });

    expect(emitido.at(-1)![0].latitud).toBe(11.544812);
  });

  it('escribe la coordenada a mano con coma decimal', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.escribirLatitud('11,5448');
    componente.escribirLongitud('-72,9072');
    componente.situarEscrito();

    expect(emitido.at(-1)![0]).toMatchObject({ latitud: 11.5448, longitud: -72.9072 });
  });

  /** Lo que se copia de Google Maps entra de una vez y se reparte solo. */
  it('reparte el par pegado en el campo de latitud', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.escribirLatitud('11.5448, -72.9072');

    expect(componente.longitudEscrita()).toBe('-72.9072');
    expect(emitido.at(-1)![0]).toMatchObject({ latitud: 11.5448, longitud: -72.9072 });
  });

  it('avisa y no guarda cuando falta uno de los dos números', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.escribirLatitud('11,5448');
    componente.situarEscrito();

    expect(emitido).toHaveLength(0);
    expect(componente.errorCoordenada()).toContain('los dos números');
  });

  /**
   * El error más frecuente al copiar coordenadas. Con el par invertido la
   * latitud vale −72,9, que no existe en Colombia: se rechaza con su motivo en
   * vez de guardar un proyecto en mitad del océano Índico.
   */
  it('rechaza la latitud y la longitud cambiadas de sitio', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.alPulsarMapa({ lngLat: { lat: -72.9072, lng: 11.5448 } });

    expect(emitido).toHaveLength(0);
    expect(componente.errorCoordenada()).toContain('fuera de Colombia');
  });

  it('quita el punto sin quitar el lugar', () => {
    const componente = montar([{ ...ubicacionNueva('1'), latitud: 11.5448, longitud: -72.9072 }]);

    componente.quitarPunto();

    expect(emitido.at(-1)).toEqual([ubicacionNueva('1')]);
  });

  it('quita el lugar entero', () => {
    const componente = montar([ubicacionNueva('1'), ubicacionNueva('2')]);

    componente.quitarLugar(0);

    expect(emitido.at(-1)).toEqual([ubicacionNueva('2')]);
  });

  /** Quitar el último dejaría `elegida` apuntando a una posición inexistente. */
  it('no se queda apuntando fuera de la lista al quitar el último', () => {
    const componente = montar([ubicacionNueva('1'), ubicacionNueva('2')]);

    componente.elegir(1);
    componente.quitarLugar(1);
    fixture.detectChanges();

    expect(() => componente.situados()).not.toThrow();
    expect(componente.situados()).toBe(0);
  });

  it('avisa cuando el punto queda lejos de la cabecera del municipio', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.alPulsarMapa({ lngLat: { lat: 11.3778, lng: -72.2394 } });
    fixture.detectChanges();

    expect(componente.avisoDeDistancia()).toBeGreaterThan(60);
  });

  it('no avisa por un punto dentro del propio municipio', () => {
    const componente = montar([ubicacionNueva('1')]);

    componente.alPulsarMapa({ lngLat: { lat: 11.55, lng: -72.91 } });
    fixture.detectChanges();

    expect(componente.avisoDeDistancia()).toBe(0);
  });

  /** Un municipio sin centroide no puede dar distancia: no se inventa ninguna. */
  it('calla la distancia cuando el municipio no tiene centroide', () => {
    const componente = montar([ubicacionNueva('3')]);

    componente.alPulsarMapa({ lngLat: { lat: 11.5448, lng: -72.9072 } });
    fixture.detectChanges();

    expect(componente.avisoDeDistancia()).toBe(0);
  });

  it('cuenta cuántos lugares están situados', () => {
    const componente = montar([
      { ...ubicacionNueva('1'), latitud: 11.5448, longitud: -72.9072 },
      ubicacionNueva('2'),
    ]);

    expect(componente.situados()).toBe(1);
  });

  it('no toca nada cuando el proyecto ya no se edita', () => {
    const componente = montar([ubicacionNueva('1')]);
    fixture.componentRef.setInput('bloqueado', true);
    fixture.detectChanges();

    componente.alPulsarMapa({ lngLat: { lat: 11.5448, lng: -72.9072 } });
    componente.agregar('2');
    componente.quitarLugar(0);

    expect(emitido).toHaveLength(0);
  });
});
