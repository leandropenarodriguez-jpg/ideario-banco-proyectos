import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';

import { SesionService } from '../../../core/auth/sesion.service';
import { AnalisisService } from '../../../core/data/analisis.service';
import { mensajeDeError } from '../../../core/data/api';
import {
  AnalisisProyecto,
  ConfianzaDelAnalisis,
  ConfiguracionDeAnalisis,
  ModoDeAnalisis,
  DimensionDeRubrica,
  ResultadoDelAnalisis,
  ValoracionDeDimension,
} from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { EdicionDelAnalisis } from './edicion-del-analisis';
import { ETIQUETA_CONFIANZA, TITULO_DIMENSION, textoDeLaCita } from './titulos-de-rubrica';

/** Cada cuánto se pregunta por un análisis que está corriendo. */
const SONDEO_MS = 2000;

/** Techo del sondeo. Pasado esto se deja de preguntar y se ofrece recargar. */
const SONDEOS_MAXIMOS = 90;

/**
 * El análisis por IA de un proyecto (bloque 2.A).
 *
 * <p>Lo que esta pantalla tiene que dejar claro no es la valoración sino
 * **de dónde sale**. Cada hallazgo se muestra con su cita —un campo de la ficha
 * o un bloque del documento— porque eso es lo que permite comprobarlo, y sin
 * comprobación un análisis automático no se puede defender ante un autor. Una
 * dimensión sin material se dice *ausente* y no se rellena.
 *
 * <p>Se pide su propio dato en vez de recibirlo: el análisis es lento y llega
 * después que la ficha, así que atarlo a la carga del padre obligaría a
 * recargar la página entera para ver si ya terminó.
 */
@Component({
  selector: 'app-panel-analisis',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, Icono, Skeleton, EstadoVacio, EstadoError, EdicionDelAnalisis],
  templateUrl: './panel-analisis.html',
  styleUrl: './panel-analisis.scss',
})
export class PanelAnalisis {
  private readonly analisis = inject(AnalisisService);
  private readonly sesion = inject(SesionService);
  private readonly destruccion = inject(DestroyRef);

  /**
   * Solo el nivel superior ve el control del modo. Es para no ofrecer un botón
   * que respondería 403: quien autoriza es el backend, que además exige
   * reautenticación (DISENO.md §10 — el rol decide qué se dibuja, jamás qué se
   * permite).
   */
  protected readonly esNivelSuperior = this.sesion.esNivelSuperior;
  protected readonly cambiandoModo = signal(false);
  protected readonly guardandoModo = signal(false);
  protected readonly errorDelModo = signal('');
  protected modoElegido: ModoDeAnalisis = 'manual';
  protected password = '';

  readonly proyectoId = input.required<string>();

  protected readonly cargando = signal(true);
  protected readonly error = signal('');
  protected readonly lanzando = signal(false);
  protected readonly configuracion = signal<ConfiguracionDeAnalisis | null>(null);
  protected readonly vigente = signal<AnalisisProyecto | null>(null);

  private temporizador: ReturnType<typeof setTimeout> | null = null;
  private sondeos = 0;

  protected readonly enCurso = computed(() => {
    const estado = this.vigente()?.estado;
    return estado === 'pendiente' || estado === 'en_proceso';
  });

  /** Se está editando: el formulario sustituye a la lectura. */
  protected readonly editando = signal(false);
  protected readonly guardando = signal(false);
  protected readonly errorAlGuardar = signal('');

  /**
   * Mirando el original de la máquina en vez de la edición. Es lo único que
   * justifica guardar los dos: sin poder compararlos, conservar el original
   * sería un dato muerto en la base.
   */
  protected readonly viendoOriginal = signal(false);

  protected readonly rubrica = computed(() =>
    this.viendoOriginal()
      ? this.analisis.rubricaOriginalDe(this.vigente())
      : this.analisis.rubricaDe(this.vigente()),
  );

  protected readonly dimensiones = computed<ValoracionDeDimension[]>(
    () => this.rubrica()?.dimensiones ?? [],
  );

  /**
   * Se exige que la rúbrica haya podido interpretarse: sin ella el formulario no
   * tendría de dónde partir, y ofrecer «Corregir» sobre nada reventaría la ficha
   * entera del proyecto.
   */
  protected readonly sePuedeEditar = computed(
    () =>
      this.vigente()?.estado === 'completado' && !this.viendoOriginal() && this.rubrica() !== null,
  );

  /** Cuántas dimensiones el modelo no pudo juzgar. Es el dato que más dice. */
  protected readonly ausentes = computed(
    () => this.dimensiones().filter((d) => d.estado === 'AUSENTE').length,
  );

  protected readonly modoManual = computed(() => this.configuracion()?.modo === 'manual');

  /**
   * Ofrecer un botón que se sabe que va a fallar es peor que no ofrecerlo: el
   * administrador lo pulsa, espera, y recibe un análisis fallido que no puede
   * arreglar. Si falta el proveedor o el modo es manual, se explica y ya está.
   */
  protected readonly puedeLanzar = computed(
    () => !this.modoManual() && this.configuracion()?.motorDisponible === true,
  );

  constructor() {
    effect(() => {
      const id = this.proyectoId();
      if (id) {
        void this.cargar(id);
      }
    });

    // Un temporizador vivo tras destruir el componente seguiría pidiendo al
    // servidor por una pantalla que ya nadie mira.
    this.destruccion.onDestroy(() => this.detenerSondeo());
  }

