import { RANGOS_DE_CARGA, instanteDesde } from './rango-de-carga';

describe('rango de fecha de carga', () => {
  // Un jueves por la tarde, para que «hoy» y «hace 24 horas» no coincidan.
  const ahora = new Date('2026-08-13T17:40:00');

  it('no recorta cuando se pide cualquier fecha', () => {
    expect(instanteDesde('siempre', ahora)).toBeNull();
  });

  /**
   * «Hoy» es desde la medianoche local, no desde hace veinticuatro horas. Son
   * cosas distintas y quien pulsa «Hoy» espera la primera: con la segunda, un
   * proyecto cargado ayer por la noche seguiría apareciendo.
   */
  it('ancla hoy a la medianoche local y no a hace veinticuatro horas', () => {
    const desde = new Date(instanteDesde('hoy', ahora)!);

    expect(desde.getFullYear()).toBe(2026);
    expect(desde.getMonth()).toBe(7);
    expect(desde.getDate()).toBe(13);
    expect(desde.getHours()).toBe(0);
    expect(desde.getMinutes()).toBe(0);
  });

  it('resta días naturales en los rangos cortos', () => {
    expect(new Date(instanteDesde('semana', ahora)!).getDate()).toBe(6);
    expect(new Date(instanteDesde('mes', ahora)!).getMonth()).toBe(6);
  });

  it('resta meses y años sin descuadrar el resto de la fecha', () => {
    const trimestre = new Date(instanteDesde('trimestre', ahora)!);
    const ano = new Date(instanteDesde('ano', ahora)!);

    expect(trimestre.getMonth()).toBe(4);
    expect(ano.getFullYear()).toBe(2025);
    expect(ano.getDate()).toBe(13);
  });

  /** El instante viaja en ISO, que es lo que el contrato del backend espera. */
  it('entrega un instante ISO', () => {
    expect(instanteDesde('mes', ahora)).toMatch(/^\d{4}-\d{2}-\d{2}T.*Z$/);
  });

  it('ofrece un rango sin recorte y cinco con él', () => {
    expect(RANGOS_DE_CARGA).toHaveLength(6);
    expect(RANGOS_DE_CARGA[0].clave).toBe('siempre');
  });
});
