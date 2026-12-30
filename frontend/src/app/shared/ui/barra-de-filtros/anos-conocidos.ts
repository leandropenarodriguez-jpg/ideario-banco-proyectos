import { ProyectoDeCatalogo } from '../../../core/models/modelos';

/**
 * Los años que el desplegable ofrece, acumulados y **nunca reducidos**.
 *
 * <p>Salían del resultado ya filtrado y eso se muerde la cola: al elegir 2025 el
 * catálogo devuelve solo 2025, el desplegable se quedaba con un único año y no
 * había forma de saltar a 2024 sin pasar por «Todos». Con más de una página,
 * además, los años que solo existieran más allá de la primera no aparecían nunca.
 *
 * <p>La contrapartida asumida es que puede ofrecerse un año que, junto con la
 * zona elegida, no devuelva nada. Eso lo explica el estado vacío en una línea;
 * una lista que se encoge mientras la usas no se explica sola.
 *
 * <p>Descendente porque lo reciente es lo que se busca, y los proyectos sin año
 * no aportan opción: un «sin año» en la lista no recortaría nada.
 */
export function anosConocidos(
  previos: readonly number[],
  pagina: readonly Pick<ProyectoDeCatalogo, 'ano'>[],
): number[] {
  const union = new Set(previos);
  for (const proyecto of pagina) {
    if (proyecto.ano) {
      union.add(proyecto.ano);
    }
  }
  return [...union].sort((a, b) => b - a);
}
