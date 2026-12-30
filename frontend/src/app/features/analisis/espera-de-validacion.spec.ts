import { ProyectoDeCatalogo } from '../../core/models/modelos';
import { repartoDeEspera } from './espera-de-validacion';

const AHORA = new Date('2026-08-17T12:00:00Z');

const proyecto = (recibidoEl: string, id = recibidoEl): ProyectoDeCatalogo =>
  ({
    id,
    codigo: `PRY-${id}`,
    titulo: 'Proyecto',
    estado: 'enviado',
    creadoEl: '2026-01-01T00:00:00Z',
    recibidoEl,
  }) as ProyectoDeCatalogo;

describe('Reparto de la espera de validación', () => {
  it('cada proyecto cae en el tramo de su compromiso', () => {
    const reparto = repartoDeEspera(
      [
        proyecto('2026-08-17T06:00:00Z', 'a'), // 6 h
        proyecto('2026-08-16T06:00:00Z', 'b'), // 30 h
        proyecto('2026-08-12T12:00:00Z', 'c'), // 5 días
        proyecto('2026-07-01T12:00:00Z', 'd'), // 47 días
      ],
      4,
      AHORA,
    );

    expect(reparto.tramos.map((tramo) => tramo.proyectos)).toEqual([1, 1, 1, 1]);
    expect(reparto.esperaMasLarga).toBe(47);
  });

  it('las fronteras son las de los compromisos, no números redondos', () => {
    // 24 h es el compromiso premium y 72 h el plus: justo en la frontera, el
    // proyecto ya está fuera del de ese plan.
    const justo24 = repartoDeEspera([proyecto('2026-08-16T12:00:00Z')], 1, AHORA);
    expect(justo24.tramos[0].proyectos).toBe(0);
    expect(justo24.tramos[1].proyectos).toBe(1);
  });

  it('dice sobre cuántos está calculado cuando el servidor tiene más', () => {
    // Un histograma que no dice de cuántos habla es una forma elegante de
    // mentir: el servidor devuelve como mucho cien.
    const reparto = repartoDeEspera([proyecto('2026-08-17T11:00:00Z')], 250, AHORA);

    expect(reparto.total).toBe(250);
    expect(reparto.medidos).toBe(1);
  });

  it('un proyecto sin fecha de recepción no cuenta como recién llegado', () => {
    // Contarlo en el primer tramo adornaría la cola justo donde duele.
    const reparto = repartoDeEspera([proyecto('no es una fecha')], 1, AHORA);

    expect(reparto.tramos.every((tramo) => tramo.proyectos === 0)).toBe(true);
    expect(reparto.medidos).toBe(1);
  });

  it('sin nadie esperando, los cuatro tramos existen y valen cero', () => {
    // La gráfica necesita sus filas para poder decir «no hay nada»; si el
    // reparto viniera vacío, el estado vacío no sabría de qué habla.
    const reparto = repartoDeEspera([], 0, AHORA);

    expect(reparto.tramos).toHaveLength(4);
    expect(reparto.esperaMasLarga).toBe(0);
  });

  it('cada tramo trae su color de la rampa secuencial, en orden', () => {
    const reparto = repartoDeEspera([], 0, AHORA);

    expect(reparto.tramos.map((tramo) => tramo.color)).toEqual([
      'var(--dato-densidad-3)',
      'var(--dato-densidad-4)',
      'var(--dato-densidad-5)',
      'var(--dato-densidad-6)',
    ]);
  });
});
