import { HallazgoDelAnalisis } from '../../../core/models/modelos';
import { TITULO_DIMENSION, textoDeLaCita } from './titulos-de-rubrica';

/**
 * La cita es la promesa entera del análisis por IA: sin poder rastrear una
 * afirmación hasta un campo de la ficha o un bloque del documento, el resultado
 * hay que creérselo. Estas pruebas guardan esa promesa.
 */
describe('textoDeLaCita', () => {
  const deCampo = (referencia: string): HallazgoDelAnalisis => ({
    observacion: 'Da igual',
    origen: { tipo: 'CAMPO_DE_FICHA', referencia },
  });

  it('traduce el campo de la ficha a palabras del usuario', () => {
    // «metodologia» no le dice nada a quien revisa; «Metodología» le dice dónde
    // mirar, que es para lo que sirve una cita.
    expect(textoDeLaCita(deCampo('metodologia'))).toBe('Metodología');
    expect(textoDeLaCita(deCampo('planteamientoProblema'))).toBe('Planteamiento del problema');
  });

  it('un campo desconocido se muestra tal cual y no se esconde', () => {
    // Si el backend añade un campo y aquí no está, más vale una etiqueta fea que
    // un hallazgo que parece no tener origen.
    expect(textoDeLaCita(deCampo('presupuestoDetallado'))).toBe('presupuestoDetallado');
  });

  it('un bloque de documento dice que es un bloque y cual', () => {
    expect(
      textoDeLaCita({
        observacion: 'Da igual',
        origen: { tipo: 'BLOQUE_DE_TEXTO', referencia: '7' },
      }),
    ).toBe('Documento, bloque 7');
  });

  it('las seis dimensiones tienen titulo legible', () => {
    // La rúbrica se emite siempre con las seis. Que a una le falte nombre
    // dejaría a quien revisa leyendo la clave del enum.
    const titulos = Object.values(TITULO_DIMENSION);

    expect(titulos).toHaveLength(6);
    expect(titulos.every((t) => t.length > 0 && t !== t.toUpperCase())).toBe(true);
  });
});
