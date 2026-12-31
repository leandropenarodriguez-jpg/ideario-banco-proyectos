import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { SesionService } from '../../../core/auth/sesion.service';
import { mensajeDeError } from '../../../core/data/api';
import {
  AdjuntosService,
  TAMANO_MAXIMO_BYTES,
  TIPOS_ADMITIDOS,
} from '../../../core/data/adjuntos.service';
import { BorradorGuardado, BorradorLocal } from '../../../core/data/borrador-local';
import { CatalogosService, OpcionCatalogo } from '../../../core/data/catalogos.service';
import { FichaIncompleta, ProyectosService } from '../../../core/data/proyectos.service';
import { TaxonomiaService } from '../../../core/data/taxonomia.service';
import { TutoresService } from '../../../core/data/tutores.service';
import {
  AdjuntoProyecto,
  ArbolTaxonomia,
  ETIQUETA_ESTADO,
  EstadoProyecto,
  FichaEnviada,
  GrupoTaxonomia,
  MunicipioCatalogo,
  ProyectoDetalle,
  TutorDisponible,
} from '../../../core/models/modelos';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { ObservacionesDelProyecto } from './observaciones-del-proyecto';
import { ClavePaso, FaltantesDePaso, PASOS, agruparFaltantes, normalizarPaso } from './pasos';
import { SelectorDePunto } from './selector-de-punto';
import { SelectorGrupo } from './selector-grupo';
import { EstadoSelectorOds, SelectorOds } from './selector-ods';

type EstadoCarga = 'cargando' | 'ok' | 'error';
type EstadoGuardado = 'limpio' | 'pendiente' | 'guardando' | 'guardado' | 'fallido';

const RETARDO_AUTOGUARDADO_MS = 1200;

/**
 * Los identificadores viajan como número en las respuestas del backend y como
 * texto en los catálogos que alimentan los `select`. Comparar `1` con `'1'` da
 * falso, y el municipio guardado se quedaría sin seleccionar al reabrir el
 * borrador: se normaliza en la frontera, una sola vez, en vez de repetir la
 * conversión en cada comparación de la pantalla.
 */
function texto(valor: string | number | null | undefined): string | null {
  return valor === null || valor === undefined ? null : String(valor);
}

function periodoActualPorDefecto(): string {
  const ahora = new Date();
  const semestre = ahora.getMonth() < 6 ? 'I' : 'II';
  return `${ahora.getFullYear()}-${semestre}`;
}

/** Ficha vacía, base tanto para un proyecto nuevo como para reponer un borrador. */
function fichaVacia(): FichaEnviada {
  return {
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
    ano: new Date().getFullYear(),
    autorizaPublicacion: false,
    ubicaciones: [],
    comunidad: null,
    aliadoComunitario: null,
    beneficiarios: null,
    periodoAcademico: periodoActualPorDefecto(),
    coautores: null,
  };
}

/**
 * Formulario de proyecto en seis pasos (Planeación §7).
 *
 * <p>Tres decisiones gobiernan la pantalla. El avance nunca se bloquea, porque
 * un borrador incompleto es válido y encerrar al autor en el paso 1 le impide
 * trabajar como quiera. El guardado es automático y dice la hora real de la
 * última escritura, no un «guardado» perpetuo. Y la validación solo ocurre al
 * enviar, agrupada por paso y navegable, porque enviar es lo único
 * irreversible.
 */
