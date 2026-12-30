import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { vi } from 'vitest';

import { CatalogosService } from '../../../core/data/catalogos.service';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { TerritorioService } from '../../../core/data/territorio.service';
import { FiltroDeCatalogo } from '../../../core/data/proyectos.service';
import { BarraDeFiltros } from './barra-de-filtros';

/** Un `ParamMap` con lo justo que lee la barra. */
function parametros(texto: string | null) {
  return { get: (clave: string) => (clave === 'texto' ? texto : null) };
}

/**
 * El buscador de la cabecera no filtra donde está: navega al catálogo con
 * `?texto=`. Estas pruebas fijan las dos mitades de esa conexión, que es la que
 * se rompe en silencio —la pantalla compila igual y el texto simplemente no
 * llega—.
 */
describe('barra de filtros · búsqueda que llega desde la cabecera', () => {
  let ruta: BehaviorSubject<ReturnType<typeof parametros>>;

  async function montar(textoInicial: string | null) {
    ruta = new BehaviorSubject(parametros(textoInicial));

    await TestBed.configureTestingModule({
      imports: [BarraDeFiltros],
      providers: [
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: { queryParamMap: parametros(textoInicial) },
            queryParamMap: ruta.asObservable(),
          },
        },
        { provide: CatalogosService, useValue: { categorias: vi.fn().mockResolvedValue([]) } },
        { provide: TerritorioService, useValue: { regiones: vi.fn().mockResolvedValue([]) } },
        {
          provide: TaxonomiaService,
          useValue: { obtenerArbol: vi.fn().mockResolvedValue({ universidades: [] }) },
        },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(BarraDeFiltros);
    const emitidos: FiltroDeCatalogo[] = [];
    fixture.componentInstance.cambiado.subscribe((recorte) => emitidos.push(recorte));
    fixture.detectChanges();
    await fixture.whenStable();
    return { fixture, emitidos };
  }

  it('llega con el texto ya escrito en el campo y en el recorte', async () => {
    const { fixture } = await montar('desalinizador');

    const campo = fixture.nativeElement.querySelector('.buscador input') as HTMLInputElement;
    expect(campo.value).toBe('desalinizador');
    expect(fixture.componentInstance.recorte().texto).toBe('desalinizador');
    expect(fixture.componentInstance.hayFiltros()).toBe(true);
  });

  /**
   * La pantalla ya lanzó su primera consulta con el mismo texto: emitir aquí
   * sería una segunda petición idéntica en cada entrada desde la cabecera.
   */
  it('no vuelve a avisar por el texto con el que ya llegó', async () => {
    const { emitidos } = await montar('desalinizador');

    expect(emitidos).toEqual([]);
  });

  /**
   * Estando ya en la pantalla, buscar otra vez desde la cabecera solo cambia el
   * parámetro: el componente no se reconstruye. Sin escuchar, la segunda
   * búsqueda no haría nada.
   */
  it('reacciona a una segunda búsqueda hecha desde la cabecera', async () => {
    const { fixture, emitidos } = await montar(null);

    ruta.next(parametros('mangle'));
    fixture.detectChanges();
    // `ngModel` no escribe en el input dentro del mismo ciclo: lo hace en una
    // microtarea posterior, así que sin esperar aquí se comprobaría el valor
    // viejo del campo.
    await fixture.whenStable();

    expect(emitidos).toHaveLength(1);
    expect(emitidos[0].texto).toBe('mangle');
    const campo = fixture.nativeElement.querySelector('.buscador input') as HTMLInputElement;
    expect(campo.value).toBe('mangle');
  });
});
