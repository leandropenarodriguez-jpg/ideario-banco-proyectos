import { AnoProyectoPipe } from './ano-proyecto.pipe';

describe('AnoProyectoPipe', () => {
  const pipe = new AnoProyectoPipe();

  it('presenta un año recibido como dato de dominio', () => {
    expect(pipe.transform(2026)).toBe('2026');
  });

  it('extrae el año de un identificador técnico como respaldo', () => {
    expect(pipe.transform('PRY-2026-0003')).toBe('2026');
  });

  it('no inventa un año cuando el valor no es válido', () => {
    expect(pipe.transform('PRY-SIN-ANO')).toBe('');
    expect(pipe.transform(null)).toBe('');
  });
});
