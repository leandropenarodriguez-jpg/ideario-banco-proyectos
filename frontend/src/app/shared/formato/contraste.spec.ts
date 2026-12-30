import {
  MINIMO_AA,
  contrasteDeLaTinta,
  luminanciaRelativa,
  razonDeContraste,
  tintaSobre,
} from './contraste';

/**
 * Los diecisiete colores oficiales, tal como los siembra
 * `V15__declaracion_y_validacion_de_ods.sql` y los sirve `GET /api/v1/ods`.
 * Se copian aquí para poder afirmar con número que la guía cumple la AA sobre
 * todos ellos; si el catálogo cambiara, esta lista es lo que hay que revisar.
 */
const COLORES_OFICIALES: readonly (readonly [number, string])[] = [
  [1, '#E5243B'],
  [2, '#DDA63A'],
  [3, '#4C9F38'],
  [4, '#C5192D'],
  [5, '#FF3A21'],
  [6, '#26BDE2'],
  [7, '#FCC30B'],
  [8, '#A21942'],
  [9, '#FD6925'],
  [10, '#DD1367'],
  [11, '#FD9D24'],
  [12, '#BF8B2E'],
  [13, '#3F7E44'],
  [14, '#0A97D9'],
  [15, '#56C02B'],
  [16, '#00689D'],
  [17, '#19486A'],
];

describe('Contraste', () => {
  it('mide los extremos como manda la fórmula', () => {
    expect(luminanciaRelativa('#000000')).toBe(0);
    expect(luminanciaRelativa('#ffffff')).toBeCloseTo(1, 5);
    expect(razonDeContraste('#000000', '#ffffff')).toBeCloseTo(21, 2);
  });

  it('no revienta con un color que no es un color', () => {
    // El color llega del servidor. Si un día llegara torcido, la guía tiene que
    // seguir en pie: peor que un color feo es una pantalla en blanco.
    expect(() => tintaSobre('rojo')).not.toThrow();
    expect(razonDeContraste('#zzz', '#ffffff')).toBeGreaterThan(1);
  });

  it('los diecisiete colores oficiales alcanzan la AA con la tinta elegida', () => {
    for (const [numero, color] of COLORES_OFICIALES) {
      const contraste = contrasteDeLaTinta(color);
      expect(
        contraste,
        `El ODS ${numero} (${color}) se queda en ${contraste.toFixed(2)}:1`,
      ).toBeGreaterThanOrEqual(MINIMO_AA);
    }
  });

  it('elige tinta oscura en los claros y papel en los oscuros', () => {
    // El amarillo del ODS 7 con letra blanca es ilegible; el azul del 17 con
    // letra oscura, también. No es una preferencia: son 1,8:1 y 1,9:1.
    expect(tintaSobre('#FCC30B')).toBe('#0d1b2e');
    expect(tintaSobre('#19486A')).toBe('#ffffff');
  });

  it('corrige a la fórmula de brillo que ya circula por el proyecto', () => {
    // La YIQ (299/587/114 contra 155) elige blanco sobre estos cuatro, y blanco
    // sobre ellos no llega al 4,5:1. Es el motivo por el que esta utilidad
    // existe en vez de copiar la que había.
    for (const color of ['#4C9F38', '#FF3A21', '#FD6925', '#56C02B']) {
      expect(razonDeContraste(color, '#ffffff')).toBeLessThan(MINIMO_AA);
      expect(tintaSobre(color)).toBe('#0d1b2e');
      expect(contrasteDeLaTinta(color)).toBeGreaterThanOrEqual(MINIMO_AA);
    }
  });
});
