import {
  DestroyRef,
  Directive,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  signal,
} from '@angular/core';

/**
 * Cuánto hay que mover el ratón para que deje de ser una pulsación.
 *
 * <p>Tres píxeles: por debajo de eso es el temblor normal de una mano al hacer
 * clic, y contarlo como arrastre haría que pulsar una ficha fallara a veces sin
 * motivo aparente. Por encima, la intención de deslizar es inequívoca.
 */
const UMBRAL_DE_ARRASTRE = 3;

/**
 * Un contenedor que se desliza en horizontal agarrándolo con el ratón, y que
 * sabe decir por dónde va.
 *
 * <p><strong>Por qué es una directiva y no está dentro del componente.</strong>
 * La mecánica —arrastrar, medir, no confundir un arrastre con un clic— no tiene
 * nada que ver con lo que se transporta. Escrita dentro de un componente hay
 * que volver a escribirla en el siguiente, y con ella se copian sus dos trampas
 * (abajo). Aquí se resuelven una vez y se prueban una vez.
 *
 * <p><strong>Trampa 1: capturar el puntero mata el clic.</strong> Capturarlo en
 * {@code pointerdown} redirige a este elemento todo lo que venga después —el
 * {@code pointerup} incluido—, así que el navegador calcula el {@code click}
 * sobre el contenedor y no sobre el botón que había debajo: pulsar deja de
 * hacer nada, sin error ninguno. La captura espera a que haya arrastre de
 * verdad.
 *
 * <p><strong>Trampa 2: un arrastre termina en clic.</strong> Al soltar, el
 * navegador dispara {@code click} sobre lo que quedara bajo el cursor, así que
 * deslizar abriría un elemento al azar. Se apaga aquí, en fase de captura, para
 * que el componente que la usa no tenga que acordarse de comprobarlo en cada
 * manejador.
 *
 * <p>El dedo no se toca: un contenedor con desplazamiento ya se arrastra solo
 * en pantallas táctiles, y capturar el puntero táctil le quitaría el impulso y
 * el rebote que trae el navegador.
 */
@Directive({
  selector: '[appCarrusel]',
  standalone: true,
  exportAs: 'carrusel',
  host: {
    '(scroll)': 'medir()',
    '(pointerdown)': 'empezar($event)',
    '(pointermove)': 'seguir($event)',
    '(pointerup)': 'soltar($event)',
    '(pointercancel)': 'soltar($event)',
    '[class.arrastrando]': 'arrastrando()',
  },
})
export class CarruselArrastrable {
  private readonly elemento = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly destruir = inject(DestroyRef);

  protected readonly arrastrando = signal(false);

  /** Lo medido, no lo supuesto: de aquí salen los puntos y las flechas. */
  readonly desplazamiento = signal(0);
  readonly anchoVisible = signal(0);
  readonly anchoTotal = signal(0);
  /** Qué hijo ocupa el centro de la ventana visible. */
  readonly indiceVisible = signal(0);

  /**
   * Los indicadores solo existen si hay algo fuera de la vista, y se miden: un
   * control siempre presente que a veces no hace nada es peor que no tenerlo,
   * porque enseña a desconfiar de los controles.
   */
  readonly hayCarrusel = computed(() => this.anchoTotal() - this.anchoVisible() > 1);
  readonly puedeRetroceder = computed(() => this.desplazamiento() > 1);
  readonly puedeAvanzar = computed(
    () => this.desplazamiento() + this.anchoVisible() < this.anchoTotal() - 1,
  );

  private readonly movimientoReducido =
    typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;

  private arrastre: { origen: number; desde: number; movido: boolean } | null = null;
  private huboArrastre = false;

  constructor() {
    const anfitrion = this.elemento.nativeElement;

    // Fase de captura: el clic viaja contenedor → botón, así que pararlo aquí
    // es lo único que impide que llegue al botón. En fase de burbuja ya sería
    // tarde.
    const apagarElClicDelArrastre = (evento: Event): void => {
      if (!this.huboArrastre) {
        return;
      }
      this.huboArrastre = false;
      evento.stopPropagation();
      evento.preventDefault();
    };
    anfitrion.addEventListener('click', apagarElClicDelArrastre, { capture: true });
    this.destruir.onDestroy(() =>
      anfitrion.removeEventListener('click', apagarElClicDelArrastre, { capture: true }),
    );

    afterNextRender(() => {
      this.medir();

      // Se comprueba que existan antes de usarlos: esto corre dentro de un
      // gancho de render, y ahí una excepción no se queda en su línea, aborta
      // el resto del gancho. Sin observadores el carrusel sigue arrastrándose:
      // pierde la remedida, no el gesto.
      const porTamano =
        typeof ResizeObserver === 'function' ? new ResizeObserver(() => this.medir()) : null;
      porTamano?.observe(anfitrion);

      // Y por CONTENIDO: se entra en otro departamento, se quita un bloque. La
      // directiva no ve las entradas del componente, así que mira el DOM, que
      // es lo que de verdad cambia. Leer `scrollWidth` fuerza el recálculo de
      // la maqueta, así que la medida no llega adelantada.
      const porContenido =
        typeof MutationObserver === 'function' ? new MutationObserver(() => this.medir()) : null;
      porContenido?.observe(anfitrion, { childList: true, subtree: true });

      this.destruir.onDestroy(() => {
        porTamano?.disconnect();
        porContenido?.disconnect();
      });
    });
  }

