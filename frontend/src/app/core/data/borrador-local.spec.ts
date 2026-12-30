import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { FichaEnviada } from '../models/modelos';
import { BorradorLocal } from './borrador-local';

const ficha = (titulo: string): FichaEnviada => ({
  titulo,
  categoriaId: '4',
  tipoId: '2',
  municipioId: '47',
  resumen: 'Resumen',
  planteamientoProblema: 'Problema',
  justificacion: 'Justificación',
  objetivoGeneral: 'Objetivo general',
  objetivosEspecificos: ['Objetivo específico'],
  metodologia: 'Metodología',
  impacto: 'Impacto',
  palabrasClave: ['territorio'],
  ano: 2026,
  autorizaPublicacion: true,
  ubicaciones: [],
});

describe('BorradorLocal', () => {
  const borradores = new BorradorLocal();

  beforeEach(() => localStorage.clear());
  afterEach(() => vi.restoreAllMocks());

  it('aísla una misma clave de proyecto por autor', () => {
    borradores.guardar('autor-1', '40', ficha('Proyecto de Laura'), '91', 'version-1');
    borradores.guardar('autor-2', '40', ficha('Proyecto de Mateo'), '92', 'version-2');

    expect(borradores.leer('autor-1', '40')).toMatchObject({
      ficha: { titulo: 'Proyecto de Laura' },
      grupoId: '91',
      baseActualizadoEl: 'version-1',
    });
    expect(borradores.leer('autor-2', '40')).toMatchObject({
      ficha: { titulo: 'Proyecto de Mateo' },
      grupoId: '92',
      baseActualizadoEl: 'version-2',
    });
  });

  it('elimina la clave legada sin dueño antes de leer la copia aislada', () => {
    localStorage.setItem('ideario.borrador.40', JSON.stringify({ ficha: ficha('Legado') }));
    borradores.guardar('autor-1', '40', ficha('Copia vigente'), '91', 'version-1');

    expect(borradores.leer('autor-1', '40')?.ficha.titulo).toBe('Copia vigente');
    expect(localStorage.getItem('ideario.borrador.40')).toBeNull();
  });

  it('devuelve null cuando el almacenamiento falla y no afirma que exista una copia', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('Cuota agotada', 'QuotaExceededError');
    });

    expect(borradores.guardar('autor-1', '40', ficha('Sin espacio'), '91', null)).toBeNull();

    vi.restoreAllMocks();
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('Almacenamiento bloqueado', 'SecurityError');
    });
    expect(borradores.leer('autor-1', '40')).toBeNull();
  });
});