@Component({
  selector: 'app-formulario-proyecto',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:keydown.escape)': 'cerrarModalesConEscape()',
  },
  imports: [
    FormsModule,
    EstadoBadge,
    EstadoError,
    Icono,
    Skeleton,
    ObservacionesDelProyecto,
    SelectorDePunto,
    SelectorGrupo,
    SelectorOds,
  ],
  templateUrl: './formulario-proyecto.html',
  styleUrl: './formulario-proyecto.scss',
})
export class FormularioProyecto {
  private readonly proyectos = inject(ProyectosService);
  private readonly adjuntos = inject(AdjuntosService);
  private readonly catalogos = inject(CatalogosService);
  private readonly taxonomiaService = inject(TaxonomiaService);
  private readonly tutoresService = inject(TutoresService, { optional: true });
  private readonly borradorLocal = inject(BorradorLocal);
  private readonly sesion = inject(SesionService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly pasos = PASOS;
  protected readonly tiposAdmitidos = TIPOS_ADMITIDOS.join(', ');
  protected readonly tamanoMaximoMb = Math.round(TAMANO_MAXIMO_BYTES / 1024 / 1024);

  protected readonly estado = signal<EstadoCarga>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly pasoActual = signal<ClavePaso>('identificacion');

  protected readonly proyectoId = signal<string | null>(null);
  protected readonly estadoProyecto = signal<EstadoProyecto>('borrador');
  protected readonly grupoId = signal<string | null>(null);
  protected readonly rutaGrupo = signal('');
  protected readonly tutorNombre = signal<string | null>(null);
  protected readonly creandoProyecto = signal(false);
  protected readonly errorGrupo = signal('');

  protected readonly ficha = signal<FichaEnviada>(fichaVacia());
  protected readonly listaAdjuntos = signal<AdjuntoProyecto[]>([]);

  protected readonly categorias = signal<OpcionCatalogo[]>([]);
  protected readonly tipos = signal<OpcionCatalogo[]>([]);
  protected readonly municipios = signal<MunicipioCatalogo[]>([]);
  protected readonly tutores = signal<TutorDisponible[]>([]);
  protected readonly catalogosCaidos = signal(false);
  protected readonly municipiosCaidos = signal(false);
  /**
   * Solo para reconstruir la ruta del grupo en el resumen (más abajo). El
   * selector de grupo resuelve la suya propia al montarse; aquí hace falta
   * un árbol propio porque el paso de revisión puede abrirse sin haber
   * pasado por «Identificación» en esta sesión —el borrador reabre en el
   * paso donde se dejó— y entonces nadie emitió la ruta todavía.
   */
  protected readonly arbolGrupos = signal<ArbolTaxonomia | null>(null);

  protected readonly guardado = signal<EstadoGuardado>('limpio');
  protected readonly guardadoEl = signal<string | null>(null);
  protected readonly copiaLocalDisponible = signal(false);
  protected readonly errorGuardado = signal('');
  protected readonly conflictoBorrador = signal(false);

  protected readonly subiendo = signal(false);
  protected readonly progresoSubida = signal(0);
  protected readonly arrastrandoArchivo = signal(false);
  protected readonly errorAdjunto = signal('');
  protected readonly ajustandoVisibilidad = signal<string | null>(null);
  protected readonly descargandoAdjunto = signal<string | null>(null);

  protected readonly faltantes = signal<FaltantesDePaso[]>([]);
  protected readonly enviando = signal(false);
  protected readonly confirmandoEnvio = signal(false);
  protected readonly errorEnvio = signal('');

  protected readonly confirmandoArchivado = signal(false);
  protected readonly archivando = signal(false);
  protected readonly errorArchivado = signal('');

  private temporizador: ReturnType<typeof setTimeout> | null = null;
  private revisionFicha = 0;
  private ultimaRevisionGuardada = 0;
  private guardadoEnCurso: Promise<boolean> | null = null;
  private servidorActualizadoEl: string | null = null;
  private borradorEnConflicto: BorradorGuardado | null = null;
  private grupoConfirmadoId: string | null = null;
  private rutaGrupoConfirmada = '';

  /** Un proyecto que ya salió del control del autor solo se lee. */
  protected readonly soloLectura = computed(
    () => !['borrador', 'devuelto'].includes(this.estadoProyecto()),
  );
  protected readonly edicionBloqueada = computed(
    () => this.soloLectura() || this.enviando() || this.archivando(),
  );
  protected readonly esProfesor = computed(() => this.sesion.usuario()?.rol === 'profesor');
  protected readonly tutoresDisponibles = computed(() => {
    const propioId = texto(this.sesion.usuario()?.id);
    return this.tutores().filter((tutor) => texto(tutor.id) !== propioId);
  });
  protected readonly etiquetaEstado = computed(
    () => ETIQUETA_ESTADO[this.estadoProyecto()] ?? this.estadoProyecto(),
  );
  protected readonly puedeArchivar = computed(
    () =>
      this.proyectoId() !== null &&
      ['borrador', 'devuelto'].includes(this.estadoProyecto()),
  );

  protected readonly indicePasoActual = computed(
    () => PASOS.findIndex((paso) => paso.clave === this.pasoActual()) + 1,
  );

  protected readonly totalFaltantes = computed(() =>
    this.faltantes().reduce((suma, grupo) => suma + grupo.campos.length, 0),
  );

  protected readonly objetivos = computed(() => this.ficha().objetivosEspecificos);
  protected readonly palabras = computed(() => this.ficha().palabrasClave);
  protected readonly documentosPublicos = computed(
    () => this.listaAdjuntos().filter((adjunto) => adjunto.publico).length,
  );

  /** Lista plana de grupos activos para permitir crear el borrador en un clic desde cualquier paso. */
  protected readonly opcionesGrupoRapido = computed(() => {
    const arbol = this.arbolGrupos();
    if (!arbol) {
      return [] as Array<{ grupo: GrupoTaxonomia & { ruta: string }; etiqueta: string }>;
    }
    const lista: Array<{ grupo: GrupoTaxonomia & { ruta: string }; etiqueta: string }> = [];
    for (const universidad of arbol.universidades) {
      for (const facultad of universidad.facultades) {
        for (const asignatura of facultad.asignaturas) {
          for (const grupo of asignatura.grupos) {
            const ruta = [
              universidad.sigla,
              facultad.codigo,
              asignatura.codigo,
              `${grupo.codigo} · ${grupo.periodo}`,
            ]
              .filter(Boolean)
              .join(' › ');
            lista.push({
              grupo: { ...grupo, ruta },
              etiqueta: `${facultad.nombre} · ${asignatura.nombre} · ${grupo.nombre} (${grupo.periodo})`,
            });
          }
        }
      }
    }
    return lista;
  });

  /** Verificación en vivo antes del envío, espejo de las reglas mínimas del backend. */
  protected readonly requisitosEnvio = computed(() => {
    const f = this.ficha();
    const objetivosValidos = f.objetivosEspecificos.filter((o) => o.trim().length > 0).length;
    const palabrasValidas = f.palabrasClave.filter((p) => p.trim().length > 0).length;
    return [
      {
        clave: 'grupo',
        etiqueta: 'Grupo académico seleccionado',
        completo: Boolean(this.proyectoId() && this.grupoId()),
        paso: 'identificacion' as ClavePaso,
      },
      {
        clave: 'titulo',
        etiqueta: 'Título del proyecto',
        completo: Boolean(f.titulo?.trim()),
        paso: 'identificacion' as ClavePaso,
      },
      {
        clave: 'clasificacion',
        etiqueta: 'Tipo y categoría del proyecto',
        completo: Boolean(f.tipoId && f.categoriaId),
        paso: 'identificacion' as ClavePaso,
      },
      {
        clave: 'formulacion',
        etiqueta: 'Resumen, planteamiento, objetivo general y metodología',
        completo: Boolean(
          f.resumen?.trim() &&
            f.planteamientoProblema?.trim() &&
            f.objetivoGeneral?.trim() &&
            f.metodologia?.trim(),
        ),
        paso: 'formulacion' as ClavePaso,
      },
      {
        clave: 'objetivos',
        etiqueta: 'Al menos un objetivo específico',
        completo: objetivosValidos > 0,
        paso: 'formulacion' as ClavePaso,
      },
      {
        clave: 'palabras',
        etiqueta: 'Al menos una palabra clave',
        completo: palabrasValidas > 0,
        paso: 'formulacion' as ClavePaso,
      },
      {
        clave: 'documento',
        etiqueta: 'Documento principal de la ficha adjunto',
        completo: this.listaAdjuntos().length > 0,
        paso: 'documentos' as ClavePaso,
      },
      {
        clave: 'autorizacion',
        etiqueta: 'Autorización de publicación y tratamiento de datos',
        completo: Boolean(f.autorizaPublicacion),
        paso: 'envio' as ClavePaso,
      },
    ];
  });

  protected readonly requisitosPendientes = computed(() =>
    this.requisitosEnvio().filter((item) => !item.completo),
  );

  constructor() {
    void this.iniciar();
  }

  // ----- Carga ------------------------------------------------------------

  private async iniciar(): Promise<void> {
    this.estado.set('cargando');
    const id = this.ruta.snapshot.paramMap.get('id');
    try {
      await Promise.all([
        this.cargarCatalogos(),
        this.cargarMunicipios(),
        this.cargarArbolGrupos(),
        this.cargarTutores(),
      ]);
      if (id) {
        await this.cargarProyecto(id);
      } else {
        this.reponerBorradorLocal('nuevo');
        this.aplicarTutorPorDefectoDeSesion();
      }
      this.estado.set('ok');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  private async cargarCatalogos(): Promise<void> {
    try {
      const [categorias, tipos] = await Promise.all([
        this.catalogos.categorias(),
        this.catalogos.tiposDeProyecto(),
      ]);
      this.categorias.set(categorias);
      this.tipos.set(tipos);
    } catch {
      // El backend todavía no publica estos catálogos. Se avisa en la pantalla
      // en vez de inventar una lista que luego el envío rechazaría.
      this.catalogosCaidos.set(true);
    }
  }

  private async cargarArbolGrupos(): Promise<void> {
    try {
      this.arbolGrupos.set(await this.taxonomiaService.obtenerArbol(false));
    } catch {
      // El resumen cae de vuelta a mostrar solo el id; no bloquea el envío.
      this.arbolGrupos.set(null);
    }
  }

  private async cargarTutores(): Promise<void> {
    if (!this.tutoresService) {
      return;
    }
    try {
      const lista = await this.tutoresService.listar();
      this.tutores.set(
        lista.map((tutor) => ({
          ...tutor,
          id: texto(tutor.id) ?? '',
        })),
      );
    } catch {
      this.tutores.set([]);
    }
  }

  private aplicarTutorPorDefectoDeSesion(): void {
    const usuario = this.sesion.usuario();
    if (!usuario || usuario.rol !== 'estudiante' || this.ficha().tutorId) {
      return;
    }
    const tutorSesion = texto(usuario.tutorId);
    if (!tutorSesion) {
      return;
    }
    const encontrado = this.tutoresDisponibles().find((tutor) => tutor.id === tutorSesion);
    if (!encontrado) {
      return;
    }
    this.ficha.update((actual) => ({ ...actual, tutorId: encontrado.id }));
    this.tutorNombre.set(encontrado.nombre);
  }

  protected async cargarMunicipios(): Promise<void> {
    try {
      this.municipios.set(await this.taxonomiaService.obtenerMunicipios());
      this.municipiosCaidos.set(false);
    } catch {
      this.municipios.set([]);
      this.municipiosCaidos.set(true);
    }
  }

  private async cargarProyecto(id: string): Promise<void> {
    const detalle = await this.proyectos.detalle(id);
    this.aplicarDetalle(detalle);
    this.listaAdjuntos.set(await this.adjuntos.listar(id));
    this.reponerBorradorLocal(id);
  }

  private aplicarDetalle(detalle: ProyectoDetalle): void {
    this.proyectoId.set(detalle.id);
    this.estadoProyecto.set(detalle.estado);
    this.pasoActual.set(normalizarPaso(detalle.pasoGuardado));
    this.grupoId.set(detalle.grupoId);
    this.grupoConfirmadoId = detalle.grupoId;
    this.tutorNombre.set(detalle.tutorNombre ?? null);
    this.servidorActualizadoEl = detalle.actualizadoEl ?? detalle.creadoEl;
    const fichaBase: FichaEnviada = {
      titulo: detalle.titulo,
      categoriaId: detalle.categoriaId,
      tipoId: detalle.tipoId,
      municipioId: texto(detalle.municipioId),
      resumen: detalle.resumen,
      planteamientoProblema: detalle.planteamientoProblema,
      justificacion: detalle.justificacion,
      objetivoGeneral: detalle.objetivoGeneral,
      objetivosEspecificos: detalle.objetivosEspecificos ?? [],
      metodologia: detalle.metodologia,
      impacto: detalle.impacto,
      palabrasClave: detalle.palabrasClave ?? [],
      ano: detalle.ano,
      autorizaPublicacion: detalle.autorizaPublicacion,
      ubicaciones: (detalle.ubicaciones ?? []).map((ubicacion) => ({
        ...ubicacion,
        municipioId: texto(ubicacion.municipioId) ?? '',
      })),
      ...(detalle.comunidad !== undefined ? { comunidad: detalle.comunidad } : {}),
      ...(detalle.aliadoComunitario !== undefined
        ? { aliadoComunitario: detalle.aliadoComunitario }
        : {}),
      ...(detalle.beneficiarios !== undefined ? { beneficiarios: detalle.beneficiarios } : {}),
      ...(detalle.periodoAcademico !== undefined
        ? { periodoAcademico: detalle.periodoAcademico }
        : {}),
      ...(detalle.coautores !== undefined ? { coautores: detalle.coautores } : {}),
    };
    const tutorId = texto(detalle.tutorId);
    this.ficha.set(tutorId ? { ...fichaBase, tutorId } : fichaBase);
  }

  private reponerBorradorLocal(clave: string): void {
    const autorId = this.sesion.usuario()?.id;
    if (!autorId) {
      return;
    }
    const local = this.borradorLocal.leer(autorId, clave);
    if (!local) {
      return;
    }
    if (clave !== 'nuevo' && this.soloLectura()) {
      this.borradorLocal.descartar(autorId, clave);
      return;
    }
    if (
      clave !== 'nuevo' &&
      local.baseActualizadoEl !== null &&
      this.servidorActualizadoEl !== null &&
      local.baseActualizadoEl !== this.servidorActualizadoEl
    ) {
      this.borradorEnConflicto = local;
      this.conflictoBorrador.set(true);
      return;
    }
    this.aplicarBorrador(local);
    if (clave !== 'nuevo') {
      this.programarGuardado();
    }
  }

  private aplicarBorrador(local: BorradorGuardado): void {
    // Sobre la ficha vacía y no en su lugar: una copia local guardada antes de
    // que existiera un campo no lo trae, y asignarla tal cual dejaría ese campo
    // en `undefined` con el tipo diciendo que es una lista. La pantalla
    // reventaría al leerlo, y solo para quien tuviera un borrador viejo.
    this.ficha.set({ ...fichaVacia(), ...local.ficha });
    if (local.grupoId) {
      this.grupoId.set(local.grupoId);
    }
    this.guardadoEl.set(local.guardadoEl);
    this.copiaLocalDisponible.set(true);
    this.guardado.set('pendiente');
  }

  protected recuperarCopiaLocal(): void {
    if (this.borradorEnConflicto) {
      this.aplicarBorrador(this.borradorEnConflicto);
      this.borradorEnConflicto = null;
      this.conflictoBorrador.set(false);
      this.programarGuardado();
    }
  }

  protected conservarVersionServidor(): void {
    const autorId = this.sesion.usuario()?.id;
    const id = this.proyectoId();
    if (autorId && id) {
      this.borradorLocal.descartar(autorId, id);
    }
    this.borradorEnConflicto = null;
    this.conflictoBorrador.set(false);
  }

  // ----- Edición de campos ------------------------------------------------

  protected actualizar<C extends keyof FichaEnviada>(campo: C, valor: FichaEnviada[C]): void {
    if (this.edicionBloqueada()) {
      return;
    }
    this.ficha.update((actual) => ({ ...actual, [campo]: valor }));
    this.programarGuardado();
  }

  protected actualizarNumero(campo: 'ano' | 'beneficiarios', valor: unknown): void {
    if (valor === '' || valor === null || valor === undefined) {
      this.actualizar(campo, null);
      return;
    }
    const numero = Number(valor);
    this.actualizar(campo, Number.isFinite(numero) ? Math.trunc(numero) : null);
  }

  protected actualizarTutor(valor: string | null): void {
    if (this.edicionBloqueada()) {
      return;
    }
    const normalizado = texto(valor);
    this.ficha.update((actual) => ({ ...actual, tutorId: normalizado }));
    const elegido = this.tutores().find((tutor) => tutor.id === normalizado);
    this.tutorNombre.set(elegido?.nombre ?? null);
    this.programarGuardado();
  }

  protected agregarObjetivo(): void {
    if (this.edicionBloqueada()) {
      return;
    }
    // Añade el renglón vacío en pantalla sin disparar un PUT con cadena en blanco.
    this.ficha.update((actual) => ({
      ...actual,
      objetivosEspecificos: [...actual.objetivosEspecificos, ''],
    }));
  }

  protected cambiarObjetivo(indice: number, valor: string): void {
    const copia = [...this.objetivos()];
    copia[indice] = valor;
    this.actualizar('objetivosEspecificos', copia);
  }

  protected quitarObjetivo(indice: number): void {
    this.actualizar(
      'objetivosEspecificos',
      this.objetivos().filter((_, posicion) => posicion !== indice),
    );
  }

  protected agregarPalabra(entrada: HTMLInputElement): void {
    const valor = entrada.value.trim();
    if (!valor || this.palabras().includes(valor)) {
      entrada.value = '';
      return;
    }
    this.actualizar('palabrasClave', [...this.palabras(), valor]);
    entrada.value = '';
  }

  protected quitarPalabra(palabra: string): void {
    this.actualizar(
      'palabrasClave',
      this.palabras().filter((actual) => actual !== palabra),
    );
  }

  protected async elegirGrupoRapido(grupoIdSeleccionado: string): Promise<void> {
    const opcion = this.opcionesGrupoRapido().find((o) => o.grupo.id === grupoIdSeleccionado);
    if (!opcion) {
      return;
    }
    await this.elegirGrupo(opcion.grupo);
  }

  protected async elegirGrupo(grupo: GrupoTaxonomia & { ruta: string }): Promise<void> {
    if (this.edicionBloqueada() || this.creandoProyecto()) {
      return;
    }
    this.grupoId.set(grupo.id);
    this.rutaGrupo.set(grupo.ruta);
    this.errorGrupo.set('');

    // El proyecto no existe hasta que hay grupo: el backend lo exige al crear.
    if (!this.proyectoId()) {
      this.creandoProyecto.set(true);
      try {
        const tutorElegido = this.ficha().tutorId;
        const creado = tutorElegido
          ? await this.proyectos.crear(grupo.id, tutorElegido)
          : await this.proyectos.crear(grupo.id);
        // El alta devuelve un cascarón vacío. La ficha que el autor escribió
        // sigue siendo la autoridad hasta que el PUT la confirme.
        this.proyectoId.set(creado.id);
        this.estadoProyecto.set(creado.estado);
        this.grupoId.set(grupo.id);
        this.tutorNombre.set(creado.tutorNombre ?? this.tutorNombre());
        this.servidorActualizadoEl = creado.actualizadoEl ?? creado.creadoEl;
        this.programarGuardado();
        const fichaGuardada = await this.guardarAhora();
        const autorId = this.sesion.usuario()?.id;
        if (fichaGuardada) {
          if (autorId) {
            this.borradorLocal.descartar(autorId, 'nuevo');
          }
          void this.router.navigate(['/autor/proyectos', creado.id, 'editar'], {
            replaceUrl: true,
          });
        } else {
          this.actualizarBaseDeCopiaLocal(creado.id);
          this.errorGrupo.set(
            'El borrador se creó, pero los datos escritos todavía no se guardaron en el servidor. Pulsa «Reintentar guardado».',
          );
        }
      } catch (error) {
        this.errorGrupo.set(mensajeDeError(error));
        this.guardado.set('fallido');
        return;
      } finally {
        this.creandoProyecto.set(false);
      }
    } else {
      this.programarGuardado();
    }
  }

  protected resolverRutaGrupo(ruta: string): void {
    this.rutaGrupo.set(ruta);
    if (this.grupoId() === this.grupoConfirmadoId) {
      this.rutaGrupoConfirmada = ruta;
    }
  }

  // ----- Guardado automático ----------------------------------------------

  private fichaParaGuardar(ficha: FichaEnviada): FichaEnviada {
    const objetivosLimpios = ficha.objetivosEspecificos
      .map((item) => item.trim())
      .filter((item) => item.length > 0);
    const palabrasLimpias = ficha.palabrasClave
      .map((item) => item.trim())
      .filter((item) => item.length > 0);
    const cambioObjetivos =
      objetivosLimpios.length !== ficha.objetivosEspecificos.length ||
      objetivosLimpios.some((item, i) => item !== ficha.objetivosEspecificos[i]);
    const cambioPalabras =
      palabrasLimpias.length !== ficha.palabrasClave.length ||
      palabrasLimpias.some((item, i) => item !== ficha.palabrasClave[i]);
    if (!cambioObjetivos && !cambioPalabras) {
      return ficha;
    }
    return {
      ...ficha,
      objetivosEspecificos: objetivosLimpios,
      palabrasClave: palabrasLimpias,
    };
  }

  private programarGuardado(): void {
    this.revisionFicha += 1;
    this.guardado.set('pendiente');
    this.errorGuardado.set('');
    const autorId = this.sesion.usuario()?.id;
    const marca = autorId
      ? this.borradorLocal.guardar(
          autorId,
          this.proyectoId() ?? 'nuevo',
          this.ficha(),
          this.grupoId(),
          this.servidorActualizadoEl,
        )
      : null;
    this.guardadoEl.set(marca);
    this.copiaLocalDisponible.set(marca !== null);
    if (this.temporizador) {
      clearTimeout(this.temporizador);
    }
    this.temporizador = setTimeout(() => void this.guardarAhora(), RETARDO_AUTOGUARDADO_MS);
  }

  protected async guardarAhora(): Promise<boolean> {
    if (this.temporizador) {
      clearTimeout(this.temporizador);
      this.temporizador = null;
    }
    const id = this.proyectoId();
    if (!id || this.soloLectura()) {
      return false;
    }

    const peticion = this.guardadoEnCurso ?? this.persistirPendientes(id);
    this.guardadoEnCurso = peticion;
    try {
      return await peticion;
    } finally {
      if (this.guardadoEnCurso === peticion) {
        this.guardadoEnCurso = null;
      }
    }
  }

  private async persistirPendientes(id: string): Promise<boolean> {
    while (this.ultimaRevisionGuardada < this.revisionFicha) {
      const revision = this.revisionFicha;
      this.guardado.set('guardando');
      const correcto = await this.persistirRevision(
        id,
        this.fichaParaGuardar(this.ficha()),
        this.grupoId(),
        revision,
      );
      if (!correcto) {
        return false;
      }
    }
    return true;
  }

  private async persistirRevision(
    id: string,
    ficha: FichaEnviada,
    grupoId: string | null,
    revision: number,
  ): Promise<boolean> {
    try {
      // El paso se lee **ahora** y no viene con la revisión, al revés que la
      // ficha. El contenido se guarda por versiones porque dos ediciones
      // seguidas pueden solaparse y hay que respetar el orden; el marcador no
      // tiene orden que respetar: donde está el autor es donde está, y mandar el
      // paso de una revisión anterior lo dejaría apuntando a la pantalla que ya
      // abandonó.
      const actualizado = await this.proyectos.guardarFicha(
        id,
        ficha,
        grupoId,
        this.servidorActualizadoEl,
        this.pasoActual(),
      );
      this.servidorActualizadoEl = actualizado.actualizadoEl ?? this.servidorActualizadoEl;
      this.grupoConfirmadoId = actualizado.grupoId;
      if (grupoId === actualizado.grupoId) {
        this.rutaGrupoConfirmada = this.rutaGrupo();
      }
      this.ultimaRevisionGuardada = Math.max(this.ultimaRevisionGuardada, revision);
      this.errorGuardado.set('');
      if (revision === this.revisionFicha) {
        this.guardadoEl.set(new Date().toISOString());
        this.guardado.set('guardado');
        const autorId = this.sesion.usuario()?.id;
        if (autorId) {
          this.borradorLocal.descartar(autorId, id);
        }
        this.copiaLocalDisponible.set(false);
      } else {
        this.guardado.set('pendiente');
        this.actualizarBaseDeCopiaLocal(id);
      }
      return true;
    } catch (error) {
      const mensaje = mensajeDeError(error);
      this.errorGuardado.set(mensaje);
      if (
        error instanceof HttpErrorResponse &&
        error.status === 422 &&
        mensaje.toLocaleLowerCase('es').includes('grupo académico')
      ) {
        this.grupoId.set(this.grupoConfirmadoId);
        this.rutaGrupo.set(this.rutaGrupoConfirmada);
        this.errorGrupo.set(mensaje);
        this.programarGuardado();
      }
      if (revision === this.revisionFicha) {
        this.guardado.set('fallido');
      }
      return false;
    }
  }

  private actualizarBaseDeCopiaLocal(id: string): void {
    const autorId = this.sesion.usuario()?.id;
    if (!autorId) {
      return;
    }
    const marca = this.borradorLocal.guardar(
      autorId,
      id,
      this.ficha(),
      this.grupoId(),
      this.servidorActualizadoEl,
    );
    this.guardadoEl.set(marca);
    this.copiaLocalDisponible.set(marca !== null);
  }

  /** Texto honesto del estado de guardado; nunca dice «guardado» si no lo está. */
  protected leyendaGuardado(): string {
    switch (this.guardado()) {
      case 'guardando':
        return 'Guardando…';
      case 'pendiente':
        return 'Cambios sin guardar';
      case 'fallido':
        return this.copiaLocalDisponible()
          ? 'No se pudo guardar en el servidor · copia local a salvo'
          : 'No se pudo guardar · mantén esta pestaña abierta';
      case 'guardado': {
        const marca = this.guardadoEl();
        return marca ? `Guardado a las ${new Date(marca).toLocaleTimeString('es-CO')}` : 'Guardado';
      }
      default:
        return this.proyectoId() ? 'Sin cambios' : 'El borrador se crea al elegir el grupo';
    }
  }

  // ----- Documentos --------------------------------------------------------

  protected alArrastrarSobreZona(evento: DragEvent): void {
    evento.preventDefault();
    if (!this.edicionBloqueada() && this.proyectoId() && !this.subiendo()) {
      this.arrastrandoArchivo.set(true);
    }
  }

  protected alSalirDeZona(): void {
    this.arrastrandoArchivo.set(false);
  }

  protected async alSoltarArchivo(evento: DragEvent): Promise<void> {
    evento.preventDefault();
    this.arrastrandoArchivo.set(false);
    const archivos = Array.from(evento.dataTransfer?.files ?? []);
    if (!archivos.length) {
      return;
    }
    await this.subirListaDeArchivos(archivos);
  }

  protected async alElegirArchivo(evento: Event): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const archivos = Array.from(entrada.files ?? []);
    entrada.value = '';
    if (!archivos.length) {
      return;
    }
    await this.subirListaDeArchivos(archivos);
  }

  private async subirListaDeArchivos(archivos: File[]): Promise<void> {
    const id = this.proyectoId();
    if (!id || this.edicionBloqueada()) {
      this.errorAdjunto.set(
        'Primero selecciona tu grupo académico arriba para crear el borrador y poder subir documentos.',
      );
      return;
    }

    this.errorAdjunto.set('');
    for (const archivo of archivos) {
      if (archivo.size > TAMANO_MAXIMO_BYTES) {
        this.errorAdjunto.set(
          `«${archivo.name}» pesa más de ${this.tamanoMaximoMb} MB. Comprímelo o divídelo antes de subirlo.`,
        );
        continue;
      }
      const subido = await this.subirArchivoIndividual(id, archivo);
      if (!subido) {
        break;
      }
    }
  }

  private subirArchivoIndividual(id: string, archivo: File): Promise<boolean> {
    return new Promise((resolve) => {
      this.subiendo.set(true);
      this.progresoSubida.set(0);
      this.adjuntos.subir(id, archivo).subscribe({
        next: (progreso) => {
          this.progresoSubida.set(progreso.porcentaje);
          if (progreso.terminado) {
            this.listaAdjuntos.update((actuales) => [...actuales, progreso.terminado!]);
          }
        },
        error: (error: unknown) => {
          this.errorAdjunto.set(mensajeDeError(error));
          this.subiendo.set(false);
          resolve(false);
        },
        complete: () => {
          this.subiendo.set(false);
          resolve(true);
        },
      });
    });
  }

  protected async descargarAdjunto(adjunto: AdjuntoProyecto): Promise<void> {
    this.errorAdjunto.set('');
    this.descargandoAdjunto.set(adjunto.id);
    try {
      await this.adjuntos.descargar(adjunto);
    } catch (error) {
      this.errorAdjunto.set(mensajeDeError(error));
    } finally {
      this.descargandoAdjunto.set(null);
    }
  }

  protected async quitarAdjunto(adjunto: AdjuntoProyecto): Promise<void> {
    if (this.edicionBloqueada()) {
      return;
    }
    try {
      await this.adjuntos.eliminar(adjunto.id);
      this.listaAdjuntos.update((actuales) => actuales.filter((a) => a.id !== adjunto.id));
    } catch (error) {
      this.errorAdjunto.set(mensajeDeError(error));
    }
  }

  protected async cambiarVisibilidadAdjunto(
    adjunto: AdjuntoProyecto,
    publico: boolean,
  ): Promise<void> {
    if (this.edicionBloqueada()) {
      return;
    }
    this.errorAdjunto.set('');
    this.ajustandoVisibilidad.set(adjunto.id);
    try {
      const actualizado = await this.adjuntos.cambiarVisibilidad(adjunto.id, publico);
      this.listaAdjuntos.update((actuales) =>
        actuales.map((actual) => (actual.id === actualizado.id ? actualizado : actual)),
      );
    } catch (error) {
      this.errorAdjunto.set(mensajeDeError(error));
    } finally {
      this.ajustandoVisibilidad.set(null);
    }
  }

  protected pesoLegible(bytes: number): string {
    const kb = bytes / 1024;
    return kb < 1024 ? `${Math.round(kb)} kB` : `${(kb / 1024).toFixed(1)} MB`;
  }

  // ----- Envío -------------------------------------------------------------

  protected pedirConfirmacion(): void {
    this.errorEnvio.set('');
    this.confirmandoEnvio.set(true);
  }

  protected actualizarEstadoOds(estado: EstadoSelectorOds): void {
    void estado;
  }

  protected cancelarEnvio(): void {
    this.confirmandoEnvio.set(false);
  }

  protected async enviar(): Promise<void> {
    const id = this.proyectoId();
    if (!id) {
      return;
    }
    this.enviando.set(true);
    this.errorEnvio.set('');
    try {
      const fichaGuardada = await this.guardarAhora();
      if (!fichaGuardada) {
        this.errorEnvio.set(
          this.errorGuardado() ||
            'No se pudo guardar la última versión de la ficha. Inténtalo de nuevo.',
        );
        return;
      }
      const enviado = await this.proyectos.enviar(id);
      this.aplicarDetalle(enviado);
      this.faltantes.set([]);
      this.confirmandoEnvio.set(false);
      void this.router.navigate(['/autor/panel']);
    } catch (error) {
      this.confirmandoEnvio.set(false);
      if (error instanceof FichaIncompleta) {
        // La lista viene del backend con el nombre de cada campo: se agrupa por
        // paso y se enlaza, pero no se reescribe el mensaje.
        this.faltantes.set(agruparFaltantes(error.campos));
      } else {
        this.errorEnvio.set(mensajeDeError(error));
      }
    } finally {
      this.enviando.set(false);
    }
  }

  /**
   * Cambiar de paso **también se guarda**. Es el otro extremo de abrir el
   * borrador donde se dejó: sin esto, el marcador solo avanzaría cuando además
   * se escribiera algo, y quien recorre la ficha sin tocar nada volvería mañana
   * al primer paso.
   *
   * <p>Va por el autoguardado que ya existe y no por una llamada suya. Es la
   * misma fila del servidor y la misma comprobación de versión: un segundo
   * camino de escritura competiría con el primero y acabaría rechazando el
   * guardado por un conflicto que provocó el propio usuario navegando.
   *
   * <p>Con la edición bloqueada no se programa nada, y se mira la **misma**
   * condición que usa `actualizar`, no solo la de solo lectura. Cubre los dos
   * casos: un proyecto que ya salió del autor —el servidor rechazaría la
   * escritura, y dejar el indicador en «sin guardar» prometería un guardado que
   * no va a ocurrir— y el rato en que se está enviando, donde un guardado
   * programado saltaría con el proyecto ya en otro estado y respondería 409 sin
   * que el autor haya hecho nada raro.
   */
  protected irAPaso(paso: ClavePaso): void {
    const destino = normalizarPaso(paso);
    const cambia = this.pasoActual() !== destino;
    this.pasoActual.set(destino);
    window.scrollTo({ top: 0, behavior: 'smooth' });
    if (cambia && this.proyectoId() && !this.edicionBloqueada()) {
      this.programarGuardado();
    }
  }

  protected pasoSiguiente(): void {
    const indice = PASOS.findIndex((paso) => paso.clave === this.pasoActual());
    if (indice < PASOS.length - 1) {
      this.irAPaso(PASOS[indice + 1].clave);
    }
  }

  protected pasoAnterior(): void {
    const indice = PASOS.findIndex((paso) => paso.clave === this.pasoActual());
    if (indice > 0) {
      this.irAPaso(PASOS[indice - 1].clave);
    }
  }

  protected pedirArchivado(): void {
    if (!this.puedeArchivar() || this.archivando()) {
      return;
    }
    this.errorArchivado.set('');
    this.confirmandoArchivado.set(true);
  }

  protected cancelarArchivado(): void {
    if (this.archivando()) {
      return;
    }
    this.confirmandoArchivado.set(false);
    this.errorArchivado.set('');
  }

  protected cerrarModalesConEscape(): void {
    if (this.confirmandoArchivado()) {
      this.cancelarArchivado();
    } else if (this.confirmandoEnvio() && !this.enviando()) {
      this.confirmandoEnvio.set(false);
    }
  }

  protected async archivar(): Promise<void> {
    const id = this.proyectoId();
    if (!id || this.archivando()) {
      return;
    }
    if (this.temporizador) {
      clearTimeout(this.temporizador);
      this.temporizador = null;
    }
    const eraBorrador = this.estadoProyecto() === 'borrador';
    const titulo = this.ficha().titulo?.trim() || 'Proyecto sin título';

    this.archivando.set(true);
    this.errorArchivado.set('');
    try {
      const archivado = await this.proyectos.archivar(id);
      this.aplicarDetalle(archivado);
      const autorId = this.sesion.usuario()?.id;
      if (autorId) {
        this.borradorLocal.descartar(autorId, id);
      }
      this.confirmandoArchivado.set(false);
      await this.router.navigate(['/autor/panel'], {
        queryParams: { bandeja: 'proyectos' },
        state: {
          avisoArchivado: eraBorrador
            ? `«${titulo}» quedó archivado. Liberaste un espacio de tu cupo de borradores y puedes consultarlo en Mis proyectos.`
            : `«${titulo}» quedó archivado. Conserva su historial en solo lectura dentro de Mis proyectos.`,
        },
      });
    } catch (error) {
      this.errorArchivado.set(mensajeDeError(error));
    } finally {
      this.archivando.set(false);
    }
  }

  protected volverAlPanel(): void {
    if (this.proyectoId() && this.estadoProyecto() === 'borrador') {
      void this.router.navigate(['/autor/panel'], { queryParams: { bandeja: 'borradores' } });
      return;
    }
    void this.router.navigate(['/autor/panel']);
  }

  protected nombreCategoria(): string {
    return this.categorias().find((c) => c.id === this.ficha().categoriaId)?.nombre ?? 'Sin definir';
  }

  protected nombreTipo(): string {
    return this.tipos().find((t) => t.id === this.ficha().tipoId)?.nombre ?? 'Sin definir';
  }

  protected nombreMunicipio(): string {
    return this.municipios().find((m) => m.id === this.ficha().municipioId)?.nombre ?? 'Sin definir';
  }

  protected nombreTutor(): string {
    const id = this.ficha().tutorId;
    if (id) {
      const encontrado = this.tutores().find((t) => t.id === id);
      if (encontrado) {
        return encontrado.nombre;
      }
    }
    return this.tutorNombre() ?? 'Sin tutor asignado';
  }

  /**
   * Respaldo de {@link rutaGrupo} para el resumen: recorre el árbol propio en
   * vez de depender de que `app-selector-grupo` haya llegado a montarse en
   * esta sesión. El formato es el mismo que arma ese componente, a propósito:
   * son la misma ruta y no pueden leerse distinto según cómo se haya llegado.
   */
  protected rutaGrupoDesdeArbol(): string {
    const buscado = this.grupoId();
    const arbol = this.arbolGrupos();
    if (!buscado || !arbol) {
      return '';
    }
    for (const universidad of arbol.universidades) {
      for (const facultad of universidad.facultades) {
        for (const asignatura of facultad.asignaturas) {
          const grupo = asignatura.grupos.find((actual) => actual.id === buscado);
          if (grupo) {
            return [
              universidad.sigla,
              facultad.codigo,
              asignatura.codigo,
              `${grupo.codigo} · ${grupo.periodo}`,
            ]
              .filter(Boolean)
              .join(' › ');
          }
        }
      }
    }
    return '';
  }
}
