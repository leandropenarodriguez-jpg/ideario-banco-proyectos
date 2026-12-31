import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { mensajeDeError } from '../../../../core/data/api';
import { SesionService } from '../../../../core/auth/sesion.service';
import { AdjuntosService } from '../../../../core/data/adjuntos.service';
import { ProyectosService } from '../../../../core/data/proyectos.service';
import { OdsService } from '../../../../core/data/ods.service';
import { ValidacionService } from '../../../../core/data/validacion.service';
import {
  AdjuntoProyecto,
  DecisionProyecto,
  ObservacionProyecto,
  PasoHistorial,
  ProyectoDetalle,
  DeclaracionOdsProyecto,
} from '../../../../core/models/modelos';
import { EstadoBadge } from '../../../../shared/ui/estado-badge/estado-badge';
import { EstadoError } from '../../../../shared/ui/estado-error/estado-error';
import { Icono } from '../../../../shared/ui/icono/icono';
import { ProyectoAutoria } from '../../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../../shared/ui/skeleton/skeleton';
import { ProyectoFicha } from '../../proyecto-ficha/proyecto-ficha';
import { EstadoRevisionOds, RevisionOds } from './revision-ods';

type EstadoPantalla = 'cargando' | 'error' | 'datos';
type EstadoEnvio = 'quieto' | 'enviando' | 'error';

/** Solo devolver y rechazar exigen explicación: aprobar no deja nada que corregir. */
const EXIGEN_OBSERVACION: readonly DecisionProyecto[] = ['devuelto', 'rechazado'];

const VERBO: Record<DecisionProyecto, string> = {
  aprobado: 'Aprobar',
  devuelto: 'Devolver al autor',
  rechazado: 'Rechazar',
};

/**
 * Donde ocurre el trabajo real del administrador (UC-03).
 *
 * <p>Las tres decisiones no pesan lo mismo y no se pintan igual: devolver es el
 * camino colaborativo y va primero; aprobar mueve el proyecto adelante y es
 * difícil de deshacer; rechazar lo cierra. La jerarquía visual sigue esa
 * consecuencia, no el orden alfabético.
 */
