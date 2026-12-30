import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  TemplateRef,
  computed,
  effect,
  input,
  model,
  signal,
  viewChild,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';

/** Una página del apartado. El identificador viaja en la URL. */
export interface PaginaDeAnalisis {
  readonly id: string;
  readonly etiqueta: string;
}

/** Cuánto se aparta el puntero antes de considerar que se está arrastrando. */
const UMBRAL_DE_ARRASTRE = 6;

/**
 * La fila de botones y el carril de páginas, sincronizados en los dos sentidos.
 *
 * <p><strong>Es un patrón de pestañas, y se trata como tal.</strong> La forma la
 * da la fila de botones sobre el fondo —no dentro de una tarjeta—, pero por
 * dentro son `tablist`/`tab`/`tabpanel` con foco itinerante y flechas: si se
 * hiciera con `div`s bonitos, quien navega con teclado o con lector se quedaría
 * sin la mitad del apartado.
 *
 * <p><strong>Sincronía en los dos sentidos.</strong> Al pulsar un botón el carril
 * se desliza hasta esa página; al deslizar, el botón activo cambia mientras el
 * dedo o el ratón siguen moviéndose, no al final. Son la misma señal —el índice
 * visible— leída desde dos sitios.
 *
 * <p><strong>Nada avanza solo</strong> y la transición se apaga si el sistema
 * pide menos movimiento: una animación que no se puede desactivar no es un
 * detalle de gusto, es un problema de accesibilidad.
 *
 * <p><strong>No monta las seis páginas.</strong> Solo la visible y sus vecinas;
 * las demás ocupan su sitio vacías hasta que se acercan. Seis tableros vivos a
 * la vez convierten el deslizamiento en una animación a tirones, y entonces el
 * patrón entero deja de tener sentido.
 */
@Component({
  selector: 'app-navegacion-deslizante',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [NgTemplateOutlet],
  templateUrl: './navegacion-deslizante.html',
  styleUrl: './navegacion-deslizante.scss',
})
export class NavegacionDeslizante {
  readonly paginas = input.required<readonly PaginaDeAnalisis[]>();

  /** La página visible. La fuente de verdad es de quien lo use —aquí, la URL—. */
  readonly activa = model.required<string>();

  /** Qué se pinta dentro de cada página. Recibe la página como contexto. */
  readonly contenido = input.required<TemplateRef<{ $implicit: PaginaDeAnalisis }>>();

  private readonly carril = viewChild.required<ElementRef<HTMLElement>>('carril');
  private readonly listaDePestanas = viewChild.required<ElementRef<HTMLElement>>('pestanas');

  /** Índices montados: la visible y las contiguas. */
  protected readonly montadas = signal<ReadonlySet<number>>(new Set([0, 1]));

  /** Evita que el desplazamiento que provoca una pulsación se lea como gesto. */
  private desplazandoPorOrden = false;
  private arrastre: { x: number; desde: number; arrastrando: boolean } | null = null;

  protected readonly indice = computed(() => {
    const encontrado = this.paginas().findIndex((pagina) => pagina.id === this.activa());
    return encontrado >= 0 ? encontrado : 0;
  });

  protected readonly total = computed(() => this.paginas().length);

  protected readonly etiquetaActiva = computed(() => this.paginas()[this.indice()]?.etiqueta ?? '');

  constructor() {
    // La página puede cambiar desde fuera —un enlace compartido, el botón de
    // atrás—, y entonces el carril tiene que ir a buscarla.
    effect(() => {
      const indice = this.indice();
      this.actualizarMontadas(indice);
      this.desplazarHasta(indice);
    });
  }

  protected esActiva(pagina: PaginaDeAnalisis): boolean {
    return pagina.id === this.activa();
  }

  protected estaMontada(indice: number): boolean {
    return this.montadas().has(indice);
  }

  /** Abre una página por su posición y deja el foco en su botón. */
  protected mostrar(indice: number, moverFoco = false): void {
    const pagina = this.paginas()[indice];
    if (!pagina) {
      return;
    }
    this.activa.set(pagina.id);
    if (moverFoco) {
      this.enfocarPestana(indice);
    }
  }

