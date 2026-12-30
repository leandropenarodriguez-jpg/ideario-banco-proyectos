import { TestBed } from '@angular/core/testing';

import { ResultadoDelAnalisis } from '../../../core/models/modelos';
import { EdicionDelAnalisis } from './edicion-del-analisis';

/**
 * Las reglas de la corrección humana.
 *
 * <p>Aquí se comprueba lo que separa una corrección de una invención: los
 * hallazgos llevan la cita que los hace rastreables, así que se pueden quitar
 * pero no escribir. Si esto se rompe, lo que se guarda deja de ser auditable y
 * nadie se entera hasta que un autor pregunta de dónde salió una afirmación.
 */
describe('EdicionDelAnalisis', () => {
  const rubrica: ResultadoDelAnalisis = {
    versionDelPrompt: 'rubrica-v1',
    modelo: 'modelo-x',
    dimensiones: [
      {
        dimension: 'RIGOR',
        estado: 'VALORADA',
        valoracion: 'La metodología es parcial',
        hallazgos: [
          {
            observacion: 'No dice cómo muestrea',
            origen: { tipo: 'CAMPO_DE_FICHA', referencia: 'metodologia' },
          },
          {
            observacion: 'El tamaño de muestra no aparece',
            origen: { tipo: 'BLOQUE_DE_TEXTO', referencia: '3' },
          },
        ],
        recomendaciones: ['Detallar el muestreo'],
        confianza: 'MEDIA',
      },
    ],
  };

  function montar(): EdicionDelAnalisis {
    const fixture = TestBed.createComponent(EdicionDelAnalisis);
    fixture.componentRef.setInput('rubrica', rubrica);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  function emitido(componente: EdicionDelAnalisis): ResultadoDelAnalisis {
    let capturado: ResultadoDelAnalisis | null = null;
    componente.guardar.subscribe((r) => (capturado = r));
    (componente as unknown as { enviar(): void }).enviar();
    return capturado as unknown as ResultadoDelAnalisis;
  }

  function filas(componente: EdicionDelAnalisis) {
    return (componente as unknown as { filas: { controls: never[] } }).filas;
  }

  it('conserva los hallazgos que no se tocan, con su cita', () => {
    const resultado = emitido(montar());

    expect(resultado.dimensiones[0].hallazgos).toHaveLength(2);
    expect(resultado.dimensiones[0].hallazgos[0].origen.referencia).toBe('metodologia');
    expect(resultado.dimensiones[0].hallazgos[1].origen.tipo).toBe('BLOQUE_DE_TEXTO');
  });

  it('quitar un hallazgo lo saca del resultado', () => {
    // Retirar dice «esta evidencia no se sostiene», que es una corrección.
    // Escribirlo obligaría a inventar su origen, y por eso no se puede.
    const componente = montar();
    (
      componente as unknown as { quitarHallazgo(d: string, i: number): void }
    ).quitarHallazgo('RIGOR', 0);

    const resultado = emitido(componente);

    expect(resultado.dimensiones[0].hallazgos).toHaveLength(1);
    expect(resultado.dimensiones[0].hallazgos[0].observacion).toBe(
      'El tamaño de muestra no aparece',
    );
  });

  it('marcar una dimension como ausente le borra la valoracion y la evidencia', () => {
    // Si no, quedaría un texto contradiciendo su propio estado, y hallazgos
    // sosteniendo una valoración que ya nadie hace.
    const componente = montar();
    const fila = filas(componente).controls[0] as unknown as {
      controls: { estado: { setValue(v: string): void } };
    };
    fila.controls.estado.setValue('AUSENTE');

    const resultado = emitido(componente);

    expect(resultado.dimensiones[0].estado).toBe('AUSENTE');
    expect(resultado.dimensiones[0].valoracion).toBe('');
    expect(resultado.dimensiones[0].hallazgos).toHaveLength(0);
  });

  it('las recomendaciones se parten por lineas y se limpian las vacias', () => {
    const componente = montar();
    const fila = filas(componente).controls[0] as unknown as {
      controls: { recomendaciones: { setValue(v: string): void } };
    };
    fila.controls.recomendaciones.setValue('  Detallar el muestreo \n\n Citar la fuente  \n  ');

    const resultado = emitido(componente);

    expect(resultado.dimensiones[0].recomendaciones).toEqual([
      'Detallar el muestreo',
      'Citar la fuente',
    ]);
  });

  it('no deja guardar una dimension valorada sin texto', () => {
    // Una valoración vacía no es una valoración: es un hueco con estado de
    // valorada, que es peor que decir que falta material.
    const componente = montar();
    const fila = filas(componente).controls[0] as unknown as {
      controls: { valoracion: { setValue(v: string): void } };
    };
    fila.controls.valoracion.setValue('   ');

    let emitidos = 0;
    componente.guardar.subscribe(() => emitidos++);
    (componente as unknown as { enviar(): void }).enviar();

    expect(emitidos).toBe(0);
  });

  it('conserva el modelo y la version del prompt del original', () => {
    // La corrección es humana, pero sigue siendo la corrección de lo que dijo
    // un modelo concreto con un prompt concreto. Perder eso hace incomparables
    // dos análisis del mismo proyecto.
    const resultado = emitido(montar());

    expect(resultado.modelo).toBe('modelo-x');
    expect(resultado.versionDelPrompt).toBe('rubrica-v1');
  });
});
