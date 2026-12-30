import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { FilaProyecto, ProyectoEnFila } from './fila-proyecto';

const BASE: ProyectoEnFila = {
  titulo: 'Monitoreo comunitario de la calidad del agua',
  territorio: 'Santa Marta, Magdalena',
  tipo: 'Investigación',
  categoria: 'Ambiental',
  resumen: 'Vigilancia participativa de la ciénaga.',
  autor: 'Laura Meza',
  ano: 2026,
};

/**
 * La fila del repositorio abierto y la de debajo del mapa eran dos copias del
 * mismo marcado. Estas pruebas fijan lo que las separaba de verdad —el estado y
 * los ODS— para que compartir el componente no borre esa diferencia.
 */
describe('fila de proyecto', () => {
  let fixture: ComponentFixture<FilaProyecto>;

  async function montar(proyecto: ProyectoEnFila) {
    await TestBed.configureTestingModule({
      imports: [FilaProyecto],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(FilaProyecto);
    fixture.componentRef.setInput('proyecto', proyecto);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('pinta territorio, etiquetas, título, resumen y autoría', async () => {
    const raiz = await montar(BASE);

    expect(raiz.textContent).toContain('Santa Marta, Magdalena');
    expect(raiz.textContent).toContain('Investigación');
    expect(raiz.textContent).toContain('Ambiental');
    expect(raiz.textContent).toContain('Monitoreo comunitario');
    expect(raiz.textContent).toContain('Laura Meza');
  });

  /**
   * En el repositorio abierto todo lo visible está publicado (RN-006): una
   * insignia que dijera siempre lo mismo es ruido.
   */
  it('no pinta el estado cuando la pantalla no lo pasa', async () => {
    const raiz = await montar(BASE);

    expect(raiz.querySelector('app-estado-badge')).toBeNull();
  });

  it('pinta el estado cuando la pantalla sí lo pasa', async () => {
    const raiz = await montar({ ...BASE, estado: 'en_revision' });

    expect(raiz.querySelector('app-estado-badge')).not.toBeNull();
    expect(raiz.textContent).toContain('En revisión');
  });

  /** Solo contribución validada, y con el color oficial de cada objetivo. */
  it('enseña los ODS con su número y deja el nombre accesible', async () => {
    const raiz = await montar({
      ...BASE,
      ods: [
        { numero: 6, nombre: 'Agua limpia y saneamiento', color: '#26BDE2' },
        { numero: 13, nombre: 'Acción por el clima', color: '#3F7E44' },
      ],
    });

    const numeros = raiz.querySelectorAll('.ods-numero');
    expect(numeros.length).toBe(2);
    expect(numeros[0].textContent).toContain('6');
    expect(numeros[0].getAttribute('title')).toContain('Agua limpia');
    expect(raiz.textContent).toContain('Acción por el clima');
  });

  it('sin ODS no deja la fila vacía en su sitio', async () => {
    const raiz = await montar(BASE);

    expect(raiz.querySelector('.fila-ods')).toBeNull();
  });

  it('es un enlace de superficie completa cuando hay ruta', async () => {
    const raiz = await montar({ ...BASE, ruta: ['/repositorio', 'PRY-2026-0001'] });

    expect(raiz.querySelector('a')?.getAttribute('href')).toContain('PRY-2026-0001');
  });

  /**
   * Desde la cara abierta, un proyecto que aún no está publicado no tiene
   * destino: enlazarlo llevaría a una pantalla que pide iniciar sesión.
   */
  it('sin ruta no se pinta como enlace', async () => {
    const raiz = await montar(BASE);

    expect(raiz.querySelector('a')).toBeNull();
  });
});
