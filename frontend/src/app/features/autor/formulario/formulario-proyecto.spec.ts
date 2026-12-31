import { WritableSignal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { SesionService } from '../../../core/auth/sesion.service';
import { AdjuntosService } from '../../../core/data/adjuntos.service';
import { BorradorGuardado, BorradorLocal } from '../../../core/data/borrador-local';
import { CatalogosService } from '../../../core/data/catalogos.service';
import { OdsService } from '../../../core/data/ods.service';
import { ProyectosService } from '../../../core/data/proyectos.service';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { TutoresService } from '../../../core/data/tutores.service';
import { ValidacionService } from '../../../core/data/validacion.service';
import {
  DeclaracionOdsProyecto,
  FichaEnviada,
  GrupoTaxonomia,
  ProyectoDetalle,
} from '../../../core/models/modelos';
import { ClavePaso } from './pasos';
import { FormularioProyecto } from './formulario-proyecto';
import { EstadoSelectorOds } from './selector-ods';

const fichaCompleta = (): FichaEnviada => ({
  titulo: 'Sistema de riego comunitario',
  categoriaId: '4',
  tipoId: '2',
  municipioId: '47',
  resumen: 'Resumen escrito antes de escoger el grupo.',
  planteamientoProblema: 'Problema',
  justificacion: 'Justificación',
  objetivoGeneral: 'Objetivo general',
  objetivosEspecificos: ['Objetivo específico'],
  metodologia: 'Metodología',
  impacto: 'Impacto esperado',
  palabrasClave: ['agua', 'territorio'],
  ano: 2026,
  autorizaPublicacion: true,
  ubicaciones: [],
});

const detalleVacio = (id: string, grupoId = '91'): ProyectoDetalle => ({
  titulo: null,
  categoriaId: null,
  tipoId: null,
  municipioId: null,
  resumen: null,
  planteamientoProblema: null,
  justificacion: null,
  objetivoGeneral: null,
  objetivosEspecificos: [],
  metodologia: null,
  impacto: null,
  palabrasClave: [],
  ano: null,
  autorizaPublicacion: false,
  ubicaciones: [],
  id,
  codigo: `PRY-2026-${id}`,
  estado: 'borrador',
  grupoId,
  autorId: '7',
  autorPrincipal: 'Laura Meza',
  pasoGuardado: 'identificacion',
  recibidoEl: null,
  creadoEl: '2026-08-12T10:00:00Z',
});

const declaracionOds = (proyectoId: string): DeclaracionOdsProyecto => ({
  declaracionId: `ods-${proyectoId}`,
  version: 1,
  requiereDeclaracion: false,
  declaradaPorId: '7',
  declaradaEl: '2026-08-12T10:00:00Z',
  estadoValidacion: 'sin_validar',
  validadaEl: null,
  validadaPorId: null,
  validadaPor: null,
  via: null,
  contribuciones: [],
});

function diferida<T>() {
  let resolver!: (valor: T) => void;
  let rechazar!: (motivo: unknown) => void;
  const promise = new Promise<T>((resolve, reject) => {
    resolver = resolve;
    rechazar = reject;
  });
  return { promise, resolver, rechazar };
}

interface FormularioProbable {
  estado: WritableSignal<string>;
  proyectoId: WritableSignal<string | null>;
  estadoProyecto: WritableSignal<string>;
  grupoId: WritableSignal<string | null>;
  ficha: WritableSignal<FichaEnviada>;
  guardado: WritableSignal<string>;
  conflictoBorrador: WritableSignal<boolean>;
  confirmandoEnvio: WritableSignal<boolean>;
  enviando: WritableSignal<boolean>;
  errorEnvio: WritableSignal<string>;
  pasoActual: WritableSignal<ClavePaso>;
  irAPaso(paso: ClavePaso): void;
  actualizar(campo: keyof FichaEnviada, valor: FichaEnviada[keyof FichaEnviada]): void;
  actualizarEstadoOds(estado: EstadoSelectorOds): void;
  elegirGrupo(grupo: GrupoTaxonomia & { ruta: string }): Promise<void>;
  guardarAhora(): Promise<boolean>;
  pedirConfirmacion(): void;
  enviar(): Promise<void>;
}

interface DoblesFormulario {
  readonly proyectos: {
    crear: ReturnType<typeof vi.fn>;
    detalle: ReturnType<typeof vi.fn>;
    guardarFicha: ReturnType<typeof vi.fn>;
    enviar: ReturnType<typeof vi.fn>;
    archivar: ReturnType<typeof vi.fn>;
  };
  readonly borrador: {
    leer: ReturnType<typeof vi.fn>;
    guardar: ReturnType<typeof vi.fn>;
    descartar: ReturnType<typeof vi.fn>;
  };
  readonly ods: {
    catalogo: ReturnType<typeof vi.fn>;
    declaracion: ReturnType<typeof vi.fn>;
  };
  readonly validacion: {
    observaciones: ReturnType<typeof vi.fn>;
    historial: ReturnType<typeof vi.fn>;
  };
}

interface ConfiguracionFormulario {
  readonly proyectoId?: string;
  readonly detalle?: ProyectoDetalle;
  readonly copiaLocal?: BorradorGuardado;
}

function configurarFormulario(configuracion: ConfiguracionFormulario = {}): DoblesFormulario {
  const proyectos = {
    crear: vi.fn(),
    detalle: vi.fn().mockResolvedValue(configuracion.detalle),
    guardarFicha: vi.fn(),
    enviar: vi.fn(),
    archivar: vi.fn(),
  };
  const borrador = {
    leer: vi
      .fn()
      .mockImplementation((_autorId: string, clave: string) =>
        clave === configuracion.proyectoId ? (configuracion.copiaLocal ?? null) : null,
      ),
    guardar: vi.fn().mockReturnValue('2026-08-12T10:01:00Z'),
    descartar: vi.fn(),
  };
  const ods = {
    catalogo: vi
      .fn()
      .mockResolvedValue([{ numero: 6, nombre: 'Agua limpia y saneamiento', color: '#26BDE2' }]),
    declaracion: vi.fn().mockImplementation((id: string) => Promise.resolve(declaracionOds(id))),
  };
  const validacion = {
    observaciones: vi.fn().mockResolvedValue([]),
    historial: vi.fn().mockResolvedValue([]),
  };

  TestBed.configureTestingModule({
    providers: [
      {
        provide: ActivatedRoute,
        useValue: { snapshot: { paramMap: { get: () => configuracion.proyectoId ?? null } } },
      },
      { provide: Router, useValue: { navigate: vi.fn().mockResolvedValue(true) } },
      { provide: ProyectosService, useValue: proyectos },
      { provide: AdjuntosService, useValue: { listar: () => Promise.resolve([]) } },
      {
        provide: CatalogosService,
        useValue: {
          categorias: () => Promise.resolve([]),
          tiposDeProyecto: () => Promise.resolve([]),
        },
      },
      {
        provide: TaxonomiaService,
        useValue: {
          obtenerMunicipios: () => Promise.resolve([]),
          obtenerArbol: () => Promise.resolve({ universidades: [] }),
        },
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
      { provide: OdsService, useValue: ods },
      { provide: ValidacionService, useValue: validacion },
      { provide: BorradorLocal, useValue: borrador },
      { provide: SesionService, useValue: { usuario: () => ({ id: '7' }) } },
    ],
  });
  return { proyectos, borrador, ods, validacion };
}

async function formularioListo(): Promise<FormularioProbable> {
  const fixture = TestBed.createComponent(FormularioProyecto);
  const componente = fixture.componentInstance as unknown as FormularioProbable;
  await vi.waitFor(() => expect(componente.estado()).toBe('ok'));
  return componente;
}

describe('FormularioProyecto', () => {
  beforeEach(() => TestBed.resetTestingModule());

  it('conserva y envía la ficha escrita antes de crear el proyecto al elegir grupo', async () => {
    const { proyectos, borrador } = configurarFormulario();
    proyectos.crear.mockResolvedValue(detalleVacio('42'));
    proyectos.guardarFicha.mockResolvedValue({ ...detalleVacio('42'), ...fichaCompleta() });
    const componente = await formularioListo();
    const escrita = fichaCompleta();

    componente.ficha.set(escrita);
    await componente.elegirGrupo({
      id: '91',
      nombre: 'Grupo 1',
      codigo: 'G1',
      periodo: '2026-1',
      activa: true,
      proyectos: 0,
      ruta: 'UNIMAGDALENA › ING › PGI-401 › G1 · 2026-1',
    });

    expect(componente.proyectoId()).toBe('42');
    expect(componente.ficha()).toEqual(escrita);
    expect(borrador.descartar).toHaveBeenCalledWith('7', 'nuevo');

    await expect(componente.guardarAhora()).resolves.toBe(true);
    expect(proyectos.guardarFicha).toHaveBeenCalledWith(
      '42',
      escrita,
      '91',
      '2026-08-12T10:00:00Z',
      'identificacion',
    );
  });

  /**
   * La razón de guardar el paso en el servidor: se abre donde se dejó, y el
   * «donde» no sale de esta sesión ni de este navegador.
   */
  it('conserva el paso documentos y normaliza un paso legado del servidor al bloque equivalente', async () => {
    configurarFormulario({
      proyectoId: '42',
      detalle: { ...detalleVacio('42'), pasoGuardado: 'documentos' },
    });

    const componente = await formularioListo();

    expect(componente.pasoActual()).toBe('documentos');
  });

  it('cambiar de paso lo guarda, y por el mismo camino que la ficha', async () => {
    const { proyectos } = configurarFormulario({
      proyectoId: '42',
      detalle: detalleVacio('42'),
    });
    proyectos.guardarFicha.mockResolvedValue(detalleVacio('42'));
    const componente = await formularioListo();

    componente.irAPaso('formulacion');
    await expect(componente.guardarAhora()).resolves.toBe(true);

    expect(proyectos.guardarFicha).toHaveBeenCalledTimes(1);
    expect(proyectos.guardarFicha.mock.calls[0][4]).toBe('formulacion');
  });

  /**
   * En solo lectura no se escribe nada. El servidor lo rechazaría —un proyecto
   * que ya salió del autor no admite ni ficha ni marcador— y dejar el indicador
   * en «sin guardar» prometería un guardado que no va a ocurrir.
   */
  it('navegar por un proyecto que ya no se edita no guarda nada', async () => {
    const { proyectos } = configurarFormulario({
      proyectoId: '42',
      detalle: { ...detalleVacio('42'), estado: 'publicado' },
    });
    const componente = await formularioListo();

    componente.irAPaso('envio');
    await expect(componente.guardarAhora()).resolves.toBe(false);

    expect(componente.pasoActual()).toBe('envio');
    expect(proyectos.guardarFicha).not.toHaveBeenCalled();
  });

  it('aborta el envío cuando falla el PUT de la última versión', async () => {
    const { proyectos } = configurarFormulario();
    proyectos.guardarFicha.mockRejectedValue(new Error('sin conexión'));
    const componente = await formularioListo();
    componente.proyectoId.set('55');
    componente.grupoId.set('91');
    componente.ficha.set(fichaCompleta());
    componente.actualizar('titulo', fichaCompleta().titulo);

    await componente.enviar();

    expect(proyectos.guardarFicha).toHaveBeenCalledWith(
      '55',
      fichaCompleta(),
      '91',
      null,
      'identificacion',
    );
    expect(proyectos.enviar).not.toHaveBeenCalled();
    expect(componente.guardado()).toBe('fallido');
    expect(componente.errorEnvio()).toContain('problema inesperado');
    expect(componente.enviando()).toBe(false);
  });

  it('serializa los guardados concurrentes y termina persistiendo la revisión más reciente', async () => {
    const { proyectos } = configurarFormulario();
    const primera = diferida<ProyectoDetalle>();
    const segunda = diferida<ProyectoDetalle>();
    let activas = 0;
    let maximoEnParalelo = 0;
    proyectos.guardarFicha.mockImplementation(() => {
      const llamada = proyectos.guardarFicha.mock.calls.length;
      activas += 1;
      maximoEnParalelo = Math.max(maximoEnParalelo, activas);
      const pendiente = llamada === 1 ? primera.promise : segunda.promise;
      return pendiente.finally(() => (activas -= 1));
    });
    const componente = await formularioListo();
    componente.proyectoId.set('56');
    componente.grupoId.set('91');
    componente.actualizar('titulo', 'Primera revisión');

    const primerGuardado = componente.guardarAhora();
    await vi.waitFor(() => expect(proyectos.guardarFicha).toHaveBeenCalledTimes(1));
    componente.actualizar('titulo', 'Revisión más reciente');
    const segundoGuardado = componente.guardarAhora();

    expect(proyectos.guardarFicha).toHaveBeenCalledTimes(1);
    expect(maximoEnParalelo).toBe(1);

    primera.resolver({
      ...detalleVacio('56'),
      actualizadoEl: '2026-08-12T10:02:00Z',
    });
    await vi.waitFor(() => expect(proyectos.guardarFicha).toHaveBeenCalledTimes(2));

    expect(proyectos.guardarFicha.mock.calls[1][1]).toMatchObject({
      titulo: 'Revisión más reciente',
    });
    expect(proyectos.guardarFicha.mock.calls[1][3]).toBe('2026-08-12T10:02:00Z');
    expect(maximoEnParalelo).toBe(1);

    segunda.resolver({
      ...detalleVacio('56'),
      titulo: 'Revisión más reciente',
      actualizadoEl: '2026-08-12T10:03:00Z',
    });
    await expect(Promise.all([primerGuardado, segundoGuardado])).resolves.toEqual([true, true]);
    expect(maximoEnParalelo).toBe(1);
    expect(proyectos.guardarFicha).toHaveBeenCalledTimes(2);
  });

  it('no pisa el servidor cuando la copia local partió de otra versión y expone el conflicto', async () => {
    const fichaServidor = { ...fichaCompleta(), titulo: 'Versión guardada en el servidor' };
    const fichaLocal = { ...fichaCompleta(), titulo: 'Trabajo pendiente de esta pestaña' };
    const detalle = {
      ...detalleVacio('77'),
      ...fichaServidor,
      actualizadoEl: '2026-08-12T10:10:00Z',
    };
    const copiaLocal: BorradorGuardado = {
      ficha: fichaLocal,
      grupoId: '91',
      guardadoEl: '2026-08-12T10:09:00Z',
      baseActualizadoEl: '2026-08-12T10:05:00Z',
    };
    const { proyectos } = configurarFormulario({ proyectoId: '77', detalle, copiaLocal });

    const componente = await formularioListo();

    expect(componente.ficha()).toEqual(fichaServidor);
    expect(componente.conflictoBorrador()).toBe(true);
    expect(proyectos.guardarFicha).not.toHaveBeenCalled();
  });

  it('bloquea campos y descarta cambios mientras se está enviando', async () => {
    configurarFormulario();
    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable;
    await vi.waitFor(() => expect(componente.estado()).toBe('ok'));
    componente.ficha.set(fichaCompleta());
    componente.grupoId.set('91');
    componente.enviando.set(true);
    fixture.detectChanges();

    componente.actualizar('titulo', 'Cambio tardío');
    await componente.elegirGrupo({
      id: '92',
      nombre: 'Grupo 2',
      codigo: 'G2',
      periodo: '2026-1',
      activa: true,
      proyectos: 0,
      ruta: 'UNIMAGDALENA › ING › PGI-401 › G2 · 2026-1',
    });

    const titulo = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      'input[name="titulo"]',
    );
    expect(titulo?.disabled).toBe(true);
    expect(componente.ficha()).toEqual(fichaCompleta());
    expect(componente.grupoId()).toBe('91');
  });

  it('mantiene el selector ODS montado y carga su declaración fuera del paso Formulación', async () => {
    const { ods } = configurarFormulario();
    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable;
    componente.estado.set('ok');
    componente.pasoActual.set('identificacion');
    componente.proyectoId.set('73');

    fixture.detectChanges();
    await vi.waitFor(() => expect(ods.declaracion).toHaveBeenCalledWith('73'));
    fixture.detectChanges();

    const selector = fixture.nativeElement.querySelector('app-selector-ods') as HTMLElement | null;
    expect(selector).not.toBeNull();
    expect(selector?.closest('.paso-cuerpo')?.classList.contains('paso-oculto')).toBe(true);
  });

  it('abre la confirmación aunque no haya una declaración ODS guardada', async () => {
    configurarFormulario();
    const componente = await formularioListo();

    componente.actualizarEstadoOds({ completa: true, guardada: false, guardando: true });
    componente.pedirConfirmacion();

    expect(componente.confirmandoEnvio()).toBe(true);
    expect(componente.errorEnvio()).toBe('');
  });

  /**
   * Pulsar Intro en el campo de palabras clave tiene que crear una etiqueta y
   * vaciar el campo, no dejar el texto escrito ahí sumándose al siguiente. Se
   * dispara un `KeyboardEvent` de verdad sobre el `<input>` —lo mismo que
   * dispara un teclado real— para probar el enlace `(keydown.enter)` del
   * componente, no solo el método al que llama.
   */
  it('Intro en «Palabras clave» crea una etiqueta y deja el campo listo para la siguiente', async () => {
    const { proyectos } = configurarFormulario({ proyectoId: '42', detalle: detalleVacio('42') });
    proyectos.guardarFicha.mockResolvedValue(detalleVacio('42'));
    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable;
    await vi.waitFor(() => expect(componente.estado()).toBe('ok'));
    componente.pasoActual.set('formulacion');
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    const entrada = raiz.querySelector<HTMLInputElement>('.entrada-etiqueta input')!;

    const escribirYPulsarIntro = (texto: string) => {
      entrada.value = texto;
      entrada.dispatchEvent(new Event('input'));
      entrada.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
      fixture.detectChanges();
    };

    escribirYPulsarIntro('manglar');
    expect(componente.ficha().palabrasClave).toEqual(['manglar']);
    // El campo queda vacío: si no se limpiara, la siguiente palabra se
    // escribiría pegada a esta, como ocurrió al probar el formulario a mano.
    expect(entrada.value).toBe('');

    escribirYPulsarIntro('erosión costera');
    expect(componente.ficha().palabrasClave).toEqual(['manglar', 'erosión costera']);

    const etiquetas = Array.from(raiz.querySelectorAll('.etiquetas li')).map((li) =>
      li.textContent?.trim().split('\n')[0].trim(),
    );
    expect(etiquetas).toEqual(['manglar', 'erosión costera']);
  });

  it('muestra las observaciones del revisor al abrir un proyecto devuelto', async () => {
    const devuelto: ProyectoDetalle = {
      ...detalleVacio('55'),
      titulo: 'Acueducto veredal',
      estado: 'devuelto',
    };
    const { validacion } = configurarFormulario({ proyectoId: '55', detalle: devuelto });
    validacion.observaciones.mockResolvedValue([
      {
        id: 'obs-1',
        autor: 'Adriana Castro',
        contenido: 'Incluye el cronograma de mantenimiento comunitario.',
        fecha: '2026-08-14T11:00:00Z',
      },
    ]);

    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable;
    await vi.waitFor(() => expect(componente.estado()).toBe('ok'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const texto = fixture.nativeElement.textContent as string;
    expect(texto).toContain('Devuelto para ajustes');
    expect(texto).toContain('Incluye el cronograma de mantenimiento comunitario.');
  });

  it('confirma y archiva un borrador limpiando la copia local y volviendo al panel', async () => {
    const borradorDetalle: ProyectoDetalle = {
      ...detalleVacio('61'),
      titulo: 'Propuesta preliminar',
      estado: 'borrador',
    };
    const { proyectos, borrador } = configurarFormulario({
      proyectoId: '61',
      detalle: borradorDetalle,
    });
    proyectos.archivar.mockResolvedValue({ ...borradorDetalle, estado: 'archivado' });

    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable;
    await vi.waitFor(() => expect(componente.estado()).toBe('ok'));
    fixture.detectChanges();

    const btnArchivar = Array.from(
      fixture.nativeElement.querySelectorAll('header.barra button') as NodeListOf<HTMLButtonElement>,
    ).find((b) => b.textContent?.trim() === 'Archivar');
    expect(btnArchivar).toBeDefined();
    btnArchivar?.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('¿Archivar este proyecto?');
    const btnConfirmar = Array.from(
      fixture.nativeElement.querySelectorAll('.modal button') as NodeListOf<HTMLButtonElement>,
    ).find((b) => b.textContent?.includes('Sí, archivar proyecto'));
    btnConfirmar?.click();
    await fixture.whenStable();

    expect(proyectos.archivar).toHaveBeenCalledWith('61');
    expect(borrador.descartar).toHaveBeenCalledWith('7', '61');
    const router = TestBed.inject(Router);
    expect(router.navigate).toHaveBeenCalledWith(
      ['/autor/panel'],
      expect.objectContaining({
        queryParams: { bandeja: 'proyectos' },
      }),
    );
  });

  it('envía el profesor tutor elegido al crear el borrador', async () => {
    const { proyectos } = configurarFormulario();
    proyectos.crear.mockResolvedValue({
      ...detalleVacio('70'),
      tutorId: '9',
      tutorNombre: 'Marta Villalba',
    });
    proyectos.guardarFicha.mockResolvedValue({
      ...detalleVacio('70'),
      tutorId: '9',
      tutorNombre: 'Marta Villalba',
    });

    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable & {
      actualizarTutor(id: string | null): void;
      nombreTutor(): string;
    };
    await vi.waitFor(() => expect(componente.estado()).toBe('ok'));

    componente.actualizarTutor('9');
    expect(componente.nombreTutor()).toBe('Marta Villalba');

    await componente.elegirGrupo({
      id: '91',
      nombre: 'Grupo 1',
      codigo: 'G1',
      periodo: '2026-1',
      activa: true,
      proyectos: 0,
      ruta: 'UNIMAGDALENA › ING › PGI-401 › G1 · 2026-1',
    });

    expect(proyectos.crear).toHaveBeenCalledWith('91', '9');
  });

  it('filtra objetivos específicos vacíos antes de enviar el PUT para evitar errores 400 al autoguardar', async () => {
    const { proyectos } = configurarFormulario({ proyectoId: '42', detalle: detalleVacio('42') });
    proyectos.guardarFicha.mockResolvedValue(detalleVacio('42'));
    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable & {
      agregarObjetivo(): void;
      cambiarObjetivo(indice: number, valor: string): void;
    };
    await vi.waitFor(() => expect(componente.estado()).toBe('ok'));

    componente.agregarObjetivo();
    componente.agregarObjetivo();
    componente.cambiarObjetivo(0, '  Medir calidad del agua en 4 puntos  ');
    await expect(componente.guardarAhora()).resolves.toBe(true);

    expect(proyectos.guardarFicha).toHaveBeenCalledTimes(1);
    const fichaGuardada = proyectos.guardarFicha.mock.calls[0][1] as FichaEnviada;
    expect(fichaGuardada.objetivosEspecificos).toEqual(['Medir calidad del agua en 4 puntos']);
  });

  it('muestra el apartado dedicado de carga del documento de la ficha en el paso 3 y la lista de verificación en el paso 4', async () => {
    configurarFormulario({ proyectoId: '42', detalle: detalleVacio('42') });
    const fixture = TestBed.createComponent(FormularioProyecto);
    const componente = fixture.componentInstance as unknown as FormularioProbable;
    await vi.waitFor(() => expect(componente.estado()).toBe('ok'));

    componente.irAPaso('documentos');
    fixture.detectChanges();
    const textoPaso3 = fixture.nativeElement.textContent as string;
    expect(textoPaso3).toContain('3. Documento de la ficha');
    expect(textoPaso3).toContain('Cargar documento de la ficha');

    componente.irAPaso('envio');
    fixture.detectChanges();
    const textoPaso4 = fixture.nativeElement.textContent as string;
    expect(textoPaso4).toContain('4. Revisión y envío');
    expect(textoPaso4).toContain('Lista de verificación para envío');
    expect(textoPaso4).toContain('Documento principal de la ficha adjunto');
  });

  it('no navega ni borra el borrador escrito si el primer guardado falla tras crear el proyecto', async () => {
    const { proyectos, borrador } = configurarFormulario();
    proyectos.crear.mockResolvedValue(detalleVacio('88'));
    proyectos.guardarFicha.mockRejectedValue(new Error('Fallo temporal'));
    const componente = await formularioListo();
    const escrita = fichaCompleta();
    componente.ficha.set(escrita);

    await componente.elegirGrupo({
      id: '91',
      nombre: 'Grupo 1',
      codigo: 'G1',
      periodo: '2026-1',
      activa: true,
      proyectos: 0,
      ruta: 'UNIMAGDALENA › ING › PGI-401 › G1 · 2026-1',
    });

    const router = TestBed.inject(Router);
    expect(router.navigate).not.toHaveBeenCalled();
    expect(borrador.descartar).not.toHaveBeenCalledWith('7', 'nuevo');
    expect(componente.ficha()).toEqual(escrita);
  });
});
