import { describe, expect, it } from 'vitest';

import { EstadoProyecto, ProyectoDeCatalogo } from '../../core/models/modelos';
import { resumenDeFilas } from './resumen-de-filas';

const AHORA = new Date('2026-08-17T10:00:00Z');

let contador = 0;

function fila(
  estado: EstadoProyecto,
  recibidoEl: string,
  categoria: string | null = 'Educación',
  creadoEl = recibidoEl,
): ProyectoDeCatalogo {
  contador++;
  return {
    id: String(contador),
    codigo: `PRY-${contador}`,
    titulo: `Proyecto ${contador}`,
    estado,
    categoria,
    creadoEl,
    recibidoEl,
  };
}

const CLAVES = new Map([
  ['Educación', 'educacion'],
  ['Medio Ambiente', 'ambiente'],
]);

describe('el panel recalculado sobre el recorte', () => {
  it('los ocho estados salen siempre y en orden de flujo, aunque valgan cero', () => {
    const panel = resumenDeFilas([fila('aprobado', '2026-08-01T00:00:00Z')], 1, CLAVES, AHORA);

    expect(panel.porEstado.map((conteo) => conteo.clave)).toEqual([
      'borrador',
      'enviado',
      'en_revision',
      'devuelto',
      'aprobado',
      'publicado',
      'rechazado',
      'archivado',
    ]);
    expect(panel.porEstado.find((conteo) => conteo.clave === 'borrador')?.valor).toBe(0);
  });

  /**
   * El total lo dice el servidor; el reparto se mide sobre lo que vino. Es lo
   * que permite decir en pantalla «sobre cuántos» en vez de dar por hecho que
   * son todos.
   */
  it('separa el total exacto de sobre cuántos está medido', () => {
    const filas = [fila('enviado', '2026-08-01T00:00:00Z'), fila('enviado', '2026-08-02T00:00:00Z')];

    expect(resumenDeFilas(filas, 2, CLAVES, AHORA).completo).toBe(true);

    const recortado = resumenDeFilas(filas, 412, CLAVES, AHORA);
    expect(recortado.total).toBe(412);
    expect(recortado.medidos).toBe(2);
    expect(recortado.completo).toBe(false);
  });

  it('el indicador de totales usa la cifra exacta y no la medida', () => {
    const panel = resumenDeFilas([fila('enviado', '2026-08-01T00:00:00Z')], 412, CLAVES, AHORA);

    expect(panel.indicadores[0].valor).toBe(412);
  });

  it('pendientes suma enviados y en revisión; aprobados suma publicados', () => {
    const filas = [
      fila('enviado', '2026-08-01T00:00:00Z'),
      fila('en_revision', '2026-08-02T00:00:00Z'),
      fila('aprobado', '2026-08-03T00:00:00Z'),
      fila('publicado', '2026-08-04T00:00:00Z'),
      fila('rechazado', '2026-08-05T00:00:00Z'),
    ];

    const panel = resumenDeFilas(filas, 5, CLAVES, AHORA);

    expect(panel.indicadores[1].valor).toBe(2);
    expect(panel.indicadores[1].nota).toBe('1 enviados · 1 en revisión');
    expect(panel.indicadores[2].valor).toBe(2);
  });

  /**
   * El servidor devuelve `recibidoEl` como «primer envío, y si no lo hay, fecha
   * de creación». Contando todas las filas, cada borrador sería un envío que
   * nunca ocurrió.
   */
  it('no cuenta los borradores como envíos', () => {
    const filas = [
      fila('borrador', '2026-08-01T00:00:00Z'),
      fila('borrador', '2026-08-02T00:00:00Z'),
      fila('enviado', '2026-08-03T00:00:00Z'),
    ];

    const serie = resumenDeFilas(filas, 3, CLAVES, AHORA).enviosPorMes;

    expect(serie.at(-1)).toEqual({ mes: 'ago', valor: 1 });
  });

  it('la serie tiene doce meses y termina en el mes en curso', () => {
    const serie = resumenDeFilas([], 0, CLAVES, AHORA).enviosPorMes;

    expect(serie).toHaveLength(12);
    expect(serie.at(-1)?.mes).toBe('ago');
    expect(serie[0].mes).toBe('sep');
    expect(serie.every((punto) => punto.valor === 0)).toBe(true);
  });

  it('lo de fuera de la ventana de doce meses no entra en ningún mes', () => {
    const filas = [fila('enviado', '2023-01-05T00:00:00Z')];

    const serie = resumenDeFilas(filas, 1, CLAVES, AHORA).enviosPorMes;

    expect(serie.reduce((suma, punto) => suma + punto.valor, 0)).toBe(0);
  });

  describe('por categoría', () => {
    it('conserva la clave del resumen, que es la que da el color', () => {
      const filas = [
        fila('aprobado', '2026-08-01T00:00:00Z', 'Medio Ambiente'),
        fila('aprobado', '2026-08-02T00:00:00Z', 'Educación'),
        fila('aprobado', '2026-08-03T00:00:00Z', 'Educación'),
      ];

      const reparto = resumenDeFilas(filas, 3, CLAVES, AHORA).porCategoria;

      expect(reparto[0]).toEqual({ clave: 'educacion', etiqueta: 'Educación', valor: 2 });
      expect(reparto[1]).toEqual({ clave: 'ambiente', etiqueta: 'Medio Ambiente', valor: 1 });
    });

    /** Un proyecto a medio llenar es justo el que hay que poder encontrar. */
    it('no descarta las filas sin categoría', () => {
      const filas = [
        fila('borrador', '2026-08-01T00:00:00Z', null),
        fila('aprobado', '2026-08-02T00:00:00Z', 'Educación'),
      ];

      const reparto = resumenDeFilas(filas, 2, CLAVES, AHORA).porCategoria;

      expect(reparto.reduce((suma, conteo) => suma + conteo.valor, 0)).toBe(2);
      expect(reparto.some((conteo) => conteo.etiqueta === 'Sin categoría')).toBe(true);
    });
  });

  it('los recientes salen por fecha de recepción y no por el orden que llegó', () => {
    const filas = [
      fila('aprobado', '2026-05-01T00:00:00Z'),
      fila('aprobado', '2026-08-10T00:00:00Z'),
      fila('aprobado', '2026-07-01T00:00:00Z'),
    ];

    const recientes = resumenDeFilas(filas, 3, CLAVES, AHORA).recientes;

    expect(recientes.map((proyecto) => proyecto.recibidoEl)).toEqual([
      '2026-08-10T00:00:00Z',
      '2026-07-01T00:00:00Z',
      '2026-05-01T00:00:00Z',
    ]);
  });

  it('nunca enseña más recientes de las que caben en el panel', () => {
    const filas = Array.from({ length: 9 }, (_, indice) =>
      fila('aprobado', `2026-08-0${indice + 1}T00:00:00Z`),
    );

    expect(resumenDeFilas(filas, 9, CLAVES, AHORA).recientes).toHaveLength(4);
  });
});
