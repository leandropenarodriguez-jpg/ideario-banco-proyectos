import { signal, WritableSignal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { vi } from 'vitest';

import { SesionService } from '../../../../core/auth/sesion.service';
import { AdjuntosService } from '../../../../core/data/adjuntos.service';
import { OdsService } from '../../../../core/data/ods.service';
import { ProyectosService } from '../../../../core/data/proyectos.service';
import { ValidacionService } from '../../../../core/data/validacion.service';
import {
  ContribucionOds,
  DeclaracionOdsProyecto,
  DecisionProyecto,
  RevisionOdsEnviada,
} from '../../../../core/models/modelos';
import { Revision } from './revision';
import { EstadoRevisionOds } from './revision-ods';

const declaracionLegada = (): DeclaracionOdsProyecto => ({
  declaracionId: null,
  version: null,
  requiereDeclaracion: false,
  declaradaPorId: null,
  declaradaEl: null,
  estadoValidacion: 'sin_declaracion',
  validadaEl: null,
  validadaPorId: null,
  validadaPor: null,
  via: null,
  contribuciones: [],
});

describe('Revision', () => {
  const decidir = vi.fn().mockResolvedValue({ estado: 'rechazado' });
  const volverALaBandeja = vi.fn().mockResolvedValue(true);

  beforeEach(() => {
    decidir.mockClear();
    volverALaBandeja.mockClear();
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '42' } } } },
        { provide: Router, useValue: { navigate: volverALaBandeja } },
        { provide: ProyectosService, useValue: { detalle: vi.fn().mockResolvedValue(null) } },
        { provide: AdjuntosService, useValue: { listar: vi.fn().mockResolvedValue([]) } },
        { provide: OdsService, useValue: { declaracion: vi.fn().mockResolvedValue(null) } },
        {
          provide: ValidacionService,
          useValue: {
            decidir,
            historial: vi.fn().mockResolvedValue([]),
            observaciones: vi.fn().mockResolvedValue([]),
          },
        },
        {
          provide: SesionService,
          useValue: { usuario: signal(null), esNivelSuperior: signal(false) },
        },
      ],
    });
  });

  it('no envía una revisión ODS al cambiar la decisión a rechazo', async () => {
    const fixture = TestBed.createComponent(Revision);
    const revision: RevisionOdsEnviada = {
      declaracionId: '8',
      resultados: [{ contribucionId: '9', resultado: 'validada', observacion: null }],
    };
    const componente = fixture.componentInstance as unknown as {
      decision: WritableSignal<DecisionProyecto | null>;
      observacion: string;
      revisionOds: WritableSignal<EstadoRevisionOds | null>;
      ejecutarDecision(): Promise<void>;
    };
    componente.decision.set('rechazado');
    componente.observacion = 'No corresponde al alcance de la convocatoria.';
    componente.revisionOds.set({
      revision,
      completa: true,
      todasValidadas: true,
      valida: true,
    });

    await componente.ejecutarDecision();

    expect(decidir).toHaveBeenCalledWith(
      '42',
      'rechazado',
      'No corresponde al alcance de la convocatoria.',
      undefined,
    );
    expect(volverALaBandeja).toHaveBeenCalledWith(['/admin/validacion']);
  });

  it('permite aprobar un proyecto legado que no estaba obligado a declarar ODS', () => {
    const componente = TestBed.createComponent(Revision).componentInstance as unknown as {
      decision: WritableSignal<DecisionProyecto | null>;
      declaracionOds: WritableSignal<DeclaracionOdsProyecto | null>;
      puedeConfirmar(): boolean;
    };
    componente.decision.set('aprobado');
    componente.declaracionOds.set(declaracionLegada());

    expect(componente.puedeConfirmar()).toBe(true);
  });

  /**
   * Hasta el 19-ago-2026 el paso ODS solo se abría con el proyecto ya
   * `aprobado`, pero aprobar un proyecto CON contribuciones exige a su vez
   * haber pasado por ese paso (ver el siguiente test): un candado que pedía
   * la llave de dentro. Sin ficha es el único bloqueo real; el resto lo
   * decide cada paso por su cuenta.
   */
  it('deja entrar al paso ODS mientras el proyecto sigue en revisión', () => {
    const componente = TestBed.createComponent(Revision).componentInstance as unknown as {
      ficha: WritableSignal<{ estado: string } | null>;
      paso: WritableSignal<1 | 2>;
      paso2Bloqueado(): boolean;
      cambiarPaso(paso: 1 | 2): void;
    };

    expect(componente.paso2Bloqueado()).toBe(true);
    componente.cambiarPaso(2);
    expect(componente.paso()).toBe(1);

    componente.ficha.set({ estado: 'en_revision' });
    expect(componente.paso2Bloqueado()).toBe(false);
    componente.cambiarPaso(2);
    expect(componente.paso()).toBe(2);
  });

  /**
   * El bug real detrás del candado de arriba: con contribuciones declaradas,
   * aprobar exige la revisión de ODS completa y con todo validado. Sin poder
   * llegar al paso que la produce, esta decisión era imposible de confirmar
   * para cualquier proyecto que declarara algún ODS.
   */
  it('exige la revisión de ODS completa para aprobar un proyecto que declaró contribuciones', () => {
    const contribucion: ContribucionOds = {
      id: '9',
      numeroOds: 14,
      nombreOds: 'Vida submarina',
      color: '#0077b6',
      principal: false,
      contribucion: 'Restaura hábitat de cría para especies pesqueras.',
      automatica: false,
      analisisId: null,
      estadoValidacion: 'sin_validar',
      observacion: null,
    };
    const componente = TestBed.createComponent(Revision).componentInstance as unknown as {
      decision: WritableSignal<DecisionProyecto | null>;
      declaracionOds: WritableSignal<DeclaracionOdsProyecto | null>;
      revisionOds: WritableSignal<EstadoRevisionOds | null>;
      puedeConfirmar(): boolean;
    };
    componente.decision.set('aprobado');
    componente.declaracionOds.set({
      ...declaracionLegada(),
      requiereDeclaracion: true,
      contribuciones: [contribucion],
    });

    expect(componente.puedeConfirmar()).toBe(false);

    componente.revisionOds.set({
      revision: { declaracionId: '8', resultados: [] },
      completa: true,
      todasValidadas: true,
      valida: true,
    });

    expect(componente.puedeConfirmar()).toBe(true);
  });

  it('en modo profesor deshabilita la publicación y regresa a la cola docente al decidir', async () => {
    const observar = vi.fn().mockResolvedValue({
      id: 'obs-9',
      autor: 'Marta Villalba',
      contenido: 'Ajusta el cronograma de campo.',
      fecha: '2026-08-20T12:00:00Z',
    });
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '42' } } } },
        { provide: Router, useValue: { navigate: volverALaBandeja } },
        { provide: ProyectosService, useValue: { detalle: vi.fn().mockResolvedValue(null) } },
        { provide: AdjuntosService, useValue: { listar: vi.fn().mockResolvedValue([]) } },
        { provide: OdsService, useValue: { declaracion: vi.fn().mockResolvedValue(null) } },
        {
          provide: ValidacionService,
          useValue: {
            decidir,
            observar,
            historial: vi.fn().mockResolvedValue([]),
            observaciones: vi.fn().mockResolvedValue([]),
          },
        },
        {
          provide: SesionService,
          useValue: {
            usuario: signal({
              id: '9',
              nombre: 'Marta Villalba',
              correo: 'marta.villalba@unimagdalena.edu.co',
              rol: 'profesor',
              nivelSuperior: false,
            }),
            esNivelSuperior: signal(false),
          },
        },
      ],
    });

    const componente = TestBed.createComponent(Revision).componentInstance as unknown as {
      estado(): string;
      esAdministrador(): boolean;
      puedePublicar(): boolean;
      ficha: WritableSignal<{ estado: string; autorizaPublicacion: boolean } | null>;
      declaracionOds: WritableSignal<DeclaracionOdsProyecto | null>;
      notaDocente: WritableSignal<string>;
      observaciones: WritableSignal<unknown[]>;
      decision: WritableSignal<DecisionProyecto | null>;
      observacion: string;
      agregarObservacion(): Promise<void>;
      ejecutarDecision(): Promise<void>;
    };
    await vi.waitFor(() => expect(componente.estado()).toBe('datos'));

    componente.ficha.set({ estado: 'aprobado', autorizaPublicacion: true });
    componente.declaracionOds.set(declaracionLegada());

    expect(componente.esAdministrador()).toBe(false);
    expect(componente.puedePublicar()).toBe(false);

    componente.notaDocente.set('Ajusta el cronograma de campo.');
    await componente.agregarObservacion();
    expect(observar).toHaveBeenCalledWith('42', 'Ajusta el cronograma de campo.');
    expect(componente.observaciones()).toHaveLength(1);

    componente.decision.set('aprobado');
    await componente.ejecutarDecision();
    expect(volverALaBandeja).toHaveBeenCalledWith(['/autor/validacion']);
  });

  it('calcula el promedio de la rúbrica de 4 criterios y la envía en la decisión cuando se activa', async () => {
    const componente = TestBed.createComponent(Revision).componentInstance as unknown as {
      usarRubrica: WritableSignal<boolean>;
      ajustarCriterio(
        criterio: 'pertinencia' | 'metodologia' | 'evidencia' | 'documentacion',
        valor: number,
      ): void;
      promedioRubrica(): string;
      decision: WritableSignal<DecisionProyecto | null>;
      declaracionOds: WritableSignal<DeclaracionOdsProyecto | null>;
      ejecutarDecision(): Promise<void>;
    };

    componente.usarRubrica.set(true);
    componente.ajustarCriterio('pertinencia', 5);
    componente.ajustarCriterio('metodologia', 4);
    componente.ajustarCriterio('evidencia', 5);
    componente.ajustarCriterio('documentacion', 4);
    expect(componente.promedioRubrica()).toBe('4.5');

    componente.decision.set('aprobado');
    componente.declaracionOds.set(declaracionLegada());
    await componente.ejecutarDecision();

    expect(decidir).toHaveBeenCalledWith('42', 'aprobado', '', undefined, {
      pertinencia: 5,
      metodologia: 4,
      evidencia: 5,
      documentacion: 4,
    });
  });
});
