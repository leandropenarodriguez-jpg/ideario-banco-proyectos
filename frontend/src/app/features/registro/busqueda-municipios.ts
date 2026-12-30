import type { MunicipioCatalogo } from '../../core/models/modelos';

/**
 * Filtra el catálogo completo por nombre sin exigir que se escriban las tildes.
 * La densidad se resuelve en la altura del visor, no recortando resultados.
 */
export function buscarMunicipios(
  municipios: MunicipioCatalogo[],
  consulta: string,
): MunicipioCatalogo[] {
  const termino = normalizar(consulta.trim());
  return termino
    ? municipios.filter((municipio) => normalizar(municipio.nombre).includes(termino))
    : municipios;
}

function normalizar(valor: string): string {
  return valor
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase('es');
}
