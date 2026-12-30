import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';

import { SesionService } from '../../core/auth/sesion.service';
import { mensajeDeError } from '../../core/data/api';
import { NotificacionesService } from '../../core/data/notificaciones.service';
import { Notificacion, TipoNotificacion } from '../../core/models/modelos';
import { EstadoError } from '../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../shared/ui/estado-vacio/estado-vacio';
import { FocoModal } from '../../shared/ui/foco-modal/foco-modal';
import { Icono } from '../../shared/ui/icono/icono';
import { Skeleton } from '../../shared/ui/skeleton/skeleton';

type EstadoPanel = 'cargando' | 'error' | 'datos';

/** Qué dice cada aviso. El texto vive aquí; el backend manda el hecho. */
const TEXTO: Record<TipoNotificacion, string> = {
  proyecto_devuelto: 'Tu proyecto fue devuelto para que lo corrijas',
  proyecto_aprobado: 'Tu proyecto fue aprobado',
  proyecto_rechazado: 'Tu proyecto fue rechazado',
  proyecto_publicado: 'Tu proyecto se publicó en el repositorio',
  publicacion_retirada: 'Se retiró la publicación de tu proyecto',
  observacion_nueva: 'Hay una observación nueva en tu proyecto',
  proyecto_en_bandeja: 'Entró un proyecto a la bandeja de validación',
  cuenta_por_aprobar: 'Hay una cuenta de profesor esperando aprobación',
  espera_excesiva: 'Un proyecto lleva demasiado tiempo esperando decisión',
  decision_reversible: 'Una decisión quedó abierta a reversión',
  autoaprobacion_registrada: 'Se registró una autoaprobación',
};

/** Grupo de un día, para que la lista se lea por bloques y no como un chorro. */
interface GrupoDeDia {
  readonly dia: string;
  readonly avisos: Notificacion[];
}

/**
 * Campana de la cabecera.
 *
 * <p>El punto solo se pinta si hay algo sin leer. Estuvo fijo durante meses sin
 * dato detrás y se quitó por eso: un contador que no cuenta nada enseña al
 * usuario a ignorarlo.
 */
@Component({
  selector: 'app-campana',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Icono, Skeleton, EstadoError, EstadoVacio, FocoModal],
  templateUrl: './campana.html',
  styleUrl: './campana.scss',
})
export class Campana {
  private readonly servicio = inject(NotificacionesService);
  private readonly sesion = inject(SesionService);
  private readonly router = inject(Router);

  protected readonly noLeidas = this.servicio.noLeidas;
  protected readonly abierta = signal(false);
  protected readonly estado = signal<EstadoPanel>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly avisos = signal<Notificacion[]>([]);
  protected readonly accionEnCurso = signal<string | null>(null);
  protected readonly mensajeAccion = signal('');

  /** Agrupados por día, del más reciente al más antiguo. */
  protected readonly porDia = computed<GrupoDeDia[]>(() => {
    const grupos = new Map<string, Notificacion[]>();
    for (const aviso of this.avisos()) {
      const dia = this.etiquetaDeDia(aviso.fecha);
      grupos.set(dia, [...(grupos.get(dia) ?? []), aviso]);
    }
    return [...grupos.entries()].map(([dia, avisos]) => ({ dia, avisos }));
  });

  constructor() {
    void this.servicio.refrescarConteo().catch(() => {
      // El conteo es accesorio para el resto de la cabecera: si falla, la
      // campana simplemente no pinta punto. No se interrumpe la navegación.
    });
  }

  protected alternar(): void {
    if (this.abierta()) {
      this.cerrar();
      return;
    }
    this.abierta.set(true);
    void this.cargar();
  }

