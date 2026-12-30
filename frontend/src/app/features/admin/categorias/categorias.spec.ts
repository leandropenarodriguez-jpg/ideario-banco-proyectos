import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  CatalogosService,
  CategoriaCatalogo,
  TipoProyectoCatalogo,
} from '../../../core/data/catalogos.service';
import { Categorias } from './categorias';

/**
 * Catálogo de mentira con el mismo comportamiento que el servidor: solo devuelve
 * los inactivos cuando se los piden. Es la condición que produce el fallo que
 * estas pruebas vigilan.
 */
const crearServicio = () => {
  const categorias: CategoriaCatalogo[] = [
    { id: '1', nombre: 'Cultura y patrimonio', clave: 'cultura', activa: true },
    { id: '2', nombre: 'Salud', clave: 'salud', activa: true },
  ];
  const tipos: TipoProyectoCatalogo[] = [{ id: '9', nombre: 'Semillero', activo: true }];

  const cambiar = <T extends { id: string }>(lista: T[], id: string, cambio: Partial<T>) => {
    const indice = lista.findIndex((elemento) => elemento.id === id);
    lista[indice] = { ...lista[indice], ...cambio };
  };

  return {
    categoriasAdministrables: vi.fn(async (incluirInactivos: boolean) =>
      categorias.filter((categoria) => incluirInactivos || categoria.activa),
    ),
    tiposAdministrables: vi.fn(async (incluirInactivos: boolean) =>
      tipos.filter((tipo) => incluirInactivos || tipo.activo),
    ),
    cambiarEstadoDeCategoria: vi.fn(async (id: string, activa: boolean) => {
      cambiar(categorias, id, { activa });
    }),
    cambiarEstadoDeTipo: vi.fn(async (id: string, activo: boolean) => {
      cambiar(tipos, id, { activo });
    }),
  };
};

describe('Categorias · desactivar no puede parecerse a borrar', () => {
  let fixture: ComponentFixture<Categorias>;

  const montar = async () => {
    fixture = TestBed.createComponent(Categorias);
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  const pulsar = async (boton: HTMLElement) => {
    boton.click();
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const filas = (raiz: HTMLElement, columna: number): HTMLElement[] =>
    Array.from(raiz.querySelectorAll('.catalogo')[columna].querySelectorAll('.catalogo__fila'));

  const filaLlamada = (raiz: HTMLElement, columna: number, nombre: string): HTMLElement =>
    filas(raiz, columna).find((fila) => fila.textContent?.includes(nombre))!;

  /** El segundo botón de una fila es el que cambia el estado. */
  const botonDeEstado = (fila: HTMLElement): HTMLElement =>
    fila.querySelectorAll<HTMLElement>('.catalogo__acciones button')[1];

  const confirmar = async (raiz: HTMLElement) =>
    pulsar(raiz.querySelector<HTMLElement>('.catalogos__modal button[type="submit"]')!);

  const aviso = (raiz: HTMLElement) => raiz.querySelector('.aviso-sistema')?.textContent ?? '';

  const interruptorDeInactivos = (raiz: HTMLElement) =>
    raiz.querySelector<HTMLElement>('.catalogos__herramientas button')!;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogosService, useValue: crearServicio() }],
    });
  });

  /**
   * El fallo que reportó el cliente: la fila se iba de la pantalla en el mismo
   * clic, y eso se lee como «la he borrado». Se queda, marcada y con la acción
   * inversa a un clic.
   */
  it('la categoría desactivada sigue en la lista, marcada y con «Activar»', async () => {
    const raiz = await montar();
    expect(filas(raiz, 0)).toHaveLength(2);

    await pulsar(botonDeEstado(filaLlamada(raiz, 0, 'Cultura y patrimonio')));
    await confirmar(raiz);

    const fila = filaLlamada(raiz, 0, 'Cultura y patrimonio');
    expect(fila).toBeDefined();
    expect(fila.textContent).toContain('Inactiva');
    expect(botonDeEstado(fila).textContent).toContain('Activar');
    expect(interruptorDeInactivos(raiz).textContent).toContain('Ocultar inactivos');
  });

  it('el aviso nombra el elemento y su estado nuevo, y concuerda en género', async () => {
    const raiz = await montar();

    await pulsar(botonDeEstado(filaLlamada(raiz, 0, 'Salud')));
    await confirmar(raiz);
    expect(aviso(raiz)).toContain('«Salud» quedó inactiva');

    await pulsar(botonDeEstado(filaLlamada(raiz, 1, 'Semillero')));
    await confirmar(raiz);
    expect(aviso(raiz)).toContain('«Semillero» quedó inactivo');
  });

  it('volver a activar lo dice y devuelve el elemento a los formularios', async () => {
    const raiz = await montar();

    await pulsar(botonDeEstado(filaLlamada(raiz, 0, 'Salud')));
    await confirmar(raiz);
    await pulsar(botonDeEstado(filaLlamada(raiz, 0, 'Salud')));
    await confirmar(raiz);

    expect(aviso(raiz)).toContain('«Salud» vuelve a estar activa');
    expect(filaLlamada(raiz, 0, 'Salud').textContent).toContain('Activa');
  });

  /** La consecuencia se dice antes de pulsar, no después. */
  it('la confirmación de desactivar dice dónde queda el elemento', async () => {
    const raiz = await montar();

    await pulsar(botonDeEstado(filaLlamada(raiz, 0, 'Salud')));

    const texto = raiz.querySelector('.catalogos__confirmacion')?.textContent ?? '';
    expect(texto).toContain('Vas a desactivar «Salud»');
    expect(texto).toContain('Sigue en esta lista como inactiva');
    expect(texto).toContain('puedes volver a activarla cuando quieras');
  });
});
