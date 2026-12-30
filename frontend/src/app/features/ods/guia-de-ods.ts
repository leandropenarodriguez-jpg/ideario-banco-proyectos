import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink, convertToParamMap } from '@angular/router';

import { SesionService } from '../../core/auth/sesion.service';
import { OdsService } from '../../core/data/ods.service';
import { ObjetivoDesarrolloSostenible } from '../../core/models/modelos';
import { tintaSobre } from '../../shared/formato/contraste';
import { EstadoError } from '../../shared/ui/estado-error/estado-error';
import { Icono, NombreIcono } from '../../shared/ui/icono/icono';
import { Skeleton } from '../../shared/ui/skeleton/skeleton';
import { CabeceraPublica } from '../publico/cabecera/cabecera-publica';
import { FichaEditorialOds, avisoDePrecision, fichaEditorialDe } from './catalogo-editorial-ods';

type EstadoDeLaPagina = 'cargando' | 'datos' | 'error';

/** Un ODS con todo lo que la guía sabe de él: lo del servidor y lo editorial. */
export interface OdsEnLaGuia {
  readonly numero: number;
  readonly nombre: string;
  readonly color: string;
  /** La tinta que se lee sobre su color, medida y no elegida a ojo. */
  readonly tinta: string;
  readonly icono: NombreIcono;
  readonly ficha: FichaEditorialOds | null;
}

/**
 * La guía de los ODS. Material educativo público y sin sesión.
 *
 * <p><strong>Los diecisiete se alcanzan sin el recorrido.</strong> La rejilla
 * está entera y siempre visible, y el detalle es una forma de leerlos con calma,
 * no el único camino.
 */
@Component({
  selector: 'app-guia-de-ods',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, CabeceraPublica, EstadoError, Icono, Skeleton],
  templateUrl: './guia-de-ods.html',
  styleUrl: './guia-de-ods.scss',
})
export class GuiaDeOds {
  private readonly ods = inject(OdsService);
  private readonly sesion = inject(SesionService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);

  private readonly panel = viewChild<ElementRef<HTMLElement>>('panelDetalle');

  protected readonly estado = signal<EstadoDeLaPagina>('cargando');
  protected readonly catalogo = signal<readonly OdsEnLaGuia[]>([]);

  protected readonly autenticado = this.sesion.autenticado;
  protected readonly rutaPanel = computed(() =>
    this.sesion.usuario()?.rol === 'administrador' ? '/admin/panel' : '/autor/panel',
  );

  /**
   * Cuál se está leyendo. <strong>Vive en la URL</strong>, no en una señal
   * suelta: así se puede compartir el enlace de un objetivo concreto, el botón
   * de atrás devuelve al anterior y recargar no pierde el sitio.
   */
  private readonly parametros = toSignal(this.ruta.queryParamMap, {
    initialValue: convertToParamMap({}),
  });

  protected readonly numeroElegido = computed(() => {
    const total = this.catalogo().length;
    const pedido = Number.parseInt(this.parametros().get('ods') ?? '', 10);
    return Number.isInteger(pedido) && pedido >= 1 && (total === 0 || pedido <= total) ? pedido : 1;
  });

  protected readonly elegido = computed<OdsEnLaGuia | null>(
    () => this.catalogo().find((objetivo) => objetivo.numero === this.numeroElegido()) ?? null,
  );

  protected readonly posicion = computed(
    () => this.catalogo().findIndex((objetivo) => objetivo.numero === this.numeroElegido()) + 1,
  );

  protected readonly total = computed(() => this.catalogo().length);

  protected readonly avisoDePrecision = computed(() => {
    const ficha = this.elegido()?.ficha;
    return ficha ? avisoDePrecision(ficha.precisionAutomatica) : null;
  });

  constructor() {
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    try {
      const catalogo = await this.ods.catalogo();
      this.catalogo.set(catalogo.map((objetivo) => this.componer(objetivo)));
      this.estado.set('datos');
    } catch {
      this.estado.set('error');
    }
  }

  /** Abre un objetivo y lleva el foco al panel, para no dejarlo en la rejilla. */
  protected async elegir(numero: number): Promise<void> {
    await this.router.navigate([], {
      relativeTo: this.ruta,
      queryParams: { ods: numero },
      queryParamsHandling: 'merge',
    });
    this.panel()?.nativeElement.focus();
  }

  protected anterior(): void {
    void this.elegir(this.numeroElegido() > 1 ? this.numeroElegido() - 1 : this.total());
  }

  protected siguiente(): void {
    void this.elegir(this.numeroElegido() < this.total() ? this.numeroElegido() + 1 : 1);
  }

  /** Flechas del teclado dentro del panel, como en cualquier visor. */
  protected alPulsarTecla(evento: KeyboardEvent): void {
    if (evento.key === 'ArrowLeft') {
      evento.preventDefault();
      this.anterior();
    } else if (evento.key === 'ArrowRight') {
      evento.preventDefault();
      this.siguiente();
    }
  }

  protected esElegido(numero: number): boolean {
    return numero === this.numeroElegido();
  }

  private componer(objetivo: ObjetivoDesarrolloSostenible): OdsEnLaGuia {
    return {
      numero: objetivo.numero,
      nombre: objetivo.nombre,
      color: objetivo.color,
      // La tinta se decide midiendo el contraste contra el color oficial, que no
      // elegimos nosotros: sobre el amarillo del 7 hay que escribir en oscuro y
      // sobre el azul del 17 en claro, y a ojo eso se falla.
      tinta: tintaSobre(objetivo.color),
      icono: `ods-${objetivo.numero}` as NombreIcono,
      ficha: fichaEditorialDe(objetivo.numero),
    };
  }
}
