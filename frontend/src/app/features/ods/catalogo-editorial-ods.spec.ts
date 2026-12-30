import { CATALOGO_EDITORIAL, avisoDePrecision, fichaEditorialDe } from './catalogo-editorial-ods';

describe('Catálogo editorial de los ODS', () => {
  it('tiene ficha para los diecisiete, sin huecos', () => {
    expect(CATALOGO_EDITORIAL).toHaveLength(17);

    for (let numero = 1; numero <= 17; numero += 1) {
      const ficha = fichaEditorialDe(numero);
      expect(ficha, `falta la ficha del ODS ${numero}`).not.toBeNull();
      expect(ficha?.queBusca.length).toBeGreaterThan(40);
      expect(ficha?.enUnProyecto.length).toBeGreaterThan(40);
      expect(ficha?.ejemplo.length).toBeGreaterThan(20);
      expect(ficha?.senales.length).toBeGreaterThanOrEqual(2);
    }
  });

  it('la precisión declarada es la que dice la investigación', () => {
    // `MOTOR_DE_ANALISIS.md` §7: razonable en 3, 4, 7 y 14; notablemente baja en
    // 1, 2, 10 y 12. Si esto se desalinea, la pantalla acaba prometiendo de más
    // justo donde el motor acierta menos.
    for (const numero of [3, 4, 7, 14]) {
      expect(fichaEditorialDe(numero)?.precisionAutomatica).toBe('razonable');
    }
    for (const numero of [1, 2, 10, 12]) {
      expect(fichaEditorialDe(numero)?.precisionAutomatica).toBe('baja');
    }
  });

  it('solo avisa donde el acierto es bajo', () => {
    expect(avisoDePrecision('baja')).toContain('aciertan menos');
    expect(avisoDePrecision('razonable')).toBeNull();
    // «Sin medir» no es «bueno»: es que la investigación no lo midió. Poner un
    // aviso ahí sería inventarse un dato, y no ponerlo no promete nada.
    expect(avisoDePrecision('sin_medir')).toBeNull();
  });

  it('una ficha que no existe no revienta la guía', () => {
    expect(fichaEditorialDe(18)).toBeNull();
  });
});