  /**
   * Flechas entre pestañas, con activación inmediata.
   *
   * Es lo que espera quien conoce el patrón: la flecha cambia de pestaña, no
   * solo de foco. `Home` y `End` van a los extremos, que con seis páginas ahorra
   * el mismo recorrido que el botón de la primera.
   */
  protected alPulsarTecla(evento: KeyboardEvent): void {
    const ultimo = this.total() - 1;
    const destino = {
      ArrowRight: this.indice() < ultimo ? this.indice() + 1 : 0,
      ArrowLeft: this.indice() > 0 ? this.indice() - 1 : ultimo,
      Home: 0,
      End: ultimo,
    }[evento.key];

    if (destino === undefined) {
      return;
    }
    evento.preventDefault();
    this.mostrar(destino, true);
  }

  /** El carril se movió: se lee qué página manda ahora. */
  protected alDesplazar(): void {
    if (this.desplazandoPorOrden) {
      return;
    }
    const carril = this.carril().nativeElement;
    const ancho = carril.clientWidth || 1;
    const visible = Math.round(carril.scrollLeft / ancho);
    const pagina = this.paginas()[visible];

    if (pagina && pagina.id !== this.activa()) {
      this.activa.set(pagina.id);
    }
  }

  // ----- Arrastre con el ratón ---------------------------------------------
  // El carril ya se desplaza solo con rueda horizontal, trackpad o dedo. Esto
  // añade el arrastre del ratón, que es lo que el encargo pedía, y lo hace con
  // dos cautelas: no empieza sobre algo que se pueda pulsar —un botón dentro de
  // una gráfica dejaría de funcionar— y exige un umbral de movimiento, para que
  // un clic tembloroso no se lea como gesto.

  protected alPresionar(evento: PointerEvent): void {
    if (evento.button !== 0 || this.sobreAlgoInteractivo(evento.target)) {
      return;
    }
    this.arrastre = {
      x: evento.clientX,
      desde: this.carril().nativeElement.scrollLeft,
      arrastrando: false,
    };
  }

  protected alMover(evento: PointerEvent): void {
    if (!this.arrastre) {
      return;
    }
    const recorrido = evento.clientX - this.arrastre.x;
    if (!this.arrastre.arrastrando && Math.abs(recorrido) < UMBRAL_DE_ARRASTRE) {
      return;
    }
    this.arrastre.arrastrando = true;
    evento.preventDefault();
    this.carril().nativeElement.scrollLeft = this.arrastre.desde - recorrido;
  }

  protected alSoltar(): void {
    if (!this.arrastre) {
      return;
    }
    const arrastraba = this.arrastre.arrastrando;
    this.arrastre = null;
    if (arrastraba) {
      // Al soltar se encaja en la página más cercana, que es la que el botón
      // activo ya está señalando desde que se cruzó la mitad.
      this.desplazarHasta(this.indice());
    }
  }

  private sobreAlgoInteractivo(destino: EventTarget | null): boolean {
    return (
      destino instanceof Element &&
      destino.closest('button, a, input, select, textarea, [tabindex]') !== null
    );
  }

  private enfocarPestana(indice: number): void {
    const botones = this.listaDePestanas().nativeElement.querySelectorAll('button');
    botones.item(indice)?.focus();
  }

  private actualizarMontadas(indice: number): void {
    const vecinas = new Set(
      [indice - 1, indice, indice + 1].filter(
        (candidato) => candidato >= 0 && candidato < this.total(),
      ),
    );
    // Se suman a las que ya estaban: desmontar una página que el lector acaba de
    // ver le devolvería un tablero en blanco al volver sobre sus pasos.
    this.montadas.update((previas) => new Set([...previas, ...vecinas]));
  }

  private desplazarHasta(indice: number): void {
    const carril = this.carril().nativeElement;
    const destino = indice * carril.clientWidth;
    if (Math.abs(carril.scrollLeft - destino) < 2) {
      return;
    }

    this.desplazandoPorOrden = true;
    carril.scrollTo({ left: destino, behavior: this.movimientoPermitido() ? 'smooth' : 'auto' });

    // El desplazamiento suave no avisa de que terminó en todos los navegadores;
    // se suelta el pestillo cuando el carril deja de moverse.
    const soltar = () => {
      this.desplazandoPorOrden = false;
      carril.removeEventListener('scrollend', soltar);
    };
    if ('onscrollend' in carril) {
      carril.addEventListener('scrollend', soltar, { once: true });
    } else {
      setTimeout(soltar, 400);
    }
  }

  private movimientoPermitido(): boolean {
    return !globalThis.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
  }
}