  protected cerrar(): void {
    this.abierta.set(false);
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    try {
      this.avisos.set(await this.servicio.listar());
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  /** Abrir el aviso lo marca leído y lleva a lo que lo originó. */
  protected async abrir(aviso: Notificacion): Promise<void> {
    if (!(await this.marcarComoLeida(aviso))) {
      return;
    }
    this.cerrar();
    const destino = this.destinoDe(aviso);
    if (destino) {
      void this.router.navigate(destino);
    }
  }

  protected async marcarUna(aviso: Notificacion): Promise<void> {
    await this.marcarComoLeida(aviso);
  }

  protected async eliminar(aviso: Notificacion): Promise<void> {
    this.accionEnCurso.set(aviso.id);
    this.mensajeAccion.set('');
    try {
      await this.servicio.eliminar(aviso.id, aviso.leida);
      this.avisos.update((actuales) => actuales.filter((actual) => actual.id !== aviso.id));
    } catch (error) {
      this.mensajeAccion.set(mensajeDeError(error));
    } finally {
      this.accionEnCurso.set(null);
    }
  }

  protected async eliminarTodas(): Promise<void> {
    if (!this.avisos().length) {
      return;
    }
    this.accionEnCurso.set('todas');
    this.mensajeAccion.set('');
    try {
      await this.servicio.eliminarTodas();
      this.avisos.set([]);
    } catch (error) {
      this.mensajeAccion.set(mensajeDeError(error));
    } finally {
      this.accionEnCurso.set(null);
    }
  }
  private async marcarComoLeida(aviso: Notificacion): Promise<boolean> {
    if (aviso.leida) {
      return true;
    }
    this.accionEnCurso.set(aviso.id);
    this.mensajeAccion.set('');
    try {
      await this.servicio.marcarLeida(aviso.id);
      this.avisos.update((actuales) =>
        actuales.map((actual) => (actual.id === aviso.id ? { ...actual, leida: true } : actual)),
      );
      return true;
    } catch (error) {
      this.mensajeAccion.set(mensajeDeError(error));
      return false;
    } finally {
      this.accionEnCurso.set(null);
    }
  }
  protected async marcarTodas(): Promise<void> {
    try {
      await this.servicio.marcarTodasLeidas();
      this.avisos.update((actuales) => actuales.map((a) => ({ ...a, leida: true })));
      this.mensajeAccion.set('');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected texto(aviso: Notificacion): string {
    return TEXTO[aviso.tipo];
  }

  /** Cada aviso lleva a donde se resuelve según el rol, no a una pantalla ajena. */
  private destinoDe(aviso: Notificacion): unknown[] | null {
    if (aviso.tipo === 'cuenta_por_aprobar') {
      return ['/admin/cuentas'];
    }
    if (aviso.tipo === 'proyecto_en_bandeja') {
      if (this.sesion.esProfesor()) {
        return aviso.proyectoId ? ['/autor/validacion', aviso.proyectoId] : ['/autor/validacion'];
      }
      return ['/admin/validacion'];
    }
    // La espera se resuelve decidiendo, y decidir se hace en la bandeja: la
    // ficha del proyecto no tiene los botones.
    if (aviso.tipo === 'espera_excesiva') {
      return ['/admin/validacion'];
    }
    if (!aviso.proyectoId) {
      return null;
    }
    return this.sesion.esAdministrador()
      ? ['/admin/proyectos', aviso.proyectoId]
      : ['/autor/proyectos', aviso.proyectoId, 'editar'];
  }

  /** «Hoy», «Ayer» o la fecha; leerlo por bloques cuesta menos que por fechas. */
  private etiquetaDeDia(fechaIso: string): string {
    const fecha = new Date(fechaIso);
    const hoy = new Date();
    const ayer = new Date(hoy);
    ayer.setDate(hoy.getDate() - 1);

    if (this.mismoDia(fecha, hoy)) {
      return 'Hoy';
    }
    if (this.mismoDia(fecha, ayer)) {
      return 'Ayer';
    }
    return fecha.toLocaleDateString('es-CO', { day: 'numeric', month: 'long' });
  }

  private mismoDia(una: Date, otra: Date): boolean {
    return (
      una.getFullYear() === otra.getFullYear() &&
      una.getMonth() === otra.getMonth() &&
      una.getDate() === otra.getDate()
    );
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }
}
