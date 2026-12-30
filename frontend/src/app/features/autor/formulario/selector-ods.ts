import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

import { mensajeDeError } from '../../../core/data/api';
import { OdsService } from '../../../core/data/ods.service';
import {
  ContribucionOdsEnviada,
  DeclaracionOdsProyecto,
  ObjetivoDesarrolloSostenible,
} from '../../../core/models/modelos';
import { Icono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';

type EstadoCarga = 'esperando' | 'cargando' | 'datos' | 'error';
type EstadoGuardado = 'limpio' | 'pendiente' | 'guardando' | 'guardado' | 'error';

export interface EstadoSelectorOds {
  completa: boolean;
  guardada: boolean;
  guardando: boolean;
}

@Component({
  selector: 'app-selector-ods',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, Icono, Skeleton],
  templateUrl: './selector-ods.html',
  styleUrl: './selector-ods.scss',
})
export class SelectorOds {
  private readonly ods = inject(OdsService);

  readonly proyectoId = input<string | null>(null);
  readonly soloLectura = input(false);
  readonly estadoCambiado = output<EstadoSelectorOds>();

  protected readonly estado = signal<EstadoCarga>('esperando');
  protected readonly guardado = signal<EstadoGuardado>('limpio');
  protected readonly mensajeError = signal('');
  protected readonly catalogo = signal<ObjetivoDesarrolloSostenible[]>([]);
  protected readonly declaracion = signal<DeclaracionOdsProyecto | null>(null);
  protected readonly borrador = signal<ContribucionOdsEnviada[]>([]);

  private idCargado: string | null = null;

  protected readonly seleccionadosNumeros = computed(() =>
    this.borrador().map((contribucion) => contribucion.numeroOds),
  );
  protected readonly seleccionados = computed(() =>
    this.borrador()
      .map((contribucion) => ({
        ...contribucion,
        ods: this.catalogo().find((item) => item.numero === contribucion.numeroOds),
      }))
      .filter(
        (
          contribucion,
        ): contribucion is ContribucionOdsEnviada & { ods: ObjetivoDesarrolloSostenible } =>
          Boolean(contribucion.ods),
      )
      .sort((a, b) => a.numeroOds - b.numeroOds),
  );
  protected readonly seleccionValida = computed(() => {
    const contribuciones = this.borrador();
    return contribuciones.every((item) => item.contribucion.trim().length > 0);
  });
  protected readonly bloqueadoEdicion = computed(
    () => this.soloLectura() || this.guardado() === 'guardando',
  );

  constructor() {
    effect(() => {
      const id = this.proyectoId();
      if (!id) {
        this.idCargado = null;
        this.estado.set('esperando');
        this.declaracion.set(null);
        this.borrador.set([]);
        this.guardado.set('limpio');
        this.mensajeError.set('');
        this.emitirEstado();
        return;
      }
      if (id !== this.idCargado) {
        this.idCargado = id;
        void this.cargar(id);
      }
    });
  }

  protected async cargar(id = this.proyectoId()): Promise<void> {
    if (!id) {
      return;
    }
    this.estado.set('cargando');
    this.declaracion.set(null);
    this.borrador.set([]);
    this.guardado.set('guardando');
    this.mensajeError.set('');
    this.emitirEstado();
    try {
      const [catalogo, declaracion] = await Promise.all([
        this.catalogo().length ? Promise.resolve(this.catalogo()) : this.ods.catalogo(),
        this.ods.declaracion(id),
      ]);
      if (this.idCargado !== id || this.proyectoId() !== id) {
        return;
      }
      this.catalogo.set(catalogo);
      this.declaracion.set(declaracion);
      this.borrador.set(
        declaracion.contribuciones.map((contribucion) => ({
          numeroOds: contribucion.numeroOds,
          principal: contribucion.principal,
          contribucion: contribucion.contribucion,
        })),
      );
      this.estado.set('datos');
      this.guardado.set('guardado');
      this.emitirEstado();
    } catch (error) {
      if (this.idCargado !== id || this.proyectoId() !== id) {
        return;
      }
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
      this.guardado.set('error');
      this.emitirEstado();
    }
  }

