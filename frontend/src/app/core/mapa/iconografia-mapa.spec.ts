import { CONTEO_DE_GOTA, IconografiaMapa, IMAGEN_GOTA_TERRITORIAL } from './iconografia-mapa';

describe('IconografiaMapa', () => {
  const colores = { papel: '#ffffff', borde: '#1063f0', texto: '#0b1220' };

  it('construye el mismo pin para la escala departamental y la municipal', () => {
    const iconografia = new IconografiaMapa();
    const departamento = iconografia.capa(
      {
        id: 'departamentos',
        source: 'fuente-departamentos',
        visibility: 'visible',
        maxzoom: 6.5,
      },
      colores,
    );
    const municipio = iconografia.capa(
      {
        id: 'municipios',
        source: 'fuente-municipios',
        visibility: 'visible',
        minzoom: 6.5,
      },
      colores,
    );

    expect(departamento.layout?.['icon-image']).toBe(IMAGEN_GOTA_TERRITORIAL);
    expect(municipio.layout?.['icon-image']).toBe(IMAGEN_GOTA_TERRITORIAL);
    expect(departamento.maxzoom).toBe(municipio.minzoom);
    expect(departamento.layout?.['icon-anchor']).toBe('bottom');
  });

  /**
   * Lo que se corrigió el 15-ago: la gota agrupada escribía `point_count`
   * —cuántos municipios se juntaron— y la suelta escribía proyectos. Misma
   * forma, mismo color, dos magnitudes, y la cifra bailaba al hacer zoom sin
   * que nada fallara. Aquí queda fijado que **las dos escriben lo mismo**.
   */
  it('la gota agrupada y la suelta escriben la misma magnitud', () => {
    const iconografia = new IconografiaMapa();
    const agrupada = iconografia.capa(
      { id: 'grupos', source: 'proyectos', visibility: 'visible', filter: ['has', 'point_count'] },
      colores,
    );
    const suelta = iconografia.capa(
      {
        id: 'sueltas',
        source: 'proyectos',
        visibility: 'visible',
        filter: ['!', ['has', 'point_count']],
      },
      colores,
    );

    expect(agrupada.layout?.['text-field']).toEqual(['to-string', ['get', CONTEO_DE_GOTA]]);
    expect(suelta.layout?.['text-field']).toEqual(agrupada.layout?.['text-field']);
    // El filtro sí las separa: hacen cosas distintas al pulsarlas.
    expect(agrupada.filter).toEqual(['has', 'point_count']);
    expect(suelta.filter).toEqual(['!', ['has', 'point_count']]);
  });

  /**
   * Y la otra mitad del contrato: sin esto la capa no tendría de dónde leer la
   * suma, porque MapLibre solo agrega las propiedades que se le declaran.
   */
  it('la agrupación suma los proyectos de las gotas que junta', () => {
    const opciones = new IconografiaMapa().agrupacion({ radio: 32, zoomMaximo: 20 });

    expect(opciones.cluster).toBe(true);
    expect(opciones.clusterRadius).toBe(32);
    expect(opciones.clusterMaxZoom).toBe(20);
    expect(opciones.clusterProperties[CONTEO_DE_GOTA]).toEqual(['+', ['get', CONTEO_DE_GOTA]]);
  });

  /**
   * La punta de la gota **es** la coordenada. Ninguna capa puede desplazarla:
   * el abanico que repartía los pines coincidentes en anillos movía la punta a
   * un sitio donde no había ningún proyecto, y eso no se ve en pantalla —se lee
   * como si el proyecto estuviera ahí—.
   */
  it('ancla la gota a su coordenada y no admite desplazamiento del icono', () => {
    const capa = new IconografiaMapa().capa(
      { id: 'proyectos', source: 'proyectos', visibility: 'visible' },
      colores,
    );

    expect(capa.layout?.['icon-anchor']).toBe('bottom');
    expect(capa.layout?.['icon-offset']).toBeUndefined();
    expect(capa.layout?.['text-offset']).toEqual([0, -2.35]);
  });
});
