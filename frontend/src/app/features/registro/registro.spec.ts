import { HttpErrorResponse } from '@angular/common/http';
import { WritableSignal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { vi } from 'vitest';

import { RegistroService } from '../../core/data/registro.service';
import { TaxonomiaService } from '../../core/data/taxonomia.service';
import { TipoAutor } from '../../core/models/modelos';
import { Registro } from './registro';

interface RegistroExpuesto {
  nombre: string;
  correo: string;
  institucion: string;
  programa: string;
  municipioId: string;
  rol: WritableSignal<TipoAutor>;
  contrasena: WritableSignal<string>;
  confirmacion: WritableSignal<string>;
  aceptaTerminos: WritableSignal<boolean>;
  autorizaTratamiento: WritableSignal<boolean>;
  enviando: WritableSignal<boolean>;
  enviar(): Promise<void>;
}

describe('Registro', () => {
  it('conserva inputs y selecciones cuando el servidor rechaza el alta', async () => {
    const registrar = vi.fn().mockRejectedValue(
      new HttpErrorResponse({
        status: 503,
        statusText: 'Servicio no disponible',
        error: { message: 'No se pudo completar el registro' },
      }),
    );
    TestBed.configureTestingModule({
      providers: [
        { provide: RegistroService, useValue: { registrar } },
        {
          provide: TaxonomiaService,
          useValue: { obtenerMunicipios: () => Promise.resolve([]) },
        },
        { provide: Router, useValue: { navigate: vi.fn() } },
        { provide: ActivatedRoute, useValue: {} },
      ],
    });
    const componente = TestBed.createComponent(Registro).componentInstance as unknown as RegistroExpuesto;

    componente.nombre = 'Laura Meza';
    componente.correo = 'laura.meza@unimagdalena.edu.co';
    componente.institucion = 'Universidad del Magdalena';
    componente.programa = 'Ingeniería Ambiental';
    componente.municipioId = '9007199254740993';
    componente.rol.set('profesor');
    componente.contrasena.set('Ideario.2026.Segura');
    componente.confirmacion.set('Ideario.2026.Segura');
    componente.aceptaTerminos.set(true);
    componente.autorizaTratamiento.set(true);

    await componente.enviar();

    expect(registrar).toHaveBeenCalledWith({
      nombre: 'Laura Meza',
      correo: 'laura.meza@unimagdalena.edu.co',
      contrasena: 'Ideario.2026.Segura',
      rol: 'profesor',
      institucion: 'Universidad del Magdalena',
      programa: 'Ingeniería Ambiental',
      municipioId: '9007199254740993',
      aceptaTerminos: true,
      autorizaTratamiento: true,
    });
    expect(componente.nombre).toBe('Laura Meza');
    expect(componente.correo).toBe('laura.meza@unimagdalena.edu.co');
    expect(componente.institucion).toBe('Universidad del Magdalena');
    expect(componente.programa).toBe('Ingeniería Ambiental');
    expect(componente.municipioId).toBe('9007199254740993');
    expect(componente.rol()).toBe('profesor');
    expect(componente.contrasena()).toBe('Ideario.2026.Segura');
    expect(componente.confirmacion()).toBe('Ideario.2026.Segura');
    expect(componente.aceptaTerminos()).toBe(true);
    expect(componente.autorizaTratamiento()).toBe(true);
    expect(componente.enviando()).toBe(false);
  });
});