@Component({
  selector: 'app-revision',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    FormsModule,
    RouterLink,
    Icono,
    Skeleton,
    EstadoBadge,
    EstadoError,
    ProyectoFicha,
    RevisionOds,
    ProyectoAutoria,
  ],
  templateUrl: './revision.html',
  styleUrl: './revision.scss',
})
export class Revision {
  private readonly proyectos = inject(ProyectosService);
  private readonly sesion = inject(SesionService);
  private readonly validacion = inject(ValidacionService);
  private readonly adjuntos = inject(AdjuntosService);
  private readonly ods = inject(OdsService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly enrutador = inject(Router);

  protected readonly proyectoId = signal(this.ruta.snapshot.paramMap.get('id') ?? '');

  protected readonly esNivelSuperior = this.sesion.esNivelSuperior;
  protected readonly esProfesor = computed(() => this.sesion.usuario()?.rol === 'profesor');
  protected readonly esAdministrador = computed(() => !this.esProfesor());
  protected readonly rutaVolver = computed(() =>
    this.esProfesor() ? '/autor/estudiantes' : '/admin/validacion',
  );
  protected readonly etiquetaVolver = computed(() =>
    this.esProfesor() ? 'Volver a estudiantes' : 'Volver a la bandeja',
  );
  protected readonly rutaBandeja = computed(() =>
    this.esProfesor() ? '/autor/validacion' : '/admin/validacion',
  );
  protected readonly rutaMapa = computed(() =>
    this.esProfesor() ? '/autor/mapa' : '/admin/mapa',
  );

  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly ficha = signal<ProyectoDetalle | null>(null);
  protected readonly documentos = signal<AdjuntoProyecto[]>([]);
  protected readonly historial = signal<PasoHistorial[]>([]);
  protected readonly observaciones = signal<ObservacionProyecto[]>([]);
  protected readonly declaracionOds = signal<DeclaracionOdsProyecto | null>(null);
  protected readonly revisionOds = signal<EstadoRevisionOds | null>(null);

  protected readonly decision = signal<DecisionProyecto | null>(null);
  protected observacion = '';
  protected readonly envio = signal<EstadoEnvio>('quieto');
  protected readonly errorEnvio = signal('');
  protected readonly mensajeAccion = signal('');
  protected readonly publicando = signal(false);
  protected readonly confirmandoAutorrevision = signal(false);
  protected readonly reversionMotivo = signal('');
  protected readonly revirtiendo = signal(false);

  protected readonly notaDocente = signal('');
  protected readonly enviandoNota = signal(false);
  protected readonly errorNota = signal('');
  protected readonly exitoNota = signal('');

  protected readonly usarRubrica = signal(false);
  protected readonly rubricaPertinencia = signal(4);
  protected readonly rubricaMetodologia = signal(4);
  protected readonly rubricaEvidencia = signal(4);
  protected readonly rubricaDocumentacion = signal(4);
  protected readonly promedioRubrica = computed(() => {
    const suma =
      this.rubricaPertinencia() +
      this.rubricaMetodologia() +
      this.rubricaEvidencia() +
      this.rubricaDocumentacion();
    return (suma / 4).toFixed(1);
  });
  protected readonly recomendacionRubrica = computed(() => {
    const valores = [
      this.rubricaPertinencia(),
      this.rubricaMetodologia(),
      this.rubricaEvidencia(),
      this.rubricaDocumentacion(),
    ];
    const promedio = valores.reduce((a, b) => a + b, 0) / valores.length;
    if (promedio >= 3.5 && Math.min(...valores) >= 3) {
      return 'Cumple los criterios mínimos para aval docente.';
    }
    return 'Se recomienda devolver al estudiante para fortalecer los criterios por debajo de 3.';
  });

  protected readonly paso = signal<1 | 2>(1);

  /**
   * Antes exigía el proyecto ya `aprobado`/`publicado` para mirar la
   * contribución a los ODS — pero aprobar (más abajo, en {@link puedeConfirmar})
   * exige a su vez la revisión de ODS completa y validada cuando el proyecto
   * declaró alguna. Con el proyecto todavía `enviado`/`en_revision`, que es
   * cuando se toma esa decisión, el paso 2 se quedaba bloqueado y el botón de
   * aprobar nunca se activaba: un candado que se pedía la llave de dentro.
   * Solo falta el proyecto en sí; el resto de la pantalla decide qué mostrar
   * dentro de cada paso.
   */
  protected readonly paso2Bloqueado = computed(() => !this.ficha());

  protected cambiarPaso(nuevoPaso: 1 | 2): void {
    if (nuevoPaso === 2 && this.paso2Bloqueado()) {
      return;
    }
    this.paso.set(nuevoPaso);
  }
  /**
   * Se compara por identificador y nunca por nombre. Comparar nombres fallaba
   * de las dos formas posibles: dos personas que se llaman igual verían un aviso
   * que no les toca, y a quien tenga el nombre escrito distinto en su perfil
   * —«Adriana Castro» frente a «Adriana Castro Peña»— el aviso **no le saldría**,
   * que es justo el descuido que esta confirmación existe para evitar. Y el
   * nombre es editable, así que bastaba con cambiárselo para que desapareciera.
   */
  protected readonly esAutorrevision = computed(() => {
    const f = this.ficha();
    const u = this.sesion.usuario();
    return Boolean(f?.autorId && u?.nivelSuperior && f.autorId === u.id);
  });

  protected readonly puedeRevertir = computed(() => {
    const f = this.ficha();
    return Boolean(
      this.sesion.esNivelSuperior() &&
      f &&
      (f.estado === 'aprobado' || f.estado === 'rechazado') &&
      this.reversionMotivo().trim().length > 0 &&
      !this.revirtiendo(),
    );
  });
  protected readonly puedePublicar = computed(() => {
    if (!this.esAdministrador()) {
      return false;
    }
    const ficha = this.ficha();
    const declaracion = this.declaracionOds();
    if (
      ficha?.estado !== 'aprobado' ||
      !ficha.autorizaPublicacion ||
      !declaracion ||
      this.publicando()
    ) {
      return false;
    }
    if (declaracion.estadoValidacion === 'validada') {
      return true;
    }
    if (!declaracion.requiereDeclaracion && !declaracion.contribuciones.length) {
      return true;
    }
    const revision = this.revisionOds();
    return Boolean(revision?.completa && revision.todasValidadas);
  });
  protected readonly exigeObservacion = computed(() => {
    const elegida = this.decision();
    return elegida !== null && EXIGEN_OBSERVACION.includes(elegida);
  });

  constructor() {
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    const id = this.proyectoId();
    if (!id) {
      this.mensajeError.set('La dirección no indica ningún proyecto para validar.');
      this.estado.set('error');
      return;
    }
    try {
      const [ficha, documentos, historial, observaciones, declaracionOds] = await Promise.all([
        this.proyectos.detalle(id),
        this.adjuntos.listar(id),
        this.validacion.historial(id),
        this.validacion.observaciones(id),
        this.ods.declaracion(id),
      ]);
      this.ficha.set(ficha);
      this.documentos.set(documentos);
      this.historial.set(historial);
      this.observaciones.set(observaciones);
      this.declaracionOds.set(declaracionOds);
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  // ----- Decisión -----------------------------------------------------------

  protected elegir(decision: DecisionProyecto): void {
    this.decision.update((actual) => (actual === decision ? null : decision));
    this.errorEnvio.set('');
  }

  protected verbo(decision: DecisionProyecto): string {
    return VERBO[decision];
  }

  /** Sin decisión no hay nada que confirmar; sin explicación tampoco, si se exige. */
  protected puedeConfirmar(): boolean {
    if (!this.decision() || this.envio() === 'enviando') {
      return false;
    }
    if (this.exigeObservacion() && this.observacion.trim().length === 0) {
      return false;
    }
    const revision = this.revisionOds();
    if (this.decision() === 'aprobado') {
      const declaracion = this.declaracionOds();
      if (declaracion && !declaracion.requiereDeclaracion && !declaracion.contribuciones.length) {
        return true;
      }
      return Boolean(revision?.completa && revision.todasValidadas);
    }
    return revision?.valida ?? true;
  }

  protected actualizarRevisionOds(estado: EstadoRevisionOds): void {
    this.revisionOds.set(estado);
  }

  protected async publicar(): Promise<void> {
    const declaracion = this.declaracionOds();
    if (!declaracion || !this.puedePublicar()) {
      return;
    }
    this.publicando.set(true);
    this.errorEnvio.set('');
    this.mensajeAccion.set('');
    try {
      const revision =
        declaracion.estadoValidacion === 'validada'
          ? undefined
          : (this.revisionOds()?.revision ?? undefined);
      await this.validacion.publicar(this.proyectoId(), revision);
      await this.cargar();
      this.mensajeAccion.set('El proyecto se publicó en el repositorio.');
    } catch (error) {
      this.errorEnvio.set(mensajeDeError(error));
    } finally {
      this.publicando.set(false);
    }
  }

  protected async retirarPublicacion(): Promise<void> {
    if (!this.esAdministrador() || this.ficha()?.estado !== 'publicado' || this.publicando()) {
      return;
    }
    this.publicando.set(true);
    this.errorEnvio.set('');
    this.mensajeAccion.set('');
    try {
      await this.validacion.retirarPublicacion(this.proyectoId());
      await this.cargar();
      this.mensajeAccion.set('La publicación se retiró; el proyecto vuelve a estar aprobado.');
    } catch (error) {
      this.errorEnvio.set(mensajeDeError(error));
    } finally {
      this.publicando.set(false);
    }
  }

  protected async agregarObservacion(): Promise<void> {
    const contenido = this.notaDocente().trim();
    if (!contenido || this.enviandoNota()) {
      return;
    }
    this.enviandoNota.set(true);
    this.errorNota.set('');
    this.exitoNota.set('');
    try {
      const creada = await this.validacion.observar(this.proyectoId(), contenido);
      this.observaciones.update((actuales) => [...actuales, creada]);
      this.notaDocente.set('');
      this.exitoNota.set('Observación registrada y notificada al estudiante.');
    } catch (error) {
      this.errorNota.set(mensajeDeError(error));
    } finally {
      this.enviandoNota.set(false);
    }
  }

  protected async confirmar(): Promise<void> {
    const elegida = this.decision();
    if (!elegida || !this.puedeConfirmar()) {
      return;
    }
    if (this.esAutorrevision() && !this.confirmandoAutorrevision()) {
      this.confirmandoAutorrevision.set(true);
      return;
    }
    await this.ejecutarDecision();
  }

  protected cancelarAutorrevision(): void {
    this.confirmandoAutorrevision.set(false);
  }

  protected aceptarAutorrevision(): void {
    this.confirmandoAutorrevision.set(false);
    void this.ejecutarDecision();
  }

  protected ajustarCriterio(
    criterio: 'pertinencia' | 'metodologia' | 'evidencia' | 'documentacion',
    valor: number,
  ): void {
    const acotado = Math.min(5, Math.max(1, Math.round(valor)));
    if (criterio === 'pertinencia') {
      this.rubricaPertinencia.set(acotado);
    } else if (criterio === 'metodologia') {
      this.rubricaMetodologia.set(acotado);
    } else if (criterio === 'evidencia') {
      this.rubricaEvidencia.set(acotado);
    } else {
      this.rubricaDocumentacion.set(acotado);
    }
  }

  private async ejecutarDecision(): Promise<void> {
    const elegida = this.decision();
    if (!elegida) {
      return;
    }
    this.envio.set('enviando');
    this.errorEnvio.set('');
    try {
      const revisionOds = elegida === 'rechazado' ? undefined : this.revisionOds()?.revision;
      if (this.usarRubrica()) {
        await this.validacion.decidir(
          this.proyectoId(),
          elegida,
          this.observacion,
          revisionOds ?? undefined,
          {
            pertinencia: this.rubricaPertinencia(),
            metodologia: this.rubricaMetodologia(),
            evidencia: this.rubricaEvidencia(),
            documentacion: this.rubricaDocumentacion(),
          },
        );
      } else {
        await this.validacion.decidir(
          this.proyectoId(),
          elegida,
          this.observacion,
          revisionOds ?? undefined,
        );
      }
      await this.volverALaBandeja();
    } catch (error) {
      this.errorEnvio.set(mensajeDeError(error));
      this.envio.set('error');
    }
  }

  protected async confirmarReversion(): Promise<void> {
    if (!this.puedeRevertir()) {
      return;
    }
    this.revirtiendo.set(true);
    this.errorEnvio.set('');
    try {
      await this.validacion.revertir(this.proyectoId(), this.reversionMotivo());
      await this.volverALaBandeja();
    } catch (error) {
      this.errorEnvio.set(mensajeDeError(error));
      this.revirtiendo.set(false);
    }
  }

  protected async tomarParaRevision(): Promise<void> {
    this.envio.set('enviando');
    this.errorEnvio.set('');
    try {
      await this.validacion.tomarParaRevision(this.proyectoId());
      await this.cargar();
      this.envio.set('quieto');
    } catch (error) {
      this.errorEnvio.set(mensajeDeError(error));
      this.envio.set('error');
    }
  }

  private volverALaBandeja(): Promise<boolean> {
    return this.enrutador.navigate([this.rutaBandeja()]);
  }
}
