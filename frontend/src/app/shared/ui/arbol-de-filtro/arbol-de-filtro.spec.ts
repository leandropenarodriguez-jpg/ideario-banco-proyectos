import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ArbolDeFiltro, NodoDeFiltro } from './arbol-de-filtro';

/**
 * El territorio reducido a lo imprescindible para probar: dos regiones, una
 * cerrada, y dos municipios que se llaman igual colgando de departamentos
 * distintos. El homónimo no es un adorno del caso de prueba: es la razón por la
 * que los resultados del buscador llevan de quién cuelgan.
 */
const TERRITORIO: NodoDeFiltro[] = [
  {
    id: '1',
    nombre: 'Región Caribe',
    hijos: [
      {
        id: '10',
        nombre: 'Magdalena',
        hijos: [
          { id: '100', nombre: 'Santa Marta' },
          { id: '101', nombre: 'Ciénaga' },
        ],
      },
      {
        id: '11',
        nombre: 'Atlántico',
        hijos: [
          { id: '110', nombre: 'Barranquilla' },
          { id: '111', nombre: 'Ciénaga' },
        ],
      },
    ],
  },
  {
    id: '2',
    nombre: 'Región Andina',
    habilitado: false,
    detalle: 'Todavía no opera',
    hijos: [],
  },
];

