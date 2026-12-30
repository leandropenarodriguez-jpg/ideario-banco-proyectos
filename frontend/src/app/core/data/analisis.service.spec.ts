import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';

import { AnalisisProyecto } from '../models/modelos';
import { AnalisisService } from './analisis.service';

/**
 * La rúbrica llega como texto JSON en una columna `jsonb`, así que el que
 * interpreta es este servicio. Lo que se comprueba aquí es que una lectura
 * imposible no tumbe la ficha del proyecto entera: mostrar «sin análisis» es
 * recuperable; reventar la pantalla de un proyecto por un JSON torcido, no.
 */
describe('AnalisisService', () => {
  let servicio: AnalisisService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });
    servicio = TestBed.inject(AnalisisService);
  });

  const analisis = (parcial: Partial<AnalisisProyecto>): AnalisisProyecto =>
    ({
      id: '1',
      proyectoId: '9',
      estado: 'completado',
      resultado: null,
      resultadoOriginal: null,
      editado: false,
      editadoPor: null,
      editadoEl: null,
      modelo: 'modelo-x',
      versionDelPrompt: 'rubrica-v1',
      unidadesEntrada: 10,
      unidadesSalida: 5,
      duracionMs: 100,
      motivoDelFallo: null,
      terminadoEl: null,
      ...parcial,
    }) as AnalisisProyecto;

  const rubrica = (valoracion: string) =>
    JSON.stringify({
      versionDelPrompt: 'rubrica-v1',
      modelo: 'modelo-x',
      dimensiones: [
        {
          dimension: 'RIGOR',
          estado: 'VALORADA',
          valoracion,
          hallazgos: [],
          recomendaciones: [],
          confianza: 'ALTA',
        },
      ],
    });

  it('sin analisis no hay rubrica', () => {
    expect(servicio.rubricaDe(null)).toBeNull();
  });

  it('un analisis sin resultado no tiene rubrica', () => {
    expect(servicio.rubricaDe(analisis({ estado: 'pendiente' }))).toBeNull();
  });

  it('interpreta la rubrica guardada', () => {
    const leida = servicio.rubricaDe(analisis({ resultado: rubrica('Todo en orden') }));

    expect(leida?.dimensiones).toHaveLength(1);
    expect(leida?.dimensiones[0].valoracion).toBe('Todo en orden');
  });

  it('un json torcido no revienta la ficha, devuelve nulo', () => {
    // Sería un fallo nuestro al guardar. Mejor decir «no hay análisis» que
    // dejar sin pantalla al proyecto entero.
    expect(servicio.rubricaDe(analisis({ resultado: '{esto no es json' }))).toBeNull();
  });

  it('el original de la maquina se lee aparte de la edicion', () => {
    // Es la razón por la que se guardan los dos: sin poder comparar, conservar
    // el original sería un dato muerto en la base.
    const editado = analisis({
      resultado: rubrica('Corregido a mano'),
      resultadoOriginal: rubrica('Lo que dijo la maquina'),
      editado: true,
    });

    expect(servicio.rubricaDe(editado)?.dimensiones[0].valoracion).toBe('Corregido a mano');
    expect(servicio.rubricaOriginalDe(editado)?.dimensiones[0].valoracion).toBe(
      'Lo que dijo la maquina',
    );
  });
});
