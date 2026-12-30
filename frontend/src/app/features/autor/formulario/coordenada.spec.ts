import {
  DISTANCIA_QUE_EXTRAÑA_KM,
  conUbicacion,
  dentroDeColombia,
  distanciaEnKm,
  leerCoordenada,
  leerParPegado,
  puntoDe,
  redondear,
  ubicacionNueva,
} from './coordenada';

/** Riohacha, La Guajira. El caso real que destapó que faltaba este paso. */
const RIOHACHA = { latitud: 11.5448, longitud: -72.9072 };

describe('lectura de una coordenada escrita a mano', () => {
  it('acepta el punto decimal', () => {
    expect(leerCoordenada('11.5448')).toBe(11.5448);
  });

  /** El teclado de aquí escribe coma; rechazarlo sería castigar el idioma. */
  it('acepta la coma decimal', () => {
    expect(leerCoordenada('11,5448')).toBe(11.5448);
  });

  it('acepta el signo y los espacios de sobra', () => {
    expect(leerCoordenada('  -72,9072 ')).toBe(-72.9072);
  });

  it('devuelve nada cuando no hay número', () => {
    expect(leerCoordenada('')).toBeNull();
    expect(leerCoordenada('norte')).toBeNull();
    expect(leerCoordenada('11.5.44')).toBeNull();
  });

  /**
   * Nada de `parseFloat`: se comería la cola y `11abc` valdría 11. Un número a
   * medias aceptado en silencio pone el proyecto en otro sitio.
   */
  it('no se queda con el trozo numérico de una cadena rara', () => {
    expect(leerCoordenada('11abc')).toBeNull();
  });
});

describe('par pegado de un tirón', () => {
  it('lee lo que se copia de Google Maps', () => {
    expect(leerParPegado('11.5448, -72.9072')).toEqual(RIOHACHA);
  });

  it('lee el par con coma decimal separado por punto y coma', () => {
    expect(leerParPegado('11,5448; -72,9072')).toEqual(RIOHACHA);
  });

  it('lee el par separado solo por espacios', () => {
    expect(leerParPegado('11.5448 -72.9072')).toEqual(RIOHACHA);
  });

  /** Con tres números no se puede saber cuál es la latitud: no se adivina. */
  it('rechaza lo que no sean exactamente dos números', () => {
    expect(leerParPegado('11.5448')).toBeNull();
    expect(leerParPegado('11.5448, -72.9072, 30')).toBeNull();
    expect(leerParPegado('Riohacha, La Guajira')).toBeNull();
  });
});

describe('punto creíble', () => {
  it('acepta un punto continental', () => {
    expect(dentroDeColombia(RIOHACHA.latitud, RIOHACHA.longitud)).toBe(true);
  });

  it('acepta San Andrés y Providencia', () => {
    expect(dentroDeColombia(12.5847, -81.7006)).toBe(true);
    expect(dentroDeColombia(13.3487, -81.3736)).toBe(true);
  });

  it('acepta Leticia, en el extremo sur', () => {
    expect(dentroDeColombia(-4.2153, -69.9406)).toBe(true);
  });

  /**
   * El error clásico. Al invertir el par, la latitud pasa a valer −72,9, que no
   * existe en ningún punto de Colombia: por eso la caja lo caza sola.
   */
  it('caza la latitud y la longitud cambiadas de sitio', () => {
    expect(dentroDeColombia(RIOHACHA.longitud, RIOHACHA.latitud)).toBe(false);
  });

  it('rechaza un punto de otro continente', () => {
    expect(dentroDeColombia(40.4168, -3.7038)).toBe(false);
  });
});

describe('distancia al centroide', () => {
  it('da cero sobre el mismo punto', () => {
    expect(distanciaEnKm(RIOHACHA, RIOHACHA)).toBe(0);
  });

  /** Riohacha–Maicao son unos 68 km por el aire. */
  it('mide una separación real del territorio', () => {
    const maicao = { latitud: 11.3778, longitud: -72.2394 };
    const kilometros = distanciaEnKm(RIOHACHA, maicao);

    expect(kilometros).toBeGreaterThan(60);
    expect(kilometros).toBeLessThan(80);
    expect(kilometros).toBeGreaterThan(DISTANCIA_QUE_EXTRAÑA_KM);
  });
});

describe('precisión guardada', () => {
  it('recorta a los seis decimales que admite la base', () => {
    expect(redondear(11.54481234567)).toBe(11.544812);
  });
});

describe('lista de ubicaciones', () => {
  const lista = [ubicacionNueva('1'), ubicacionNueva('2')];

  it('nace sin punto', () => {
    expect(puntoDe(lista[0])).toBeNull();
  });

  it('sitúa una sola y devuelve una lista nueva', () => {
    const nueva = conUbicacion(lista, 1, RIOHACHA);

    expect(nueva).not.toBe(lista);
    expect(puntoDe(nueva[1])).toEqual(RIOHACHA);
    expect(puntoDe(nueva[0])).toBeNull();
    expect(lista[1].latitud).toBeNull();
  });

  it('conserva el resto de los datos del lugar que cambia', () => {
    const conNombre = conUbicacion(lista, 0, { centroPoblado: 'Camarones' });
    const situada = conUbicacion(conNombre, 0, RIOHACHA);

    expect(situada[0].centroPoblado).toBe('Camarones');
    expect(situada[0].municipioId).toBe('1');
  });
});
