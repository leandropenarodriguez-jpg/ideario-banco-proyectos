import { describe, expect, it } from 'vitest';

import { anosConocidos } from './anos-conocidos';

describe('anosConocidos', () => {
  it('reúne los años de la página con los ya conocidos', () => {
    expect(anosConocidos([2024], [{ ano: 2025 }, { ano: 2023 }])).toEqual([2025, 2024, 2023]);
  });

  it('no repite un año que ya estaba', () => {
    expect(anosConocidos([2025], [{ ano: 2025 }, { ano: 2025 }])).toEqual([2025]);
  });

  /**
   * El fallo que motiva esta función: al filtrar por un año, la página solo trae
   * ese año. Si la lista saliera de ahí, el desplegable se quedaría con uno solo
   * y no habría forma de saltar a otro sin quitar el filtro.
   */
  it('conserva los años aunque la página traiga uno solo', () => {
    expect(anosConocidos([2025, 2024, 2023], [{ ano: 2024 }])).toEqual([2025, 2024, 2023]);
  });

  it('sigue conservándolos cuando la página llega vacía', () => {
    expect(anosConocidos([2025, 2024], [])).toEqual([2025, 2024]);
  });

  it('descarta los proyectos sin año, que no recortarían nada', () => {
    expect(anosConocidos([], [{ ano: null }, { ano: undefined }, { ano: 2026 }])).toEqual([2026]);
  });

  it('ordena de lo más reciente a lo más antiguo', () => {
    expect(anosConocidos([2019], [{ ano: 2026 }, { ano: 2022 }])).toEqual([2026, 2022, 2019]);
  });
});
