import { luminanciaRelativa, razonDeContraste } from '../../shared/formato/contraste';
import {
  COLOR_DEL_ESTADO,
  ORDEN_DE_ESTADOS,
  RAMPA_SECUENCIAL,
  SERIES_CATEGORICAS,
  colorDeEstado,
  colorDeSerie,
} from './paleta-de-datos';

describe('Paletas del análisis', () => {
  describe('categórica', () => {
    it('el color sigue a la entidad, no a su puesto', () => {
      // Si el color siguiera al orden, quitar una serie con un filtro repintaría
      // a las demás y el lector creería estar viendo otra cosa.
      expect(colorDeSerie(0)?.hex).toBe('#1063f0');
      expect(colorDeSerie(3)?.hex).toBe('#0e9384');
    });

    it('no se cicla: la séptima serie no existe', () => {
      // Un color generado para la novena serie es un color que nadie validó.
      expect(SERIES_CATEGORICAS).toHaveLength(6);
      expect(colorDeSerie(6)).toBeNull();
    });

    it('rojo y verde nunca caen contiguos', () => {
      // Es el par que primero se confunde, y el orden está elegido para
      // separarlo. En esta paleta el verde no entra: el puesto lo ocupa teal.
      const hexes = SERIES_CATEGORICAS.map((color) => color.hex);
      expect(hexes).not.toContain('#12b76a');
      expect(hexes.indexOf('#f04438')).toBeGreaterThan(-1);
    });

    it('todos los colores son de los tonos que ya existen en el sistema', () => {
      for (const color of SERIES_CATEGORICAS) {
        expect(color.token).toMatch(/^var\(--[a-z]+-\d{3}\)$/);
      }
    });
  });

  describe('secuencial', () => {
    it('va de claro a oscuro sin excepción', () => {
      // El orden ES el dato: si un paso rompiera la monotonía, la rampa dejaría
      // de leerse sin leyenda.
      const luminancias = RAMPA_SECUENCIAL.map((color) => luminanciaRelativa(color.hex));
      for (let paso = 1; paso < luminancias.length; paso += 1) {
        expect(luminancias[paso]).toBeLessThan(luminancias[paso - 1]);
      }
    });

    it('el extremo claro se sigue viendo sobre el papel', () => {
      // Por debajo de 2:1 una barra clara no es clara, es una barra ausente.
      // Por eso la rampa empieza en el paso 3 y no en el 1.
      expect(razonDeContraste(RAMPA_SECUENCIAL[0].hex, '#ffffff')).toBeGreaterThanOrEqual(2);
    });
  });

  describe('estados', () => {
    it('los ocho estados del flujo tienen color', () => {
      for (const estado of ORDEN_DE_ESTADOS) {
        expect(COLOR_DEL_ESTADO[estado], `falta el color de ${estado}`).toBeDefined();
      }
    });

    it('un estado desconocido no rompe la gráfica', () => {
      expect(colorDeEstado('inventado').token).toBe('var(--ink-300)');
    });

    it('aprobado y publicado no se distinguen entre sí, y por eso van etiquetados', () => {
      // Medido con el validador de `dataviz`: ΔE 10,0 en visión normal, por
      // debajo del suelo de 15. Aquí se comprueba la otra mitad de lo mismo, que
      // sí es calculable con lo nuestro: entre ellos no llegan al 3:1 que exige
      // WCAG 1.4.11 para dos marcas contiguas, así que como pareja no se pueden
      // separar ni por tono ni por luminosidad. Son válidos como punto de estado
      // y no como dos barras vecinas: la gráfica nunca distingue por color.
      const contrasteEntreEllos = razonDeContraste(
        COLOR_DEL_ESTADO['aprobado'].hex,
        COLOR_DEL_ESTADO['publicado'].hex,
      );

      expect(contrasteEntreEllos).toBeLessThan(3);
    });
  });
});