describe('árbol de filtro', () => {
  let fixture: ComponentFixture<ArbolDeFiltro>;

  async function montar(raices: NodoDeFiltro[], rutaElegida: readonly string[] = []) {
    await TestBed.configureTestingModule({ imports: [ArbolDeFiltro] }).compileComponents();

    fixture = TestBed.createComponent(ArbolDeFiltro);
    fixture.componentRef.setInput('raices', raices);
    fixture.componentRef.setInput('rutaElegida', rutaElegida);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function opciones(raiz: HTMLElement): string[] {
    return Array.from(raiz.querySelectorAll('[data-opcion]')).map(
      (opcion) => opcion.textContent?.trim() ?? '',
    );
  }

  function escribir(raiz: HTMLElement, texto: string): void {
    const campo = raiz.querySelector('input') as HTMLInputElement;
    campo.value = texto;
    campo.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  it('parte plegado y solo enseña el primer nivel', async () => {
    const raiz = await montar(TERRITORIO);

    const visibles = opciones(raiz);
    expect(visibles[0]).toContain('Todo');
    expect(visibles.some((texto) => texto.includes('Región Caribe'))).toBe(true);
    expect(visibles.some((texto) => texto.includes('Magdalena'))).toBe(false);
  });

  /**
   * Elegir un nivel lo abre. Si no, entrar en el Caribe y filtrar por el Caribe
   * serían dos gestos para lo que se entiende como uno.
   */
  it('al elegir una rama la abre y enseña sus hijos', async () => {
    const raiz = await montar(TERRITORIO);

    const caribe = Array.from(raiz.querySelectorAll<HTMLButtonElement>('[data-opcion]')).find(
      (opcion) => opcion.textContent?.includes('Región Caribe'),
    );
    caribe?.click();
    fixture.detectChanges();

    expect(opciones(raiz).some((texto) => texto.includes('Magdalena'))).toBe(true);
  });

  /** Lo que sale es la rama entera, no solo el nodo: quien escucha necesita el nivel. */
  it('emite la rama completa desde la raíz hasta lo elegido', async () => {
    const raiz = await montar(TERRITORIO);
    let emitida: readonly NodoDeFiltro[] = [];
    fixture.componentInstance.elegida.subscribe((ruta) => (emitida = ruta));

    const pulsar = (nombre: string) => {
      const opcion = Array.from(raiz.querySelectorAll<HTMLButtonElement>('[data-opcion]')).find(
        (candidata) => candidata.textContent?.includes(nombre),
      );
      opcion?.click();
      fixture.detectChanges();
    };

    pulsar('Región Caribe');
    pulsar('Magdalena');
    pulsar('Santa Marta');

    expect(emitida.map((nodo) => nodo.id)).toEqual(['1', '10', '100']);
  });

  /**
   * Sin esto solo se puede deshacer subiendo hasta «Todo», que en el territorio
   * está ciento noventa y siete renglones más arriba de lo que se acaba de
   * pulsar.
   */
  it('volver a pulsar lo elegido suelta el recorte', async () => {
    const raiz = await montar(TERRITORIO, ['1']);
    let emitida: readonly NodoDeFiltro[] | null = null;
    fixture.componentInstance.elegida.subscribe((ruta) => (emitida = ruta));

    const caribe = Array.from(raiz.querySelectorAll<HTMLButtonElement>('[data-opcion]')).find(
      (opcion) => opcion.textContent?.includes('Región Caribe'),
    );
    caribe?.click();

    expect(emitida).toEqual([]);
  });

  /**
   * Soltar no es moverse por el árbol. Si plegara la rama, el usuario se
   * quedaría mirando un sitio distinto del que estaba señalando.
   */
  it('soltar el recorte no pliega la rama abierta', async () => {
    const raiz = await montar(TERRITORIO);
    const pulsar = (nombre: string) => {
      Array.from(raiz.querySelectorAll<HTMLButtonElement>('[data-opcion]'))
        .find((opcion) => opcion.textContent?.includes(nombre))
        ?.click();
      fixture.detectChanges();
    };

    pulsar('Región Caribe');
    fixture.componentRef.setInput('rutaElegida', ['1']);
    fixture.detectChanges();
    expect(opciones(raiz).some((texto) => texto.includes('Magdalena'))).toBe(true);

    pulsar('Región Caribe');
    fixture.componentRef.setInput('rutaElegida', []);
    fixture.detectChanges();

    expect(opciones(raiz).some((texto) => texto.includes('Magdalena'))).toBe(true);
  });

  /** Un lector de pantalla tiene que oír cuál está puesta, no solo verse en azul. */
  it('anuncia qué opción está puesta', async () => {
    const raiz = await montar(TERRITORIO, ['1']);

    const caribe = Array.from(raiz.querySelectorAll<HTMLButtonElement>('[data-opcion]')).find(
      (opcion) => opcion.textContent?.includes('Región Caribe'),
    );
    const todo = raiz.querySelector<HTMLButtonElement>('[data-opcion]');

    expect(caribe?.getAttribute('aria-pressed')).toBe('true');
    expect(todo?.getAttribute('aria-pressed')).toBe('false');
  });

  it('quitar el recorte emite una rama vacía', async () => {
    const raiz = await montar(TERRITORIO, ['1']);
    let emitida: readonly NodoDeFiltro[] | null = null;
    fixture.componentInstance.elegida.subscribe((ruta) => (emitida = ruta));

    raiz.querySelector<HTMLButtonElement>('[data-opcion]')?.click();

    expect(emitida).toEqual([]);
  });

  /** Una rama cerrada se ve, pero no se puede elegir. */
  it('deshabilita de verdad las ramas que no operan', async () => {
    const raiz = await montar(TERRITORIO);

    const andina = Array.from(raiz.querySelectorAll<HTMLButtonElement>('[data-opcion]')).find(
      (opcion) => opcion.textContent?.includes('Región Andina'),
    );
    expect(andina?.disabled).toBe(true);
  });

  /**
   * Cada nivel de la taxonomía tiene su propia secuencia en la base, así que la
   * entidad 3 y la facultad 3 existen a la vez. Con el identificador como clave,
   * elegir la entidad marcaba también a la facultad y abría su rama sola.
   *
   * <p>Se descubrió en pantalla con los datos reales, no aquí: los datos de
   * prueba estaban numerados sin repetir y el fallo no podía salir. Por eso esta
   * jerarquía repite los números a propósito.
   */
  it('no confunde dos niveles que comparten identificador', async () => {
    const raiz = await montar(
      [
        {
          id: '3',
          nombre: 'Universidad del Magdalena',
          hijos: [
            { id: '3', nombre: 'Facultad de Ingeniería' },
            { id: '7', nombre: 'Facultad de Humanidades' },
          ],
        },
      ],
    );

    // Se parte sin recorte y se pulsa la universidad: eso la despliega y la
    // emite. Lo elegido lo devuelve el padre por entrada, que es el recorrido
    // real. No se monta ya elegida y se pulsa encima porque pulsar lo elegido
    // ahora lo suelta, y esta prueba no va de eso.
    const universidad = Array.from(
      raiz.querySelectorAll<HTMLButtonElement>('[data-opcion]'),
    ).find((opcion) => opcion.textContent?.includes('Universidad'));
    universidad?.click();
    fixture.componentRef.setInput('rutaElegida', ['3']);
    fixture.detectChanges();

    const elegidas = Array.from(raiz.querySelectorAll('.opcion--elegida')).map(
      (opcion) => opcion.textContent?.trim() ?? '',
    );
    expect(raiz.textContent).toContain('Facultad de Ingeniería');
    expect(elegidas.length).toBe(1);
    expect(elegidas[0]).toContain('Universidad del Magdalena');
  });

  // ----- Buscador interno ---------------------------------------------------

  it('no enseña buscador cuando la jerarquía cabe de un vistazo', async () => {
    const raiz = await montar([
      { id: '1', nombre: 'Educación' },
      { id: '2', nombre: 'Medio Ambiente' },
    ]);

    expect(raiz.querySelector('input')).toBeNull();
  });

  it('enseña buscador cuando la jerarquía es grande', async () => {
    const raiz = await montar(TERRITORIO.concat(muchasRamas()));

    expect(raiz.querySelector('input')).not.toBeNull();
  });

  /**
   * Buscando, el árbol se aplana: aparece lo que casa en cualquier nivel sin
   * tener que abrir ramas. Buscar y seguir teniendo que abrir es no haber
   * buscado.
   */
  it('encuentra un nivel profundo sin abrir su rama', async () => {
    const raiz = await montar(TERRITORIO.concat(muchasRamas()));

    escribir(raiz, 'santa');

    const visibles = opciones(raiz);
    expect(visibles.length).toBe(1);
    expect(visibles[0]).toContain('Santa Marta');
    expect(visibles[0]).toContain('Región Caribe · Magdalena');
  });

  /** Dos municipios homónimos solo se distinguen por de quién cuelgan. */
  it('separa los homónimos por su procedencia', async () => {
    const raiz = await montar(TERRITORIO.concat(muchasRamas()));

    escribir(raiz, 'cienaga');

    const visibles = opciones(raiz);
    expect(visibles.length).toBe(2);
    expect(visibles[0]).toContain('Magdalena');
    expect(visibles[1]).toContain('Atlántico');
  });

  it('ignora las tildes y las mayúsculas', async () => {
    const raiz = await montar(TERRITORIO.concat(muchasRamas()));

    escribir(raiz, 'CIÉNAGA');

    expect(opciones(raiz).length).toBe(2);
  });

  it('dice que no hay nada en vez de dejar la lista en blanco', async () => {
    const raiz = await montar(TERRITORIO.concat(muchasRamas()));

    escribir(raiz, 'zzz');

    expect(raiz.textContent).toContain('Nada que se llame «zzz»');
  });

  /**
   * Desde un resultado también se suelta, y **sin perder la búsqueda**: quien
   * quita el recorte ahí sigue mirando esa lista, y devolverle el árbol entero
   * le obligaría a escribirla otra vez para elegir el vecino.
   */
  it('desde un resultado también suelta, y conserva la búsqueda', async () => {
    const raiz = await montar(TERRITORIO.concat(muchasRamas()), ['1', '10', '100']);
    let emitida: readonly NodoDeFiltro[] | null = null;
    fixture.componentInstance.elegida.subscribe((ruta) => (emitida = ruta));

    escribir(raiz, 'santa');
    raiz.querySelector<HTMLButtonElement>('[data-opcion]')?.click();
    fixture.detectChanges();

    expect(emitida).toEqual([]);
    expect(raiz.querySelector('input')?.value).toBe('santa');
  });
});

/** Relleno para superar el umbral a partir del cual aparece el buscador. */
function muchasRamas(): NodoDeFiltro[] {
  return Array.from({ length: 12 }, (unused, indice) => ({
    id: `9${indice}`,
    nombre: `Relleno ${indice}`,
  }));
}
