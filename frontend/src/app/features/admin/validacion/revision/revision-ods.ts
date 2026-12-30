import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, effect, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import {
  DeclaracionOdsProyecto,
  ResultadoRevisionOds,
  RevisionOdsEnviada,
} from '../../../../core/models/modelos';
import { Icono } from '../../../../shared/ui/icono/icono';

interface ResultadoLocal {
  contribucionId: string;
  resultado: ResultadoRevisionOds | null;
  observacion: string;
}

export interface EstadoRevisionOds {
  revision: RevisionOdsEnviada | null;
  completa: boolean;
  todasValidadas: boolean;
  valida: boolean;
}

@Component({
  selector: 'app-revision-ods',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, Icono],
  templateUrl: './revision-ods.html',
  styleUrl: './revision-ods.scss',
})
export class RevisionOds {
  readonly declaracion = input<DeclaracionOdsProyecto | null>(null);
  readonly bloqueada = input(false);
  readonly cambio = output<EstadoRevisionOds>();

  protected readonly resultados = signal<ResultadoLocal[]>([]);
  private declaracionAplicada: string | null | undefined;

  constructor() {
    effect(() => {
      const declaracion = this.declaracion();
      const clave = declaracion?.declaracionId;
      if (clave === this.declaracionAplicada) {
        return;
      }
      this.declaracionAplicada = clave;
      this.resultados.set(
        declaracion?.contribuciones.map((contribucion) => ({
          contribucionId: contribucion.id,
          resultado:
            contribucion.estadoValidacion === 'validada' ||
            contribucion.estadoValidacion === 'objetada'
              ? contribucion.estadoValidacion
              : null,
          observacion: contribucion.observacion ?? '',
        })) ?? [],
      );
      this.emitir();
    });
  }

  protected resultado(id: string): ResultadoLocal | undefined {
    return this.resultados().find((item) => item.contribucionId === id);
  }

  protected elegir(id: string, resultado: ResultadoRevisionOds): void {
    if (this.bloqueada()) {
      return;
    }
    this.resultados.update((actuales) =>
      actuales.map((item) =>
        item.contribucionId === id
          ? {
              ...item,
              resultado,
              observacion: resultado === 'validada' ? '' : item.observacion,
            }
          : item,
      ),
    );
    this.emitir();
  }

  protected observar(id: string, observacion: string): void {
    this.resultados.update((actuales) =>
      actuales.map((item) => (item.contribucionId === id ? { ...item, observacion } : item)),
    );
    this.emitir();
  }

  protected colorDeTexto(color: string): string {
    const valor = color.replace('#', '');
    if (!/^[0-9A-Fa-f]{6}$/.test(valor)) {
      return 'var(--ink-900)';
    }
    const rojo = Number.parseInt(valor.slice(0, 2), 16);
    const verde = Number.parseInt(valor.slice(2, 4), 16);
    const azul = Number.parseInt(valor.slice(4, 6), 16);
    return (rojo * 299 + verde * 587 + azul * 114) / 1000 > 155 ? 'var(--ink-900)' : 'var(--paper)';
  }

  private emitir(): void {
    const declaracion = this.declaracion();
    const resultados = this.resultados();
    const elegidos = resultados.filter((item) => item.resultado !== null);
    const valida = elegidos.every(
      (item) => item.resultado !== 'objetada' || item.observacion.trim().length > 0,
    );
    this.cambio.emit({
      revision:
        declaracion?.declaracionId && elegidos.length && valida
          ? {
              declaracionId: declaracion.declaracionId,
              resultados: elegidos.map((item) => ({
                contribucionId: item.contribucionId,
                resultado: item.resultado as ResultadoRevisionOds,
                observacion: item.observacion.trim() || null,
              })),
            }
          : null,
      completa: resultados.length > 0 && elegidos.length === resultados.length && valida,
      todasValidadas:
        resultados.length > 0 && resultados.every((item) => item.resultado === 'validada'),
      valida,
    });
  }
}
