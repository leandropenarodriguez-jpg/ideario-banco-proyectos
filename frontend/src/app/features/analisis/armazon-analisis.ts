import { ChangeDetectionStrategy, Component, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink, convertToParamMap } from '@angular/router';

import { SesionService } from '../../core/auth/sesion.service';
import { usarEscalaCompacta } from '../../layout/escala-compacta';
import {
  Recorte,
  comoParametros,
  desdeParametros,
  estaRecortado,
} from '../../shared/filtros/recorte-en-url';
import { hace } from '../../shared/formato/tiempo-relativo';
import { Icono } from '../../shared/ui/icono/icono';
import { Marca } from '../../shared/ui/marca/marca';
import { FiltrosDelTablero } from './filtros-del-tablero';
import { NavegacionDeslizante, PaginaDeAnalisis } from './navegacion-deslizante';
import { EstadoYTiempo } from './paginas/estado-y-tiempo';
import { SeleccionDeProyectos } from './paginas/seleccion-de-proyectos';
import { TableroService } from './tablero.service';

/**
 * Las páginas que existen hoy.
 *
 * <p>Solo una: D1 entrega el armazón y «Estado y tiempo». Las demás llegan en
 * D3, y no se declaran antes: una pestaña que abre una página vacía es peor que
 * no tenerla, igual que una entrada de menú que no lleva a nada.
 */
const PAGINAS: readonly PaginaDeAnalisis[] = [
  { id: 'estado-y-tiempo', etiqueta: 'Estado y tiempo' },
];

/** Las dos cosas que puede estar haciendo el panel central. */
type VistaDelApartado = 'tablero' | 'seleccion';

/**
 * El apartado de análisis: navegación propia, no una pantalla más.
 *
 * <p>Mantiene la barra lateral a la izquierda, pero con <strong>sus</strong>
 * funciones, no las del sistema; y con una salida evidente de vuelta, porque una
 * navegación nueva de la que no se sabe salir es una trampa.
 *
 * <p><strong>El estado vive en la URL</strong> —qué página, qué recorte y qué
 * proyectos están elegidos—, que es lo que permite compartir un análisis. Sin
 * eso, la mitad de para qué existe el apartado se pierde. Y es también lo que
 * hace que los filtros sobrevivan a recargar: quien recarga con veintitrés
 * proyectos elegidos y ocho ejes puestos no los vuelve a armar.
 *
 * <p><strong>«Selección» aparece cuando hace falta.</strong> La barra lateral
 * arranca con «Tablero» solo; la segunda entrada se añade al pulsar «Añadir
 * proyecto al análisis» o al llegar con proyectos ya elegidos. Una entrada de
 * menú permanente para algo que la mayoría de las veces no se usa engorda la
 * navegación de todos por la tarea de unos pocos.
 */
@Component({
  selector: 'app-armazon-analisis',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [TableroService],
  imports: [
    RouterLink,
    FiltrosDelTablero,
    Icono,
    Marca,
    NavegacionDeslizante,
    EstadoYTiempo,
    SeleccionDeProyectos,
  ],
  templateUrl: './armazon-analisis.html',
  styleUrl: './armazon-analisis.scss',
})
export class ArmazonAnalisis {
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly sesion = inject(SesionService);
  protected readonly tablero = inject(TableroService);

  protected readonly paginas = PAGINAS;

  private readonly parametros = toSignal(this.ruta.queryParamMap, {
    initialValue: convertToParamMap({}),
  });

  /** La página abierta. Si llega una desconocida, se cae a la primera. */
  protected readonly pagina = computed(() => {
    const pedida = this.parametros().get('pagina');
    return PAGINAS.some((candidata) => candidata.id === pedida)
      ? (pedida as string)
      : PAGINAS[0].id;
  });

  /**
   * El recorte, leído de la URL en cada navegación.
   *
   * <p>La URL es la fuente y no una copia de un estado interno: así el botón de
   * atrás deshace un filtro, recargar lo conserva y pegar una dirección lo
   * restituye. Con el estado dentro del componente, las tres cosas fallan y
   * ninguna da error.
   */
  protected readonly recorte = computed(() => desdeParametros(this.parametros()));

  protected readonly hayRecorte = computed(() => estaRecortado(this.recorte()));

  protected readonly vista = computed<VistaDelApartado>(() =>
    this.parametros().get('vista') === 'seleccion' ? 'seleccion' : 'tablero',
  );

  /**
   * Si «Selección» se enseña en la barra lateral.
   *
   * <p>Se queda puesta una vez abierta aunque se vuelva al tablero: quien acaba
   * de elegir proyectos va a querer volver a la lista, y hacer desaparecer la
   * entrada que se acaba de usar obliga a buscar otra vez por dónde se entraba.
   */
  private readonly seleccionAbierta = signal(false);

  protected readonly hayQueEnsenarSeleccion = computed(
    () =>
      this.seleccionAbierta() ||
      this.vista() === 'seleccion' ||
      this.recorte().proyectos.length > 0,
  );

  protected readonly volverA = computed(() =>
    this.sesion.usuario()?.rol === 'administrador' ? '/admin/proyectos' : '/autor/panel',
  );

  protected readonly actualizado = computed(() => {
    const marca = this.tablero.ultimaActualizacion();
    return marca ? hace(marca.toISOString(), new Date()) : null;
  });

  constructor() {
    // El apartado vive fuera del `Shell`, pero es puesto de trabajo igual: sin
    // esto sería la única pantalla con sesión dibujada a tamaño natural, y
    // justamente la más densa de todas.
    usarEscalaCompacta();
    // El armazón es el único que escribe el recorte en el servicio: las páginas
    // lo leen de ahí y no vuelven a interpretar la URL cada una por su cuenta.
    effect(() => this.tablero.fijarRecorte(this.recorte()));
  }

  /** Cambiar de página reescribe la URL: así se comparte y el atrás funciona. */
  protected abrirPagina(id: string): void {
    if (id === this.pagina()) {
      return;
    }
    void this.navegar({ pagina: id });
  }

  protected abrirVista(vista: VistaDelApartado): void {
    if (vista === 'seleccion') {
      this.seleccionAbierta.set(true);
    }
    if (vista === this.vista()) {
      return;
    }
    void this.navegar({ vista: vista === 'tablero' ? null : vista });
  }

  /**
   * El recorte, de vuelta a la URL.
   *
   * <p>`replaceUrl` cuando solo cambia el recorte: sin él, tres clics en tres
   * chips dejan tres entradas en el historial y el botón de atrás obliga a
   * pulsarlo tres veces para volver a de dónde se venía. Un cambio de filtro no
   * es un cambio de sitio.
   */
  protected cambiarRecorte(recorte: Recorte): void {
    void this.router.navigate([], {
      relativeTo: this.ruta,
      queryParams: comoParametros(recorte),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  /** Lo que escribe el panel de selección: solo la lista de elegidos. */
  protected cambiarElegidos(proyectos: readonly string[]): void {
    this.cambiarRecorte({ ...this.recorte(), proyectos });
  }

  protected recargar(): void {
    this.tablero.recargar();
  }

  private navegar(queryParams: Record<string, string | null>): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.ruta,
      queryParams,
      queryParamsHandling: 'merge',
    });
  }
}