  protected alternarOds(numero: number, marcado: boolean): void {
    if (this.soloLectura()) {
      return;
    }
    if (marcado) {
      this.borrador.update((actual) => [
        ...actual,
        { numeroOds: numero, principal: false, contribucion: '' },
      ]);
    } else {
      this.borrador.update((actual) => actual.filter((item) => item.numeroOds !== numero));
    }
    this.marcarPendiente();
  }

  protected cambiarExplicacion(numero: number, valor: string): void {
    if (this.soloLectura()) {
      return;
    }
    this.borrador.update((actual) =>
      actual.map((item) => (item.numeroOds === numero ? { ...item, contribucion: valor } : item)),
    );
    this.marcarPendiente();
  }

  protected estaSeleccionado(numero: number): boolean {
    return this.seleccionadosNumeros().includes(numero);
  }

  protected automatico(numero: number): boolean {
    return Boolean(
      this.declaracion()?.contribuciones.find((item) => item.numeroOds === numero)?.automatica,
    );
  }

  protected estadoValidacion(numero: number): string | null {
    const estado = this.declaracion()?.contribuciones.find(
      (item) => item.numeroOds === numero,
    )?.estadoValidacion;
    if (estado === 'validada') {
      return 'Validada';
    }
    if (estado === 'objetada') {
      return 'Objetada';
    }
    return estado === 'sin_validar' ? 'Pendiente de validar' : null;
  }

  protected explicacionGuardado(): string {
    if (this.guardado() === 'guardando') {
      return 'Guardando contribuciones…';
    }
    if (this.guardado() === 'guardado') {
      return 'Contribuciones guardadas';
    }
    if (this.guardado() === 'pendiente') {
      return 'Completa cada explicación para guardar';
    }
    return '';
  }

  protected colorDeTexto(color: string): string {
    const valor = color.replace('#', '');
    if (!/^[0-9A-Fa-f]{6}$/.test(valor)) {
      return 'var(--ink-900)';
    }
    const rojo = Number.parseInt(valor.slice(0, 2), 16);
    const verde = Number.parseInt(valor.slice(2, 4), 16);
    const azul = Number.parseInt(valor.slice(4, 6), 16);
    const luminancia = (rojo * 299 + verde * 587 + azul * 114) / 1000;
    return luminancia > 155 ? 'var(--ink-900)' : 'var(--paper)';
  }

  private marcarPendiente(): void {
    this.guardado.set('pendiente');
    this.mensajeError.set('');
    this.emitirEstado();
  }

  protected async guardar(): Promise<void> {
    const id = this.proyectoId();
    const declaracion = this.declaracion();
    const contribuciones = this.borrador();
    if (
      !id ||
      !declaracion || !this.seleccionValida()
    ) {
      return;
    }
    this.guardado.set('guardando');
    this.emitirEstado();
    try {
      const enviadas = contribuciones.map((item) => ({
        ...item,
        contribucion: item.contribucion.trim(),
      }));
      const guardada = await this.ods.guardar(id, declaracion.version, enviadas);
      if (this.idCargado !== id || this.proyectoId() !== id) {
        return;
      }
      this.declaracion.set(guardada);
      this.borrador.set(
        guardada.contribuciones.map((contribucion) => ({
          numeroOds: contribucion.numeroOds,
          principal: contribucion.principal,
          contribucion: contribucion.contribucion,
        })),
      );
      this.guardado.set('guardado');
      this.emitirEstado();
    } catch (error) {
      if (this.idCargado !== id || this.proyectoId() !== id) {
        return;
      }
      this.mensajeError.set(mensajeDeError(error));
      this.guardado.set('error');
      this.emitirEstado();
    }
  }

  private emitirEstado(): void {
    this.estadoCambiado.emit({
      completa: this.seleccionValida(),
      guardada: this.guardado() === 'guardado',
      guardando: this.guardado() === 'guardando',
    });
  }
}
