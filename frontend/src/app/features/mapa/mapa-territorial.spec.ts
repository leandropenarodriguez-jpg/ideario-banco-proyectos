import { Signal, WritableSignal, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { NEVER, of } from 'rxjs';

import { SesionService } from '../../core/auth/sesion.service';
import { MapaService } from '../../core/data/mapa.service';
import { OdsService } from '../../core/data/ods.service';
import {
  ConfiguracionMapa,
  DetalleProyectoMapa,
  FiltroTerritorial,
  ProyectoEnMapa,
  RegionTerritorial,
} from '../../core/models/modelos';
import { TramoDeEstado } from './capas-mapa';
import { MapaTerritorial } from './mapa-territorial';

const PAGINA_VACIA = {
  content: [],
  page: { size: 100, number: 0, totalElements: 0, totalPages: 0 },
};

type MapaBajoPrueba = {
  abrirDepartamento(departamentoId: string): void;
  abrirDetalle(codigo: string): void;
  alternarEnLaSeleccion(codigo: string): void;
  alSeleccionarPuntoConVarios(evento: {
    features?: Array<{
      properties?: Record<string, unknown>;
      geometry?: { type: string; coordinates: number[] };
    }>;
  }): void;
  clavesDeGruposElegidos: Signal<readonly string[]>;
  rotuloDeLaSeleccion: Signal<string>;
  fichaExpandida: WritableSignal<'proyecto' | 'departamento'>;
  proyectoPlegado: Signal<boolean>;
  departamentoPlegado: Signal<boolean>;
  expandirFicha(cual: 'proyecto' | 'departamento'): void;
  alSalirConEscape(): void;
  activarDeLaBandeja(codigo: string): void;
  quitarDeLaSeleccion(codigo: string): void;
  alSeleccionarProyecto(evento: {
    features?: Array<{ properties?: Record<string, unknown> }>;
    originalEvent: { ctrlKey: boolean; metaKey: boolean };
  }): void;
  seleccionados: Signal<readonly { codigo: string; titulo: string }[]>;
  codigosSeleccionados: Signal<readonly string[]>;
  comparando: Signal<boolean>;
  anchoPanel: WritableSignal<number | null>;
  anchoImantado: Signal<boolean>;
  anchoActualDelPanel: Signal<number>;
  plantillaDeColumnas: Signal<string | null>;
  pantallaCompleta: WritableSignal<boolean>;
  alTeclearEnElAsaDeAncho(evento: KeyboardEvent): void;
  devolverAnchoDelPanel(): void;
  cerrarFicha(): void;
  cerrarDepartamento(): void;
  filtro: WritableSignal<FiltroTerritorial>;
  departamentoAbierto: WritableSignal<RegionTerritorial | null>;
  proyectos: WritableSignal<ProyectoEnMapa[]>;
  codigoDetalle: WritableSignal<string | null>;
  proyectoElegido: Signal<ProyectoEnMapa | null>;
  geojsonProyectosDetalle: Signal<any>;
  desgloseDelDepartamento: Signal<TramoDeEstado[]>;
  desgloseParcial: Signal<boolean>;
  vistaEstrecha: WritableSignal<boolean>;
  leyendaOdsVisible: WritableSignal<boolean>;
  leyendaOdsExpandida: WritableSignal<boolean>;
  leyendaTerritorialVisible: WritableSignal<boolean>;
  leyendaTerritorialExpandida: WritableSignal<boolean>;
  configuracion: WritableSignal<ConfiguracionMapa | null>;
  calorActivo: WritableSignal<boolean>;
  modoDelMapa: WritableSignal<'liso' | 'calor' | 'departamental'>;
  alternarLeyendaOds(): void;
  alternarLeyendaTerritorial(): void;
  ocultarLeyendaOds(): void;
  alternarVisibilidadOds(): void;
  alIniciarCargaMapa(evento: { target: unknown }): void;
  reintentarMapaBase(): void;
  alCambiarFuenteMapa(evento: {
    sourceId: string;
    isSourceLoaded: boolean;
    sourceDataType?: string;
  }): void;
};

describe('MapaTerritorial', () => {
  const matchMediaOriginal = globalThis.matchMedia;

  afterEach(() => {
    Object.defineProperty(globalThis, 'matchMedia', {
      configurable: true,
      writable: true,
      value: matchMediaOriginal,
    });
  });

  it('entra automáticamente en la lectura de mapa de calor', () => {
    const { fixture, componente } = crearComponente(false);

    expect(componente.modoDelMapa()).toBe('calor');
    expect(componente.calorActivo()).toBe(true);

    fixture.destroy();
  });

  it('deja las dos leyendas a mano pero plegadas para no tapar el territorio', () => {
    const { fixture, componente } = crearComponente(false);

    // Desplegada, la leyenda ODS ocupa media superficie del mapa, que desde el
    // drill-down es el control principal: se pulsa el departamento para entrar.
    expect(componente.leyendaOdsVisible()).toBe(true);
    expect(componente.leyendaOdsExpandida()).toBe(false);
    expect(componente.leyendaTerritorialVisible()).toBe(true);
    expect(componente.leyendaTerritorialExpandida()).toBe(false);

    componente.alternarLeyendaOds();
    expect(componente.leyendaOdsExpandida()).toBe(true);

    fixture.destroy();
  });

  it('en móvil inicia plegado y solo permite una leyenda abierta', () => {
    const { fixture, componente } = crearComponente(true);

    expect(componente.vistaEstrecha()).toBe(true);
    expect(componente.leyendaOdsExpandida()).toBe(false);
    expect(componente.leyendaTerritorialExpandida()).toBe(false);

    componente.alternarLeyendaTerritorial();
    expect(componente.leyendaTerritorialExpandida()).toBe(true);
    componente.alternarLeyendaOds();
    expect(componente.leyendaOdsExpandida()).toBe(true);
    expect(componente.leyendaTerritorialExpandida()).toBe(false);

    fixture.destroy();
  });

  it('recupera desde configuración una leyenda ODS retirada', () => {
    const { fixture, componente } = crearComponente(false);

    componente.ocultarLeyendaOds();
    expect(componente.leyendaOdsVisible()).toBe(false);
    componente.alternarVisibilidadOds();
    expect(componente.leyendaOdsVisible()).toBe(true);
    expect(componente.leyendaOdsExpandida()).toBe(true);

    fixture.destroy();
  });

  it('conserva la instancia temprana para reintentar antes de mapLoad', () => {
    const { fixture, componente } = crearComponente(false);
    componente.configuracion.set({
      styleUrl: 'https://tiles.example/style',
      attribution: 'Cartografía de prueba',
    });
    let estiloReintentado = '';
    const mapaTemprano = {
      on: () => mapaTemprano,
      off: () => mapaTemprano,
      setStyle: (url: string) => {
        estiloReintentado = url;
        return mapaTemprano;
      },
    };

    componente.alIniciarCargaMapa({ target: mapaTemprano });
    componente.reintentarMapaBase();

    expect(estiloReintentado).toBe('https://tiles.example/style');
    fixture.destroy();
  });

  it('abre sin marcadores y solo pide proyectos al entrar en un departamento', async () => {
    const { fixture, componente, recortes } = crearComponenteConTerritorio();
    await Promise.resolve();

    expect(recortes).toEqual([]);
    expect(componente.proyectos()).toEqual([]);

    componente.abrirDepartamento('6');
    await Promise.resolve();

    expect(recortes).toEqual([{ departamentoId: '6' }]);
    expect(componente.filtro()).toEqual({ departamentoId: '6' });
    expect(componente.departamentoAbierto()?.nombre).toBe('Bolívar');
    expect(componente.proyectos()).toHaveLength(2);

    fixture.destroy();
  });

  it('convierte el departamento abierto en filtro global y lo retira al salir', async () => {
    const { fixture, componente } = crearComponenteConTerritorio();
    await Promise.resolve();

    componente.abrirDepartamento('6');
    await Promise.resolve();
    expect(componente.filtro().departamentoId).toBe('6');

    componente.cerrarDepartamento();
    expect(componente.filtro().departamentoId).toBeUndefined();
    expect(componente.departamentoAbierto()).toBeNull();

    fixture.destroy();
  });

  it('apila la ficha del proyecto sin llevarse por delante la del departamento', async () => {
    const { fixture, componente } = crearComponenteConTerritorio();
    // El territorio llega por promesa: sin este turno no hay departamentos
    // donde entrar todavía.
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.abrirDetalle('PRY-0002');
    await Promise.resolve();

    expect(componente.codigoDetalle()).toBe('PRY-0002');
    expect(componente.departamentoAbierto()?.id).toBe('6');
    expect(componente.proyectos()).toHaveLength(2);
    // La marca del mapa y la fila resaltada de la lista salen del mismo dato.
    expect(componente.proyectoElegido()?.codigo).toBe('PRY-0002');

    componente.cerrarFicha();
    expect(componente.codigoDetalle()).toBeNull();
    expect(componente.departamentoAbierto()?.id).toBe('6');
    expect(componente.proyectos()).toHaveLength(2);

    fixture.destroy();
  });

  /**
   * El clic SUMA, no sustituye: la selección es una cesta. Antes cada clic se
   * llevaba por delante lo anterior, así que comparar dos zonas del departamento
   * era imposible sin ir memorizando.
   */
  it('el clic acumula, y vuelto a pulsar resta', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(3);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    const pin = (codigo: string) => ({
      features: [{ properties: { codigo, clave: '10.400000:-75.500000' } }],
      originalEvent: { ctrlKey: false, metaKey: false },
    });

    componente.alSeleccionarProyecto(pin('PRY-0001'));
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toEqual(['PRY-0001']);

    componente.alSeleccionarProyecto(pin('PRY-0002'));
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toEqual(['PRY-0001', 'PRY-0002']);
    expect(componente.codigoDetalle()).toBe('PRY-0002');

    componente.alSeleccionarProyecto(pin('PRY-0003'));
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toHaveLength(3);

    // Y el mismo gesto lo saca.
    componente.alSeleccionarProyecto(pin('PRY-0002'));
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toEqual(['PRY-0001', 'PRY-0003']);

    fixture.destroy();
  });

  /**
   * Control sobre uno que ya está lo saca: alternar con el mismo gesto es lo que
   * permite deshacer sin ir a buscar la equis del bloque.
   */
  it('Control sobre un proyecto ya elegido lo saca de la comparación', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(3);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.abrirDetalle('PRY-0001');
    componente.alternarEnLaSeleccion('PRY-0002');
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toEqual(['PRY-0001', 'PRY-0002']);

    componente.alternarEnLaSeleccion('PRY-0002');
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toEqual(['PRY-0001']);
    // Y como el que salió era el abierto, se abre el que queda: dejar el panel
    // en blanco con la bandeja llena sería un estado que nadie pidió.
    expect(componente.codigoDetalle()).toBe('PRY-0001');

    fixture.destroy();
  });

  /**
   * El pin que agrupa varios proyectos en la misma coordenada no trae código.
   * Pedir la ficha de la cadena vacía es una petición que no puede salir bien.
   */
  it('no abre nada cuando el pin no trae código', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.alSeleccionarProyecto({
      features: [{ properties: { codigo: '' } }],
      originalEvent: { ctrlKey: false, metaKey: false },
    });
    await Promise.resolve();

    expect(componente.codigoDetalle()).toBeNull();
    expect(componente.codigosSeleccionados()).toEqual([]);

    fixture.destroy();
  });

  /**
   * Hubo un tope de seis y se quitó al fundir la selección con lo que hay bajo una
   * gota: un punto con nueve proyectos son nueve, y negarlos con un aviso sería
   * negar un hecho. La tira se desplaza y su indicador se adapta.
   */
  it('no hay tope de proyectos elegidos', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(8);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.abrirDetalle('PRY-0001');
    for (const codigo of ['PRY-0002', 'PRY-0003', 'PRY-0004', 'PRY-0005', 'PRY-0006', 'PRY-0007']) {
      componente.alternarEnLaSeleccion(codigo);
    }
    await Promise.resolve();

    expect(componente.codigosSeleccionados()).toHaveLength(7);

    fixture.destroy();
  });

  it('la equis de la cabecera cierra la comparación entera', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(3);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.abrirDetalle('PRY-0001');
    componente.alternarEnLaSeleccion('PRY-0002');
    await Promise.resolve();
    expect(componente.comparando()).toBe(true);

    componente.cerrarFicha();

    expect(componente.codigosSeleccionados()).toEqual([]);
    expect(componente.codigoDetalle()).toBeNull();
    // La ficha del departamento no se va con ella.
    expect(componente.departamentoAbierto()?.id).toBe('6');

    fixture.destroy();
  });

  it('quitar el último proyecto cierra la ficha', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.abrirDetalle('PRY-0001');
    await Promise.resolve();
    componente.quitarDeLaSeleccion('PRY-0001');

    expect(componente.codigoDetalle()).toBeNull();
    expect(componente.codigosSeleccionados()).toEqual([]);

    fixture.destroy();
  });

  /**
   * El ancho en línea solo se escribe en pantalla completa: la tarjeta tiene
   * reglas de rejilla para la vista estrecha —donde el panel va debajo del mapa—
   * y un estilo en línea les ganaría siempre, dejando un panel de 420 px en un
   * teléfono.
   */
  it('el ancho a medida solo manda en pantalla completa', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();

    componente.anchoPanel.set(520);
    expect(componente.plantillaDeColumnas()).toBeNull();

    componente.pantallaCompleta.set(true);
    expect(componente.plantillaDeColumnas()).toBe('minmax(0, 1fr) 520px');

    componente.vistaEstrecha.set(true);
    expect(componente.plantillaDeColumnas()).toBeNull();

    fixture.destroy();
  });

  /**
   * El imán: dentro de la franja de catorce píxeles el ancho se queda CLAVADO en
   * la medida de siempre, así que volver a lo normal no exige puntería.
   */
  it('el asa se maneja con el teclado y se imanta al ancho de siempre', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.pantallaCompleta.set(true);
    const pulsar = (key: string) =>
      componente.alTeclearEnElAsaDeAncho(new KeyboardEvent('keydown', { key }));

    // Un paso hacia la derecha estrecha, y 404 está fuera de la franja del imán.
    pulsar('ArrowRight');
    expect(componente.anchoActualDelPanel()).toBe(404);
    expect(componente.anchoImantado()).toBe(false);

    // Seis más y se topa con el mínimo: por debajo de 320 el panel seguiría
    // existiendo, pero ya no serviría para lo que se abre.
    for (let i = 0; i < 6; i += 1) {
      pulsar('ArrowRight');
    }
    expect(componente.anchoActualDelPanel()).toBe(320);

    // Y de vuelta: 320 + 96 = 416, que cae dentro del imán y se convierte en 420.
    for (let i = 0; i < 6; i += 1) {
      pulsar('ArrowLeft');
    }
    expect(componente.anchoActualDelPanel()).toBe(420);
    expect(componente.anchoImantado()).toBe(true);

    fixture.destroy();
  });

  /** El mapa no puede bajar de la mitad de la ventana, y eso se mide. */
  it('no deja al mapa con menos de media ventana', async () => {
    const anchoOriginal = globalThis.innerWidth;
    Object.defineProperty(globalThis, 'innerWidth', { configurable: true, value: 900 });
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.pantallaCompleta.set(true);

    for (let i = 0; i < 20; i += 1) {
      componente.alTeclearEnElAsaDeAncho(new KeyboardEvent('keydown', { key: 'ArrowLeft' }));
    }
    expect(componente.anchoActualDelPanel()).toBe(450);

    // Inicio devuelve la medida de siempre, que es lo que hace el doble clic.
    componente.alTeclearEnElAsaDeAncho(new KeyboardEvent('keydown', { key: 'Home' }));
    expect(componente.anchoPanel()).toBeNull();
    expect(componente.anchoActualDelPanel()).toBe(420);

    Object.defineProperty(globalThis, 'innerWidth', { configurable: true, value: anchoOriginal });
    fixture.destroy();
  });

  /**
   * El 87 % de los proyectos no declaró punto propio y hereda el centro de su
   * municipio, así que nueve de Valledupar caen en la misma coordenada y se
   * dibujan como una sola gota. Pulsarla no hacía NADA: la gota juntada no lleva
   * código. Un elemento que se ve, se puede pulsar y no responde se lee como una
   * aplicación rota.
   */
  it('la gota que junta varios proyectos abre su lista y el primero', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(3);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.alSeleccionarPuntoConVarios({
      features: [
        {
          // La geometría llega DESVIADA a propósito: es lo que hace MapLibre al
          // teselar la fuente, y fue lo que rompió esto la primera vez. La clave
          // es lo único que se mira.
          properties: { codigo: '', clave: '10.400000:-75.500000' },
          geometry: { type: 'Point', coordinates: [-75.500003, 10.400008] },
        },
      ],
    });
    await Promise.resolve();

    // Los tres entran en LA MISMA tira que la comparación: pulsar una gota es
    // elegir lo que hay debajo. Antes tenían una tira propia y había dos tiras
    // idénticas en la misma columna haciendo lo mismo.
    expect(componente.codigosSeleccionados()).toHaveLength(3);
    expect(componente.rotuloDeLaSeleccion()).toContain('Cartagena');
    // Y se abre el primero: tres fichas cerradas obligan a un clic más para ver
    // cualquier cosa.
    expect(componente.codigoDetalle()).toBe('PRY-0001');

    fixture.destroy();
  });

  /**
   * Las dos capas comparten fuente. Sin la salida temprana, pulsar una gota de un
   * solo proyecto abriría además una lista de un elemento.
   */
  it('y la gota de uno solo no abre ninguna lista', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.alSeleccionarPuntoConVarios({
      features: [
        {
          properties: { codigo: 'PRY-0001', clave: '10.400000:-75.500000' },
          geometry: { type: 'Point', coordinates: [-75.5, 10.4] },
        },
      ],
    });
    await Promise.resolve();

    expect(componente.codigosSeleccionados()).toEqual([]);

    fixture.destroy();
  });

  /**
   * Medido en la vista normal: el panel da 496 px, la ficha del proyecto pide 500
   * y la del departamento 293. Repartiendose el alto, la del departamento
   * ensenaba 64 px de 293 y sus ODS no se veian nunca. En vez de dos fichas a
   * medias, una entera.
   */
  it('en la vista normal solo una ficha queda desplegada', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    // Sin proyecto abierto no hay nada que elegir: el departamento tiene la
    // columna entera.
    expect(componente.departamentoPlegado()).toBe(false);

    componente.abrirDetalle('PRY-0001');
    await Promise.resolve();
    expect(componente.departamentoPlegado()).toBe(true);
    expect(componente.proyectoPlegado()).toBe(false);

    // Y se cambia de una a otra, nunca las dos a la vez.
    componente.expandirFicha('departamento');
    expect(componente.departamentoPlegado()).toBe(false);
    expect(componente.proyectoPlegado()).toBe(true);

    fixture.destroy();
  });

  it('en pantalla completa no se pliega ninguna, porque ahi si hay sitio', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();
    componente.abrirDetalle('PRY-0001');
    await Promise.resolve();

    componente.pantallaCompleta.set(true);

    expect(componente.departamentoPlegado()).toBe(false);
    expect(componente.proyectoPlegado()).toBe(false);

    fixture.destroy();
  });

  it('abrir otro proyecto vuelve a desplegar su ficha', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(2);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();
    componente.abrirDetalle('PRY-0001');
    componente.expandirFicha('departamento');
    expect(componente.proyectoPlegado()).toBe(true);

    componente.abrirDetalle('PRY-0002');
    await Promise.resolve();

    // Lo que se acaba de pedir se ve entero.
    expect(componente.proyectoPlegado()).toBe(false);
    expect(componente.departamentoPlegado()).toBe(true);

    fixture.destroy();
  });

  /**
   * El mismo gesto para ir y para volver. Sin esto, deshacer una seleccion
   * obligaba a buscar la equis del panel.
   */
  it('volver a pulsar la gota abierta la cierra', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(3);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    const gota = (codigo: string) => ({
      features: [
        {
          properties: { codigo, clave: '10.400000:-75.500000' },
          geometry: { type: 'Point', coordinates: [-75.5, 10.4] },
        },
      ],
      originalEvent: { ctrlKey: false, metaKey: false },
    });

    componente.alSeleccionarProyecto(gota('PRY-0001'));
    await Promise.resolve();
    expect(componente.codigoDetalle()).toBe('PRY-0001');

    componente.alSeleccionarProyecto(gota('PRY-0001'));
    await Promise.resolve();
    expect(componente.codigoDetalle()).toBeNull();
    expect(componente.codigosSeleccionados()).toEqual([]);
    // Y el departamento sigue donde estaba: se deshizo la seleccion, no el viaje.
    expect(componente.departamentoAbierto()?.id).toBe('6');

    fixture.destroy();
  });

  it('y volver a pulsar la gota con varios cierra su lista y la ficha', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(3);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    const juntada = {
      features: [
        {
          properties: { codigo: '', clave: '10.400000:-75.500000' },
          geometry: { type: 'Point', coordinates: [-75.5, 10.4] },
        },
      ],
    };

    componente.alSeleccionarPuntoConVarios(juntada);
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toHaveLength(3);
    expect(componente.clavesDeGruposElegidos()).toEqual(['10.400000:-75.500000']);

    componente.alSeleccionarPuntoConVarios(juntada);
    await Promise.resolve();

    expect(componente.codigosSeleccionados()).toEqual([]);
    expect(componente.codigoDetalle()).toBeNull();
    expect(componente.departamentoAbierto()?.id).toBe('6');

    fixture.destroy();
  });

  /**
   * Sin esto, quitar uno de los nueve dejaría el rótulo diciendo «9 proyectos en
   * este punto» encima de ocho, y volver a pulsar la gota no los recuperaría
   * —creería que ya están—.
   */
  it('tocar la selección a mano deja de ser «los de ese punto»', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(3);
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    componente.alSeleccionarPuntoConVarios({
      features: [
        {
          properties: { codigo: '', clave: '10.400000:-75.500000' },
          geometry: { type: 'Point', coordinates: [-75.5, 10.4] },
        },
      ],
    });
    await Promise.resolve();
    expect(componente.rotuloDeLaSeleccion()).toContain('en este punto');

    componente.quitarDeLaSeleccion('PRY-0003');
    await Promise.resolve();

    expect(componente.clavesDeGruposElegidos()).toEqual([]);
    expect(componente.rotuloDeLaSeleccion()).toBe('');
    expect(componente.codigosSeleccionados()).toHaveLength(2);

    fixture.destroy();
  });

  /**
   * EL BUG REPORTADO: una ubicación con un solo proyecto y una con varios tienen
   * que poder estar elegidas A LA VEZ, cada una con su marca en el mapa. Antes no
   * podían: la gota juntada solo se veía elegida mientras `claveDelPunto` —una
   * bandera de un solo hueco— siguiera apuntando a ella, y CUALQUIER otro clic la
   * borraba. Se sustituyó por un cálculo sobre los datos: no hay bandera que
   * perder.
   */
  it('una gota de un solo proyecto y una gota con varios se eligen a la vez', async () => {
    // PRY-0001 y PRY-0002 comparten la coordenada de siempre —el grupo—;
    // PRY-0003 se saca a otra, para que sea el suelto.
    const { fixture, componente } = crearComponenteConTerritorio(3, {
      2: { latitud: 3.1, longitud: -76.5, nombre: 'Cali' },
    });
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    // Primero el grupo: dos de los tres proyectos comparten coordenada.
    componente.alSeleccionarPuntoConVarios({
      features: [
        {
          properties: { codigo: '', clave: '10.400000:-75.500000' },
          geometry: { type: 'Point', coordinates: [-75.5, 10.4] },
        },
      ],
    });
    await Promise.resolve();
    expect(componente.clavesDeGruposElegidos()).toEqual(['10.400000:-75.500000']);

    // Y AHORA un proyecto suelto, de otra coordenada. El grupo no puede perder su
    // marca por esto: sigue entero en la selección.
    componente.alSeleccionarProyecto({
      features: [{ properties: { codigo: 'PRY-0003' } }],
      originalEvent: { ctrlKey: false, metaKey: false },
    });
    await Promise.resolve();

    expect(componente.codigosSeleccionados()).toHaveLength(3);
    expect(componente.clavesDeGruposElegidos()).toEqual(['10.400000:-75.500000']);
    // Y como ya no es SOLO el grupo, el rótulo deja de nombrar el punto: sería
    // mentira decir «en este punto» con un proyecto de otro sitio en la tira.
    expect(componente.rotuloDeLaSeleccion()).toBe('');

    // El orden inverso también: primero el suelto, luego el grupo. Se parte de
    // limpio para no arrastrar la selección del bloque anterior.
    componente.cerrarFicha();
    await Promise.resolve();
    expect(componente.codigosSeleccionados()).toEqual([]);

    componente.alSeleccionarProyecto({
      features: [{ properties: { codigo: 'PRY-0003' } }],
      originalEvent: { ctrlKey: false, metaKey: false },
    });
    await Promise.resolve();
    componente.alSeleccionarPuntoConVarios({
      features: [
        {
          properties: { codigo: '', clave: '10.400000:-75.500000' },
          geometry: { type: 'Point', coordinates: [-75.5, 10.4] },
        },
      ],
    });
    await Promise.resolve();

    expect(componente.codigosSeleccionados()).toHaveLength(3);
    expect(componente.clavesDeGruposElegidos()).toEqual(['10.400000:-75.500000']);

    fixture.destroy();
  });

  it('reparte por estado los proyectos del departamento abierto', async () => {
    const { fixture, componente } = crearComponenteConTerritorio();
    // El territorio llega por promesa: sin este turno no hay departamentos
    // donde entrar todavía.
    await Promise.resolve();
    componente.abrirDepartamento('6');
    await Promise.resolve();

    expect(componente.desgloseDelDepartamento()).toEqual([
      { estado: 'enviado', proyectos: 1, porcentaje: 50 },
      { estado: 'publicado', proyectos: 1, porcentaje: 50 },
    ]);
    expect(componente.desgloseParcial()).toBe(false);

    fixture.destroy();
  });

  /**
   * Los siete proyectos del ejemplo están en Cartagena, así que **constan en la
   * misma coordenada**: el mapa no tiene forma de situarlos por separado. Sale
   * una gota que dice siete, con la punta en Cartagena, y no siete gotas
   * repartidas alrededor de un punto donde no hay ninguno.
   */
  it('reúne en una gota los proyectos que constan en la misma coordenada', async () => {
    const { fixture, componente } = crearComponenteConTerritorio(7);
    await Promise.resolve();

    componente.abrirDepartamento('6');
    await Promise.resolve();

    const geojson = componente.geojsonProyectosDetalle();
    expect(geojson.features).toHaveLength(1);

    const [gota] = geojson.features;
    expect(gota.properties?.['proyectos']).toBe(7);
    expect(gota.geometry.coordinates).toEqual([-75.5, 10.4]);
    // Con siete detrás, ninguno es «el» de esa posición: la gota no abre ficha.
    expect(gota.properties?.['codigo']).toBe('');

    fixture.destroy();
  });

  it('enruta al profesor hacia revisión docente al abrir un proyecto privado de un estudiante y conserva el shell en publicados', () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              data: {
                fichaPrivada: 'autor',
                basePublica: '/autor/repositorio',
                rutaRepositorio: '/autor/repositorio',
              },
              queryParamMap: convertToParamMap({}),
            },
          },
        },
        {
          provide: SesionService,
          useValue: {
            usuario: signal({
              id: '10',
              nombre: 'Marta Villalba',
              correo: 'marta.villalba@unimagdalena.edu.co',
              rol: 'profesor',
              nivelSuperior: false,
            }),
          },
        },
        {
          provide: MapaService,
          useValue: {
            configuracion: () => NEVER,
            municipios: () => NEVER,
            departamentos: () => NEVER,
            proyectos: () => NEVER,
            indicadores: () => NEVER,
            limites: () => NEVER,
            detalle: () => NEVER,
            filtros: () => of(PAGINA_VACIA),
          },
        },
        { provide: OdsService, useValue: { catalogo: () => Promise.resolve([]) } },
      ],
    });
    const fixture = TestBed.createComponent(MapaTerritorial);
    const componente = fixture.componentInstance as unknown as {
      rutaDeFicha(p: Partial<DetalleProyectoMapa>): readonly unknown[] | null;
      etiquetaDeFicha(p: Partial<DetalleProyectoMapa>): string;
    };

    expect(
      componente.rutaDeFicha({ id: '44', codigo: 'PRY-EST-1', estado: 'enviado', autorId: '2' }),
    ).toEqual(['/autor/validacion', '44']);
    expect(
      componente.etiquetaDeFicha({ id: '44', codigo: 'PRY-EST-1', estado: 'enviado', autorId: '2' }),
    ).toBe('Revisar proyecto del estudiante');

    expect(
      componente.rutaDeFicha({ id: '55', codigo: 'PRY-PROF-1', estado: 'borrador', autorId: '10' }),
    ).toEqual(['/autor/proyectos', '55', 'editar']);

    expect(
      componente.rutaDeFicha({ id: '66', codigo: 'PRY-PUB-1', estado: 'publicado', autorId: '2' }),
    ).toEqual(['/autor/repositorio', 'PRY-PUB-1']);

    fixture.destroy();
  });

  it('activa cartografía simplificada cuando fallan las teselas externas sin bloquear el mapa', () => {
    const { fixture, componente } = crearComponente(false);
    const interno = componente as unknown as {
      alErrorMapa(evento: { target?: unknown }): void;
      usandoCartografiaRespaldo(): boolean;
      estadoBaseMapa(): string;
    };
    let estiloAplicado: unknown = null;
    const mapaFalso = {
      on: () => mapaFalso,
      off: () => mapaFalso,
      setStyle: (estilo: unknown) => {
        estiloAplicado = estilo;
        return mapaFalso;
      },
    };

    interno.alErrorMapa({ target: mapaFalso });

    expect(interno.usandoCartografiaRespaldo()).toBe(true);
    expect(interno.estadoBaseMapa()).toBe('datos');
    expect(estiloAplicado).toMatchObject({ version: 8 });
    fixture.destroy();
  });

  it('abre directamente la ficha del proyecto cuando llega ?codigo= en la URL', async () => {
    const codigosPedidos: string[] = [];
    TestBed.configureTestingModule({
      providers: [
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              data: { publico: true },
              queryParamMap: convertToParamMap({ codigo: 'PRY-2026-0001' }),
            },
          },
        },
        {
          provide: MapaService,
          useValue: {
            configuracion: () => NEVER,
            municipios: () => NEVER,
            departamentos: () => NEVER,
            proyectos: () => NEVER,
            indicadores: () => NEVER,
            limites: () => NEVER,
            detalle: (codigo: string) => {
              codigosPedidos.push(codigo);
              return of({ codigo, titulo: 'Proyecto Ciénaga', estado: 'publicado' });
            },
            filtros: () => of(PAGINA_VACIA),
          },
        },
        { provide: OdsService, useValue: { catalogo: () => Promise.resolve([]) } },
      ],
    });
    const fixture = TestBed.createComponent(MapaTerritorial);
    await Promise.resolve();

    expect(codigosPedidos).toEqual(['PRY-2026-0001']);
    fixture.destroy();
  });

  /** Un departamento con dos proyectos, para seguir el recorrido completo. */
  /**
   * `ubicaciones` sobrescribe la coordenada de un índice concreto —por ejemplo
   * `{ 2: { latitud: 3.1, longitud: -76.5 } }` saca al tercer proyecto de la
   * coordenada compartida—. Sin ella, todos caen en el mismo punto, que es lo
   * que necesita la mayoría de las pruebas de esta suite.
   */
  function crearComponenteConTerritorio(
    cantidadProyectos = 2,
    ubicaciones?: Record<number, { latitud: number; longitud: number; nombre?: string }>,
  ) {
    const recortes: Array<{ departamentoId?: string | null; municipioId?: string | null }> = [];
    const proyecto = (codigo: string, estado: string, indice: number) => {
      const propia = ubicaciones?.[indice];
      return {
        id: codigo,
        codigo,
        titulo: `Proyecto ${codigo}`,
        estado,
        categoria: null,
        municipio: {
          id: propia ? `m-${indice}` : '1',
          nombre: propia?.nombre ?? 'Cartagena',
          latitud: propia?.latitud ?? 10.4,
          longitud: propia?.longitud ?? -75.5,
        },
        departamento: 'Bolívar',
        resumen: null,
        autor: null,
        tipo: null,
        ano: null,
      };
    };

    const proyectosFalsos = Array.from({ length: cantidadProyectos }, (_, i) =>
      proyecto(`PRY-000${i + 1}`, i % 2 === 0 ? 'publicado' : 'enviado', i),
    );

    const { fixture, componente } = crearComponente(false, {
      limites: () =>
        of({
          pais: { id: 'pais', nombre: 'Colombia', codigoDane: null, poligonos: [] },
          departamentos: [
            {
              id: '6',
              nombre: 'Bolívar',
              codigoDane: '13',
              poligonos: [
                [
                  [
                    [-75.6, 8.3],
                    [-73.9, 8.3],
                    [-73.9, 10.9],
                    [-75.6, 8.3],
                  ],
                ],
              ],
            },
          ],
        }),
      proyectos: (recorte: { departamentoId?: string | null }) => {
        if (recorte.departamentoId) {
          recortes.push(recorte);
        }
        return of({
          content: proyectosFalsos,
          page: { size: 500, number: 0, totalElements: cantidadProyectos, totalPages: 1 },
        });
      },
      detalle: (codigo: string) => of({ codigo, titulo: `Proyecto ${codigo}` }),
    });
    return { fixture, componente, recortes };
  }

  function crearComponente(esEstrecha: boolean, servicio: Record<string, unknown> = {}) {
    Object.defineProperty(globalThis, 'matchMedia', {
      configurable: true,
      writable: true,
      value: () =>
        ({
          matches: esEstrecha,
          media: '(max-width: 700px)',
          onchange: null,
          addEventListener: () => undefined,
          removeEventListener: () => undefined,
          addListener: () => undefined,
          removeListener: () => undefined,
          dispatchEvent: () => true,
        }) satisfies MediaQueryList,
    });
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivatedRoute, useValue: { snapshot: { data: {} } } },
        {
          provide: MapaService,
          useValue: {
            configuracion: () => NEVER,
            municipios: () => NEVER,
            departamentos: () => NEVER,
            proyectos: () => NEVER,
            indicadores: () => NEVER,
            limites: () => NEVER,
            detalle: () => NEVER,
            filtros: () => of(PAGINA_VACIA),
            ...servicio,
          },
        },
        {
          provide: OdsService,
          useValue: {
            catalogo: () =>
              Promise.resolve(
                Array.from({ length: 17 }, (_, indice) => ({
                  numero: indice + 1,
                  nombre: `Objetivo ${indice + 1}`,
                  color: '#1063F0',
                })),
              ),
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(MapaTerritorial);
    const componente = fixture.componentInstance as unknown as MapaBajoPrueba;
    return { fixture, componente };
  }
});
