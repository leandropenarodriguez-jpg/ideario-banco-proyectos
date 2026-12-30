import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { ArbolTaxonomia, GrupoTaxonomia } from '../../../core/models/modelos';
import { SelectorGrupo } from './selector-grupo';

const arbol: ArbolTaxonomia = {
  universidades: [
    {
      id: 'u1',
      nombre: 'Universidad del Magdalena',
      sigla: 'UNIMAGDALENA',
      activa: true,
      facultades: [
        {
          id: 'f1',
          nombre: 'Facultad de Ingeniería',
          codigo: 'ING',
          activa: true,
          asignaturas: [
            {
              id: 'a1',
              nombre: 'Proyecto de Grado I',
              codigo: 'PGI-401',
              activa: true,
              grupos: [
                {
                  id: 'g1',
                  nombre: 'Grupo 1',
                  codigo: 'G1',
                  periodo: '2026-1',
                  activa: true,
                  proyectos: 1,
                },
                {
                  id: 'g2',
                  nombre: 'Grupo 2',
                  codigo: 'G2',
                  periodo: '2026-1',
                  activa: true,
                  proyectos: 0,
                },
              ],
            },
          ],
        },
      ],
    },
  ],
};

describe('SelectorGrupo', () => {
  beforeEach(() => TestBed.resetTestingModule());

  it('rehidrata la ruta del grupo existente y permite cambiarlo cuando la ficha es editable', async () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: TaxonomiaService,
          useValue: { obtenerArbol: vi.fn().mockResolvedValue(arbol) },
        },
      ],
    });
    const fixture = TestBed.createComponent(SelectorGrupo);
    const rutas: string[] = [];
    const elegidos: GrupoTaxonomia[] = [];
    fixture.componentInstance.rutaResuelta.subscribe((ruta) => rutas.push(ruta));
    fixture.componentInstance.elegido.subscribe((grupo) => elegidos.push(grupo));
    fixture.componentRef.setInput('grupoSeleccionado', 'g1');
    fixture.componentRef.setInput('bloqueado', false);

    fixture.detectChanges();
    await vi.waitFor(() => expect(rutas.length).toBeGreaterThan(0));
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    const botones = Array.from(raiz.querySelectorAll('button.nodo')) as HTMLButtonElement[];
    const grupoActual = botones.find((boton) => boton.textContent?.includes('Grupo 1'));
    const grupoAlterno = botones.find((boton) => boton.textContent?.includes('Grupo 2'));

    expect(rutas.at(-1)).toBe('UNIMAGDALENA › ING › PGI-401 › G1 · 2026-1');
    expect(grupoActual?.getAttribute('aria-pressed')).toBe('true');
    expect(grupoActual?.disabled).toBe(false);
    expect(grupoAlterno?.disabled).toBe(false);

    grupoAlterno?.click();
    expect(elegidos.at(-1)).toMatchObject({ id: 'g2' });
  });
});