  protected async cargar(proyectoId = this.proyectoId()): Promise<void> {
    this.cargando.set(true);
    this.error.set('');
    try {
      const [configuracion, vigente] = await Promise.all([
        this.analisis.configuracion(),
        this.buscarVigente(proyectoId),
      ]);
      this.configuracion.set(configuracion);
      this.vigente.set(vigente);
      this.programarSondeo(proyectoId);
    } catch (error) {
      this.error.set(mensajeDeError(error));
    } finally {
      this.cargando.set(false);
    }
  }

  protected async lanzar(): Promise<void> {
    this.lanzando.set(true);
    this.error.set('');
    try {
      await this.analisis.lanzar(this.proyectoId());
      this.sondeos = 0;
      // El lanzamiento devuelve 202 sin resultado; el estado se consulta ya.
      this.vigente.set(await this.buscarVigente(this.proyectoId()));
      this.programarSondeo(this.proyectoId());
    } catch (error) {
      this.error.set(mensajeDeError(error));
    } finally {
      this.lanzando.set(false);
    }
  }

  protected async guardarEdicion(edicion: ResultadoDelAnalisis): Promise<void> {
    const id = this.vigente()?.id;
    if (!id) {
      return;
    }
    this.guardando.set(true);
    this.errorAlGuardar.set('');
    try {
      this.vigente.set(await this.analisis.editar(id, edicion));
      this.editando.set(false);
    } catch (error) {
      // El formulario sigue abierto con lo escrito: cerrarlo por un fallo de red
      // haría perder el trabajo de quien lo redactó.
      this.errorAlGuardar.set(mensajeDeError(error));
    } finally {
      this.guardando.set(false);
    }
  }

  protected abrirCambioDeModo(): void {
    this.modoElegido = this.configuracion()?.modo ?? 'manual';
    this.password = '';
    this.errorDelModo.set('');
    this.cambiandoModo.set(true);
  }

  protected cerrarCambioDeModo(): void {
    this.cambiandoModo.set(false);
    // La contraseña no se queda en memoria más de lo que dura la operación.
    this.password = '';
  }

  /**
   * Encender el modo automático es entregar decisiones a una máquina, así que el
   * backend exige nivel superior <em>y</em> confirmar la contraseña. Aquí solo
   * se recoge y se manda; no se guarda en ningún sitio.
   */
  protected async guardarModo(): Promise<void> {
    if (!this.password) {
      this.errorDelModo.set('Confirma tu contraseña para cambiar el modo.');
      return;
    }
    this.guardandoModo.set(true);
    this.errorDelModo.set('');
    try {
      this.configuracion.set(await this.analisis.cambiarModo(this.modoElegido, this.password));
      this.cerrarCambioDeModo();
    } catch (error) {
      this.errorDelModo.set(mensajeDeError(error));
    } finally {
      this.guardandoModo.set(false);
      this.password = '';
    }
  }

  protected etiquetaDelModo(modo: ModoDeAnalisis | undefined): string {
    switch (modo) {
      case 'automatico':
        return 'Automático: la IA analiza y decide';
      case 'semiautomatico':
        return 'Semiautomático: la IA analiza, decide una persona';
      default:
        return 'Manual: la IA está apagada';
    }
  }

  protected titulo(dimension: DimensionDeRubrica): string {
    return TITULO_DIMENSION[dimension] ?? dimension;
  }

  protected confianza(valor: ConfianzaDelAnalisis): string {
    return ETIQUETA_CONFIANZA[valor] ?? valor;
  }

  /** Ver {@link textoDeLaCita}: la misma en la lectura y en la corrección. */
  protected cita(hallazgo: ValoracionDeDimension['hallazgos'][number]): string {
    return textoDeLaCita(hallazgo);
  }

  protected coste(analisis: AnalisisProyecto): string {
    const unidades = (analisis.unidadesEntrada ?? 0) + (analisis.unidadesSalida ?? 0);
    const segundos = Math.round((analisis.duracionMs ?? 0) / 1000);
    return `${unidades.toLocaleString('es-CO')} unidades · ${segundos} s`;
  }

  /** Un proyecto sin análisis todavía no es un error, así que el 404 no lo es. */
  private async buscarVigente(proyectoId: string): Promise<AnalisisProyecto | null> {
    try {
      return await this.analisis.vigente(proyectoId);
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 404) {
        return null;
      }
      throw error;
    }
  }

  private programarSondeo(proyectoId: string): void {
    this.detenerSondeo();
    if (!this.enCurso()) {
      this.sondeos = 0;
      return;
    }
    if (this.sondeos >= SONDEOS_MAXIMOS) {
      this.error.set(
        'El análisis lleva demasiado tiempo sin terminar. Vuelve a consultarlo en un rato.',
      );
      return;
    }
    this.sondeos++;
    this.temporizador = setTimeout(() => {
      void this.buscarVigente(proyectoId)
        .then((vigente) => {
          this.vigente.set(vigente);
          this.programarSondeo(proyectoId);
        })
        .catch(() => this.programarSondeo(proyectoId));
    }, SONDEO_MS);
  }

  private detenerSondeo(): void {
    if (this.temporizador !== null) {
      clearTimeout(this.temporizador);
      this.temporizador = null;
    }
  }
}