  protected empezar(evento: PointerEvent): void {
    if (evento.pointerType !== 'mouse' || evento.button !== 0 || !this.hayCarrusel()) {
      return;
    }
    this.arrastre = {
      origen: evento.clientX,
      desde: this.elemento.nativeElement.scrollLeft,
      movido: false,
    };
  }

  protected seguir(evento: PointerEvent): void {
    const arrastre = this.arrastre;
    if (!arrastre) {
      return;
    }
    const anfitrion = this.elemento.nativeElement;
    const recorrido = evento.clientX - arrastre.origen;
    if (!arrastre.movido && Math.abs(recorrido) > UMBRAL_DE_ARRASTRE) {
      arrastre.movido = true;
      this.arrastrando.set(true);
      // Ahora sí: ya no hay clic que estropear, y la captura es lo que permite
      // seguir arrastrando aunque el ratón se salga del carrusel.
      anfitrion.setPointerCapture(evento.pointerId);
    }
    if (!arrastre.movido) {
      return;
    }
    // Al revés que el ratón: el contenido sigue a la mano, no huye de ella. Es
    // lo que hace que se sienta como agarrar la tira y no como empujar una
    // barra.
    anfitrion.scrollLeft = arrastre.desde - recorrido;
  }

  protected soltar(evento: PointerEvent): void {
    const arrastre = this.arrastre;
    if (!arrastre) {
      return;
    }
    const anfitrion = this.elemento.nativeElement;
    // Se pregunta por la captura solo si hubo arrastre, porque solo entonces se
    // tomó. Preguntarlo siempre es preguntar por algo que no ocurrió.
    if (arrastre.movido && anfitrion.hasPointerCapture(evento.pointerId)) {
      anfitrion.releasePointerCapture(evento.pointerId);
    }
    this.huboArrastre = arrastre.movido;
    this.arrastre = null;
    this.arrastrando.set(false);
  }

  /**
   * Avanza casi una pantalla, no exactamente una: dejar a la vista un elemento
   * de la pantalla anterior es lo que permite saber que no se saltó nada.
   */
  mover(direccion: -1 | 1): void {
    const anfitrion = this.elemento.nativeElement;
    anfitrion.scrollBy({
      left: direccion * Math.max(120, anfitrion.clientWidth * 0.8),
      behavior: this.movimientoReducido ? 'auto' : 'smooth',
    });
  }

  /** Trae al centro el hijo que se pide. Lo usan los puntos indicadores. */
  irA(indice: number): void {
    const anfitrion = this.elemento.nativeElement;
    const hijo = anfitrion.children[indice] as HTMLElement | undefined;
    if (!hijo) {
      return;
    }
    const centrado = hijo.offsetLeft - (anfitrion.clientWidth - hijo.offsetWidth) / 2;
    anfitrion.scrollTo({
      left: Math.max(0, centrado),
      behavior: this.movimientoReducido ? 'auto' : 'smooth',
    });
  }

  medir(): void {
    const anfitrion = this.elemento.nativeElement;
    this.desplazamiento.set(anfitrion.scrollLeft);
    this.anchoVisible.set(anfitrion.clientWidth);
    this.anchoTotal.set(anfitrion.scrollWidth);
    this.indiceVisible.set(this.hijoEnElCentro(anfitrion));
  }

  /**
   * El hijo cuyo punto medio queda más cerca del centro de la ventana visible.
   *
   * <p>No vale «el primero que se vea»: con dos bloques a la vista y uno
   * cortado por la mitad, el primero visible es el que se está abandonando. El
   * centro dice qué se está mirando.
   *
   * <p>Depende de que el carrusel sea el {@code offsetParent} de sus hijos —lo
   * fija la hoja de estilos con {@code position: relative}—, porque
   * {@code offsetLeft} se mide contra él.
   */
  private hijoEnElCentro(anfitrion: HTMLElement): number {
    const ultimo = anfitrion.children.length - 1;
    if (ultimo < 0) {
      return 0;
    }
    // En los extremos manda el extremo, no el centro.
    //
    // Con la tira al final y dos bloques a la vista, el punto medio de la ventana
    // puede caer sobre el penúltimo: el indicador decía «vas por el segundo»
    // mientras el último estaba entero delante. Al tope de la tira se está en el
    // último, y eso es lo que hace cualquier carrusel.
    if (anfitrion.scrollLeft <= 1) {
      return 0;
    }
    if (anfitrion.scrollLeft + anfitrion.clientWidth >= anfitrion.scrollWidth - 1) {
      return ultimo;
    }
    const centro = anfitrion.scrollLeft + anfitrion.clientWidth / 2;
    let elegido = 0;
    let menorDistancia = Number.POSITIVE_INFINITY;
    for (let indice = 0; indice < anfitrion.children.length; indice += 1) {
      const hijo = anfitrion.children[indice] as HTMLElement;
      const distancia = Math.abs(hijo.offsetLeft + hijo.offsetWidth / 2 - centro);
      if (distancia < menorDistancia) {
        menorDistancia = distancia;
        elegido = indice;
      }
    }
    return elegido;
  }
}
