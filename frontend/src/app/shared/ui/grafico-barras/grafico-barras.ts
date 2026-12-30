import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { PuntoSerieMensual } from '../../../core/models/modelos';

interface BarraCalculada {
  ruta: string;
  centro: number;
  yCifra: number;
  mes: string;
  valor: number;
  esActual: boolean;
}

const PAD_IZQ = 30;
const PAD_DER = 8;
const PAD_SUP = 18;
const PAD_INF = 26;
const ALTO = 200;
const ANCHO_BARRA = 20;
const SEPARACION = 22;

/**
 * Gráfico de barras propio (SVG, sin librerías): barras con remate superior
 * redondeado, meses anteriores en azul claro y el período actual en azul vivo.
 */
@Component({
  selector: 'app-grafico-barras',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg
      [attr.viewBox]="'0 0 ' + anchoTotal() + ' ' + ALTO"
      role="img"
      [attr.aria-label]="descripcion()"
      preserveAspectRatio="xMidYMid meet"
    >
      @for (guia of guias(); track guia.valor) {
        <line
          [attr.x1]="PAD_IZQ"
          [attr.x2]="anchoTotal() - PAD_DER"
          [attr.y1]="guia.y"
          [attr.y2]="guia.y"
          class="guia"
        />
        <text [attr.x]="PAD_IZQ - 8" [attr.y]="guia.y + 3" class="escala" text-anchor="end">
          {{ guia.valor }}
        </text>
      }

      @for (b of barras(); track b.mes) {
        <path [attr.d]="b.ruta" [class.actual]="b.esActual" class="barra">
          <title>{{ b.mes }}: {{ b.valor }} envíos</title>
        </path>
        <text [attr.x]="b.centro" [attr.y]="b.yCifra" class="cifra" text-anchor="middle">
          {{ b.valor }}
        </text>
        <text
          [attr.x]="b.centro"
          [attr.y]="ALTO - 8"
          class="mes"
          [class.mes-actual]="b.esActual"
          text-anchor="middle"
        >
          {{ b.mes }}
        </text>
      }

      <line
        [attr.x1]="PAD_IZQ"
        [attr.x2]="anchoTotal() - PAD_DER"
        [attr.y1]="ALTO - PAD_INF"
        [attr.y2]="ALTO - PAD_INF"
        class="base"
      />
    </svg>
  `,
  styles: `
    :host {
      display: block;
    }

    svg {
      display: block;
      width: 100%;
      height: auto;
    }

    .barra {
      fill: var(--azul-200);
      transition: fill var(--dur-1) var(--ease);
    }

    .barra:hover {
      fill: var(--azul-300);
    }

    .barra.actual,
    .barra.actual:hover {
      fill: var(--azul-600);
    }

    .guia {
      stroke: var(--ink-100);
      stroke-width: 1;
      stroke-dasharray: 3 4;
    }

    .base {
      stroke: var(--ink-200);
      stroke-width: 1;
    }

    .escala,
    .cifra {
      font-family: var(--font-data);
      font-size: 9.5px;
      fill: var(--ink-400);
    }

    .mes {
      font-size: 10.5px;
      fill: var(--ink-400);
    }

    .mes-actual {
      fill: var(--ink-900);
      font-weight: 700;
    }
  `,
})
export class GraficoBarras {
  // `readonly`: la serie puede venir del servidor o calculada en el cliente
  // —desde D2 el panel la rehace cuando hay un recorte— y esa segunda sale de un
  // `computed`, que devuelve lecturas de solo lectura. El gráfico no la toca.
  readonly datos = input.required<readonly PuntoSerieMensual[]>();

  protected readonly ALTO = ALTO;
  protected readonly PAD_IZQ = PAD_IZQ;
  protected readonly PAD_DER = PAD_DER;
  protected readonly PAD_INF = PAD_INF;

  protected readonly anchoTotal = computed(() => {
    const n = this.datos().length;
    return PAD_IZQ + PAD_DER + n * ANCHO_BARRA + Math.max(0, n - 1) * SEPARACION;
  });

  /** Tope de escala redondeado al múltiplo de 5 superior (mínimo 5). */
  protected readonly maxEscala = computed(() => {
    const max = Math.max(...this.datos().map((d) => d.valor), 1);
    return Math.max(5, Math.ceil(max / 5) * 5);
  });

  protected readonly barras = computed<BarraCalculada[]>(() => {
    const areaAlto = ALTO - PAD_SUP - PAD_INF;
    const max = this.maxEscala();
    return this.datos().map((d, i) => {
      const altoPx = Math.max(2, Math.round((d.valor / max) * areaAlto));
      const x = PAD_IZQ + i * (ANCHO_BARRA + SEPARACION);
      const y = PAD_SUP + areaAlto - altoPx;
      // El remate era de 2 sobre una barra de 20 de ancho: a tamaño real no se
      // distinguía de un canto recto. Con 5 se lee redondeado sin llegar a
      // lozenge —la mitad del ancho, 10, sería eso—. El mínimo con `altoPx`
      // evita que una barra de valor 1 se deforme en una gota.
      const r = Math.min(5, altoPx);
      const ruta =
        `M${x},${y + r} q0,-${r} ${r},-${r} h${ANCHO_BARRA - 2 * r} ` +
        `q${r},0 ${r},${r} v${altoPx - r} h${-ANCHO_BARRA} z`;
      return {
        ruta,
        centro: x + ANCHO_BARRA / 2,
        yCifra: y - 6,
        mes: d.mes,
        valor: d.valor,
        esActual: i === this.datos().length - 1,
      };
    });
  });

  protected readonly guias = computed(() => {
    const areaAlto = ALTO - PAD_SUP - PAD_INF;
    const max = this.maxEscala();
    return [max, max / 2].map((valor) => ({
      valor,
      y: PAD_SUP + areaAlto - (valor / max) * areaAlto,
    }));
  });

  protected readonly descripcion = computed(() => {
    const total = this.datos().reduce((suma, d) => suma + d.valor, 0);
    return `Envíos de proyectos por mes: ${total} en los últimos ${this.datos().length} meses`;
  });
}
