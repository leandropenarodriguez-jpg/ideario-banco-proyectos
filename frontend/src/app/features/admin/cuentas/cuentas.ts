import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { mensajeDeError } from '../../../core/data/api';
import { SesionService } from '../../../core/auth/sesion.service';
import { CuentasService } from '../../../core/data/cuentas.service';
import {
  CuentaDeDirectorio,
  ETIQUETA_ROL,
  ETIQUETA_SUSPENSION,
  EXPLICACION_SUSPENSION,
  FiltroCuentas,
  GradoSuspension,
  Rol,
} from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { FocoModal } from '../../../shared/ui/foco-modal/foco-modal';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

type EstadoCarga = 'cargando' | 'ok' | 'error';

/** Confirmación abierta: qué cuenta y qué se le va a hacer. */
interface Confirmacion {
  readonly cuenta: CuentaDeDirectorio;
  readonly tipo: 'rol' | 'suspension' | 'aprobacion';
  readonly aprobar?: boolean;
}

/**
 * Gestión de cuentas, exclusiva del administrador de nivel superior.
 *
 * <p>Dos decisiones gobiernan la pantalla. Los profesores pendientes encabezan
 * en su propio bloque porque son lo único que espera una acción; obligar a
 * buscarlos con un filtro convertiría una cola de trabajo en una lista de
 * consulta. Y las cuentas de nivel superior aparecen con sus acciones
 * **deshabilitadas y el motivo a la vista**, no ocultas: esconderlas haría
 * pensar en un fallo, explicarlo enseña la regla.
 */
@Component({
  selector: 'app-cuentas',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    DatePipe,
    FormsModule,
    RouterLink,
    EstadoError,
    EstadoVacio,
    FocoModal,
    Icono,
    Skeleton,
  ],
  templateUrl: './cuentas.html',
  styleUrl: './cuentas.scss',
})
export class Cuentas {
  private readonly sesion = inject(SesionService);
  private readonly servicio = inject(CuentasService);

  protected readonly usuario = this.sesion.usuario;
  protected readonly etiquetaRol = ETIQUETA_ROL;
  protected readonly etiquetaSuspension = ETIQUETA_SUSPENSION;
  protected readonly explicacionSuspension = EXPLICACION_SUSPENSION;

  protected readonly estado = signal<EstadoCarga>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly cuentas = signal<CuentaDeDirectorio[]>([]);

  protected readonly texto = signal('');
  protected readonly filtroRol = signal<Rol | ''>('');

  protected readonly seleccionada = signal<string | null>(null);
  protected readonly confirmacion = signal<Confirmacion | null>(null);
  protected readonly rolElegido = signal<Rol>('estudiante');
  protected readonly gradoElegido = signal<GradoSuspension>('envio');
  protected readonly motivo = signal('');
  protected readonly guardando = signal(false);
  protected readonly errorAccion = signal('');

  /** Lo que espera acción encabeza la pantalla. */
  protected readonly pendientes = computed(() =>
    this.cuentas().filter((c) => c.estadoCuenta === 'pendiente'),
  );

  protected readonly resto = computed(() => {
    const cuentas = this.cuentas().filter((c) => c.estadoCuenta !== 'pendiente');
    const idPropio = this.usuario()?.id;
    if (!idPropio) {
      return cuentas;
    }
    return [...cuentas].sort((a, b) => Number(b.id === idPropio) - Number(a.id === idPropio));
  });

  protected readonly suspendidas = computed(
    () => this.cuentas().filter((c) => c.suspension !== 'ninguna').length,
  );

  protected readonly motivoValido = computed(() => this.motivo().trim().length > 0);

  protected readonly mostrandoAltaDocente = signal(false);
  protected readonly docenteNombre = signal('');
  protected readonly docenteCorreo = signal('');
  protected readonly docentePrograma = signal('');
  protected readonly docentePassword = signal('');
  protected readonly creandoDocente = signal(false);
  protected readonly errorDocente = signal('');
  protected readonly exitoDocente = signal('');

  constructor() {
    void this.cargar();
  }

  protected alternarAltaDocente(): void {
    this.mostrandoAltaDocente.update((v) => !v);
    this.errorDocente.set('');
    this.exitoDocente.set('');
  }

