import { HttpErrorResponse } from '@angular/common/http';
import { WritableSignal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { vi } from 'vitest';

import { RegistroService } from '../../core/data/registro.service';
import { TaxonomiaService } from '../../core/data/taxonomia.service';
import { TutoresService } from '../../core/data/tutores.service';
import { TipoAutor } from '../../core/models/modelos';
import { Registro } from './registro';

interface RegistroExpuesto {
  nombre: string;
  correo: string;
  institucion: string;
  programa: string;
  municipioId: string;
  tutorId: WritableSignal<string>;
  rol: WritableSignal<TipoAutor>;
  contrasena: WritableSignal<string>;
  confirmacion: WritableSignal<string>;
  aceptaTerminos: WritableSignal<boolean>;
  autorizaTratamiento: WritableSignal<boolean>;
  enviando: WritableSignal<boolean>;
  puedeEnviar(): boolean;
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

  it('fija Universidad del Magdalena y exige docente a cargo cuando un estudiante se registra con docentes activos', async () => {
    const registrar = vi.fn().mockResolvedValue(undefined);
    TestBed.configureTestingModule({
      providers: [
        { provide: RegistroService, useValue: { registrar } },
        {
          provide: TaxonomiaService,
          useValue: { obtenerMunicipios: () => Promise.resolve([]) },
        },
        {
          provide: TutoresService,
          useValue: {
            listar: () =>
              Promise.resolve([
                {
                  id: '9',
                  nombre: 'Marta Villalba',
                  institucion: 'Universidad del Magdalena',
                  programa: 'Biología Marina',
                },
              ]),
          },
        },
        { provide: Router, useValue: { navigate: vi.fn() } },
        { provide: ActivatedRoute, useValue: {} },
      ],
    });
    const componente = TestBed.createComponent(Registro).componentInstance as unknown as RegistroExpuesto;
    await Promise.resolve();

    expect(componente.institucion).toBe('Universidad del Magdalena');
    componente.nombre = 'Esteban Rojas';
    componente.correo = 'esteban.rojas@unimagdalena.edu.co';
    componente.programa = 'Ingeniería de Sistemas';
    componente.municipioId = '47001';
    componente.contrasena.set('Ideario.2026.Segura');
    componente.confirmacion.set('Ideario.2026.Segura');
    componente.aceptaTerminos.set(true);
    componente.autorizaTratamiento.set(true);

    expect(componente.puedeEnviar()).toBe(false);

    componente.tutorId.set('9');
    expect(componente.puedeEnviar()).toBe(true);

    await componente.enviar();

    expect(registrar).toHaveBeenCalledWith(
      expect.objectContaining({
        rol: 'estudiante',
        institucion: 'Universidad del Magdalena',
        tutorId: '9',
      }),
    );
  });

  it('selecciona automáticamente el municipio al escribir su nombre exacto y reporta campos faltantes', async () => {
    TestBed.configureTestingModule({
      providers: [
        { provide: RegistroService, useValue: { registrar: vi.fn() } },
        {
          provide: TaxonomiaService,
          useValue: {
            obtenerMunicipios: () =>
              Promise.resolve([
                {
                  id: '47001',
                  nombre: 'Santa Marta',
                  codigoDane: '47001',
                  departamento: 'Magdalena',
                  latitud: 11.24,
                  longitud: -74.19,
                },
              ]),
          },
        },
        { provide: Router, useValue: { navigate: vi.fn() } },
        { provide: ActivatedRoute, useValue: {} },
      ],
    });
    const componente = TestBed.createComponent(Registro).componentInstance as unknown as RegistroExpuesto & {
      actualizarConsultaMunicipio(q: string): void;
      faltantesRegistro(): string[];
    };
    await Promise.resolve();

    expect(componente.faltantesRegistro()).toContain('municipio (selecciónalo de la lista)');
    componente.actualizarConsultaMunicipio('santa marta');
    expect(componente.municipioId).toBe('47001');
    expect(componente.faltantesRegistro()).not.toContain('municipio (selecciónalo de la lista)');
  });
});
