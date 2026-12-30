import { convertToParamMap } from '@angular/router';
import { describe, expect, it } from 'vitest';

import {
  Recorte,
  SIN_RECORTE,
  comoFiltroDeCatalogo,
  comoParametros,
  cuantosRecortes,
  desdeParametros,
  estaRecortado,
} from './recorte-en-url';

const LLENO: Recorte = {
  estados: ['enviado', 'aprobado'],
  categoriaId: '4',
  zona: ['1', '12', '305'],
  entidad: ['7', '9'],
  ano: 2025,
  creadoDesde: 'mes',
  texto: 'agua',
  tipoId: '2',
  ods: [3, 4],
  proyectos: ['11', '12'],
};

describe('recorte en la URL', () => {
  it('sobrevive a la ida y la vuelta sin perder ningún eje', () => {
    const devuelto = desdeParametros(convertToParamMap(comoParametros(LLENO)));

    expect(devuelto).toEqual(LLENO);
  });

  it('un recorte vacío no escribe ningún valor', () => {
    const parametros = comoParametros(SIN_RECORTE);

    expect(Object.values(parametros).every((valor) => valor === null)).toBe(true);
    expect(estaRecortado(SIN_RECORTE)).toBe(false);
  });

  /**
   * La clave tiene que salir con `null` y no ausente: estas pantallas navegan
   * con `queryParamsHandling: 'merge'`, y un parámetro que no viene se queda
   * como estaba. Omitirlo dejaría el filtro puesto en la URL después de
   * quitarlo, y al recargar volvería.
   */
  it('quitar un eje lo borra de la URL en vez de omitirlo', () => {
    const parametros = comoParametros({ ...LLENO, categoriaId: null, estados: [] });

    expect(parametros).toHaveProperty('categoria', null);
    expect(parametros).toHaveProperty('estados', null);
  });

  it('cuenta un recorte por eje puesto, para el rótulo de limpiar', () => {
    expect(cuantosRecortes(SIN_RECORTE)).toBe(0);
    expect(cuantosRecortes({ ...SIN_RECORTE, estados: ['enviado', 'aprobado'] })).toBe(1);
    // Diez desde que tipo y ODS recortan de verdad. El número sale de contar los
    // ejes de LLENO, así que si mañana entra otro y este conteo no cambia, es que
    // el eje nuevo no se está contando en «Limpiar N».
    expect(cuantosRecortes(LLENO)).toBe(10);
  });

  it('descarta lo que no entiende en vez de romperse', () => {
    const devuelto = desdeParametros(
      convertToParamMap({
        estados: 'enviado,inventado',
        ano: 'dos mil',
        categoria: '',
        creadoDesde: 'el martes',
      }),
    );

    expect(devuelto.estados).toEqual(['enviado']);
    expect(devuelto.ano).toBeNull();
    expect(devuelto.categoriaId).toBeNull();
    expect(devuelto.creadoDesde).toBeNull();
  });

  /**
   * El rango y no el instante: guardar la marca calculada haría que una vista
   * guardada el lunes siguiera preguntando por el lunes, y que un enlace
   * compartido devolviera la ventana del día en que se copió.
   */
  it('guarda el rango en palabras y calcula el instante al pedir', () => {
    expect(comoParametros(LLENO)['creadoDesde']).toBe('mes');

    const filtro = comoFiltroDeCatalogo(LLENO);
    const hace30Dias = new Date();
    hace30Dias.setDate(hace30Dias.getDate() - 30);

    expect(filtro.cargadoDesde).toBeTruthy();
    expect(
      Math.abs(new Date(filtro.cargadoDesde as string).getTime() - hace30Dias.getTime()),
    ).toBeLessThan(5000);
  });

  /** «Cualquier fecha» no es un rango: es la ausencia de rango. */
  it('no acepta «siempre» como recorte', () => {
    expect(desdeParametros(convertToParamMap({ creadoDesde: 'siempre' })).creadoDesde).toBeNull();
  });

  describe('lo que se manda al servidor', () => {
    it('parte cada rama en los niveles que el catálogo sabe filtrar', () => {
      const filtro = comoFiltroDeCatalogo(LLENO);

      expect(filtro.regionId).toBe('1');
      expect(filtro.departamentoId).toBe('12');
      expect(filtro.municipioId).toBe('305');
      expect(filtro.entidadId).toBe('7');
      expect(filtro.facultadId).toBe('9');
      expect(filtro.asignaturaId).toBeNull();
      expect(filtro.grupoId).toBeNull();
    });

    /**
     * `estados: []` y `estados: undefined` no son lo mismo para el servicio: el
     * primero acabaría enviando un recorte por la lista vacía.
     */
    it('sin estados elegidos no manda el parámetro', () => {
      expect(comoFiltroDeCatalogo(SIN_RECORTE).estados).toBeUndefined();
      expect(comoFiltroDeCatalogo(LLENO).estados).toEqual(['enviado', 'aprobado']);
    });

    /** El catálogo no sabe filtrar por una lista de identificadores. */
    it('no intenta mandar la selección de proyectos', () => {
      expect(JSON.stringify(comoFiltroDeCatalogo(LLENO))).not.toContain('proyectos');
    });
  });
});