  protected async registrarDocente(): Promise<void> {
    const nombre = this.docenteNombre().trim();
    const correo = this.docenteCorreo().trim();
    const password = this.docentePassword();
    if (!nombre || !correo || password.length < 10 || this.creandoDocente()) {
      this.errorDocente.set('Completa nombre, correo institucional y contraseña de al menos 10 caracteres.');
      return;
    }
    this.creandoDocente.set(true);
    this.errorDocente.set('');
    this.exitoDocente.set('');
    try {
      await this.servicio.registrarDocente({
        nombre,
        correo,
        password,
        programa: this.docentePrograma().trim() || undefined,
      });
      this.docenteNombre.set('');
      this.docenteCorreo.set('');
      this.docentePrograma.set('');
      this.docentePassword.set('');
      this.mostrandoAltaDocente.set(false);
      this.exitoDocente.set(
        `Docente ${nombre} registrado y activo. Ya aparece en el selector de /registro.`,
      );
      await this.cargar();
    } catch (error) {
      this.errorDocente.set(mensajeDeError(error));
    } finally {
      this.creandoDocente.set(false);
    }
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    const filtro: FiltroCuentas = {
      texto: this.texto() || undefined,
      rol: this.filtroRol() || undefined,
    };
    try {
      this.cuentas.set(await this.servicio.listar(filtro));
      this.estado.set('ok');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected seleccionar(cuenta: CuentaDeDirectorio): void {
    this.seleccionada.update((actual) => (actual === cuenta.id ? null : cuenta.id));
  }

  protected esMia(cuenta: CuentaDeDirectorio): boolean {
    return cuenta.id === this.usuario()?.id;
  }

  // ----- Confirmaciones -----------------------------------------------------

  protected abrirCambioDeRol(cuenta: CuentaDeDirectorio, evento: Event): void {
    evento.stopPropagation();
    this.rolElegido.set(cuenta.rol === 'estudiante' ? 'profesor' : 'estudiante');
    this.abrir({ cuenta, tipo: 'rol' });
  }

  protected abrirSuspension(cuenta: CuentaDeDirectorio, evento: Event): void {
    evento.stopPropagation();
    this.gradoElegido.set(cuenta.suspension === 'ninguna' ? 'envio' : 'ninguna');
    this.abrir({ cuenta, tipo: 'suspension' });
  }

  protected abrirResolucion(cuenta: CuentaDeDirectorio, aprobar: boolean, evento: Event): void {
    evento.stopPropagation();
    this.motivo.set('');
    this.errorAccion.set('');
    this.confirmacion.set({ cuenta, tipo: 'aprobacion', aprobar });
  }

  private abrir(confirmacion: Confirmacion): void {
    this.motivo.set('');
    this.errorAccion.set('');
    this.confirmacion.set(confirmacion);
  }

  protected cerrar(): void {
    this.confirmacion.set(null);
  }

  protected async confirmar(): Promise<void> {
    const abierta = this.confirmacion();
    if (!abierta || this.guardando()) {
      return;
    }
    this.guardando.set(true);
    this.errorAccion.set('');
    try {
      const actualizada = await this.resolverAccion(abierta);

      this.cuentas.update((actuales) =>
        actuales.map((c) => (c.id === actualizada.id ? { ...c, ...actualizada } : c)),
      );
      this.confirmacion.set(null);
    } catch (error) {
      this.errorAccion.set(mensajeDeError(error));
    } finally {
      this.guardando.set(false);
    }
  }

  private async resolverAccion(confirmacion: Confirmacion): Promise<CuentaDeDirectorio> {
    if (confirmacion.tipo === 'rol') {
      return this.servicio.cambiarRol(confirmacion.cuenta.id, this.rolElegido());
    }
    if (confirmacion.tipo === 'suspension') {
      return this.servicio.cambiarSuspension(
        confirmacion.cuenta.id,
        this.gradoElegido(),
        this.motivo().trim(),
      );
    }

    const resultado = await this.servicio.resolverCuenta(
      confirmacion.cuenta.id,
      confirmacion.aprobar === true,
    );
    return { ...confirmacion.cuenta, ...resultado };
  }

  // ----- Textos -------------------------------------------------------------

  /** El título dice qué va a pasar, no «¿estás seguro?». */
  protected tituloConfirmacion(c: Confirmacion): string {
    if (c.tipo === 'aprobacion') {
      return c.aprobar
        ? `Aprobar la cuenta de ${c.cuenta.nombre}`
        : `Rechazar la cuenta de ${c.cuenta.nombre}`;
    }
    if (c.tipo === 'rol') {
      return `Cambiar el rol de ${c.cuenta.nombre}`;
    }
    return this.gradoElegido() === 'ninguna'
      ? `Levantar la suspensión de ${c.cuenta.nombre}`
      : `Suspender a ${c.cuenta.nombre}`;
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }

  protected iniciales(nombre: string): string {
    return nombre
      .split(' ')
      .filter(Boolean)
      .slice(0, 2)
      .map((parte) => parte[0]?.toUpperCase() ?? '')
      .join('');
  }
}
