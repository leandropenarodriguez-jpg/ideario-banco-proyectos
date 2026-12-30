import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { Recorte, SIN_RECORTE } from '../../shared/filtros/recorte-en-url';
import { TOPE_DE_VISTAS, VistasGuardadas } from './vistas-guardadas';

const LLAVE = 'ideario.analisis.vistas.v1';

const RECORTE: Recorte = {
  ...SIN_RECORTE,
  estados: ['enviado'],
  categoriaId: '4',
  zona: ['1', '12'],
};

function servicio(): VistasGuardadas {
  // Se construye después de sembrar el almacenamiento: el servicio lee al
  // instanciarse, que es justo lo que hay que probar al recargar la pantalla.
  return TestBed.runInInjectionContext(() => new VistasGuardadas());
}

describe('vistas guardadas del tablero', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
  });

  it('una vista guardada restituye exactamente el mismo recorte', () => {
    const vistas = servicio();

    expect(vistas.guardar('Salud del Magdalena', RECORTE)).toBe(true);

    expect(vistas.vistas()[0].recorte).toEqual(RECORTE);
  });

  it('sobrevive a recargar la pantalla', () => {
    servicio().guardar('Los lunes', RECORTE);

    const otraSesion = servicio();

    expect(otraSesion.vistas()).toHaveLength(1);
    expect(otraSesion.vistas()[0].recorte).toEqual(RECORTE);
  });

  /** Dos vistas con el mismo nombre y recortes distintos no se vuelven a usar. */
  it('guardar con un nombre que ya existe reemplaza, no duplica', () => {
    const vistas = servicio();
    vistas.guardar('Los lunes', RECORTE);

    vistas.guardar('Los lunes', { ...SIN_RECORTE, ano: 2025 });

    expect(vistas.vistas()).toHaveLength(1);
    expect(vistas.vistas()[0].recorte.ano).toBe(2025);
  });

  it('el espacio en blanco no cuenta como nombre', () => {
    const vistas = servicio();

    expect(vistas.guardar('   ', RECORTE)).toBe(false);
    expect(vistas.vistas()).toHaveLength(0);
  });

  it('recorta los espacios del nombre, para que «Lunes » no sea otra vista', () => {
    const vistas = servicio();
    vistas.guardar('Lunes ', RECORTE);

    expect(vistas.existe('Lunes')).toBe(true);
    expect(vistas.guardar(' Lunes', { ...SIN_RECORTE, ano: 2024 })).toBe(true);
    expect(vistas.vistas()).toHaveLength(1);
  });

  it('al llegar al tope no admite una nueva, pero sí reemplazar', () => {
    const vistas = servicio();
    for (let numero = 1; numero <= TOPE_DE_VISTAS; numero++) {
      vistas.guardar(`Vista ${numero}`, RECORTE);
    }

    expect(vistas.hayHueco()).toBe(false);
    expect(vistas.guardar('Una más', RECORTE)).toBe(false);
    expect(vistas.guardar('Vista 1', { ...SIN_RECORTE, ano: 2020 })).toBe(true);
    expect(vistas.vistas()).toHaveLength(TOPE_DE_VISTAS);
  });

  it('borrar quita solo la que se pidió', () => {
    const vistas = servicio();
    vistas.guardar('Una', RECORTE);
    vistas.guardar('Otra', RECORTE);

    vistas.borrar('Una');

    expect(vistas.vistas().map((vista) => vista.nombre)).toEqual(['Otra']);
  });

  describe('lo que hay guardado no se cree sin comprobarlo', () => {
    it('un texto que no es JSON no rompe la pantalla', () => {
      localStorage.setItem(LLAVE, 'esto no es json');

      expect(servicio().vistas()).toEqual([]);
    });

    it('descarta las entradas sin nombre o sin recorte', () => {
      localStorage.setItem(
        LLAVE,
        JSON.stringify([{ nombre: '', recorte: {} }, { nombre: 'Buena', recorte: RECORTE }, 7]),
      );

      const leidas = servicio().vistas();

      expect(leidas).toHaveLength(1);
      expect(leidas[0].nombre).toBe('Buena');
    });

    /**
     * Una vista escrita por una versión anterior puede no tener todos los ejes.
     * Sin completarlos, la primera lectura de `.length` revienta en un `computed`
     * que nadie relaciona con haber guardado una vista hace un mes.
     */
    it('completa los ejes que falten en un recorte antiguo', () => {
      localStorage.setItem(
        LLAVE,
        JSON.stringify([{ nombre: 'Antigua', recorte: { categoriaId: '3' } }]),
      );

      const recorte = servicio().vistas()[0].recorte;

      expect(recorte.estados).toEqual([]);
      expect(recorte.zona).toEqual([]);
      expect(recorte.entidad).toEqual([]);
      expect(recorte.proyectos).toEqual([]);
      expect(recorte.categoriaId).toBe('3');
    });
  });
});
