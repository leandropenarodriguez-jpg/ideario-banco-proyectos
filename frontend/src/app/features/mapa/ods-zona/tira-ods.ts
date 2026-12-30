import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  afterRenderEffect,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';

import { ConteoOdsAgregado } from '../../../core/models/modelos';
import { Icono } from '../../../shared/ui/icono/icono';
import { tintaSobre } from '../../../shared/formato/contraste';

/**
 * La contribución ODS de una zona, en fichas de dominó.
 *
 * <p><strong>Qué reemplaza y por qué.</strong> Antes eran pastillas
 * horizontales de dos números pegados —un cuadro de color con el número del
 * objetivo y, al lado, la cantidad de proyectos—. Ese formato tiene dos fallos
 * que no se arreglan estrechándolo: los dos números se leen como uno solo
 * («4 1» parece un 41 o una fracción), y el único dato que dice de qué objetivo
 * se habla es el color, así que quien no se sepa de memoria los diecisiete
 * colores de Naciones Unidas no puede leer la fila. El color no puede ser el
 * único portador del significado.
 *
 * <p><strong>Qué hace la ficha.</strong> Parte el dato en dos mitades con una
 * cresta entre ellas, como una ficha de dominó. Arriba, sobre el color oficial
 * del objetivo, va escrito literalmente <em>ODS</em> y su número: eso convierte
 * el color en refuerzo y no en clave. Abajo, sobre papel, la cantidad con su
 * unidad escrita. Ninguna de las dos mitades depende de la otra para leerse, y
 * la asimetría entre «ODS 4» y «3 proyectos» impide confundirlas.
 *
 * <p><strong>La tinta se calcula, no se elige.</strong> Los colores son de
 * Naciones Unidas y hay amarillos y verdes oscuros en la misma serie. La tinta
 * sale de {@link tintaSobre}, que mide contraste WCAG de verdad; la fórmula de
 * brillo que había antes en el mapa falla en varios de los diecisiete.
 *
 * <p><strong>Se abre con un clic, no con doble clic.</strong> El doble clic no
 * existe en pantallas táctiles, no tiene ninguna señal que lo anuncie y no es
 * alcanzable con teclado. Cada ficha es un botón: clic, Intro o Espacio.
 */
/**
 * Cuánto hay que mover el ratón para que deje de ser una pulsación.
 *
 * <p>Tres píxeles: por debajo de eso es el temblor normal de una mano al hacer
 * clic, y contarlo como arrastre haría que abrir una ficha fallara a veces sin
 * motivo aparente. Por encima, la intención de deslizar es inequívoca.
 */
const UMBRAL_DE_ARRASTRE = 3;

@Component({
  selector: 'app-tira-ods',
  standalone: true,
  imports: [Icono],
  templateUrl: './tira-ods.html',
  styleUrl: './tira-ods.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TiraOds {
  private readonly destruir = inject(DestroyRef);

  readonly contribuciones = input.required<readonly ConteoOdsAgregado[]>();
  /** Para la etiqueta accesible: «…en Magdalena». */
  readonly zona = input.required<string>();

  readonly abrir = output<ConteoOdsAgregado>();

  private readonly pista = viewChild.required<ElementRef<HTMLElement>>('pista');

  /**
   * Los flechados solo existen si hay algo fuera de la vista, y se miden: un
   * par de flechas siempre presentes que a veces no hacen nada es peor que no
   * tenerlas, porque enseña a desconfiar de los controles.
   */
  protected readonly desplazamiento = signal(0);
  protected readonly anchoVisible = signal(0);
  protected readonly anchoTotal = signal(0);

  protected readonly hayCarrusel = computed(() => this.anchoTotal() - this.anchoVisible() > 1);
  protected readonly puedeRetroceder = computed(() => this.desplazamiento() > 1);
  protected readonly puedeAvanzar = computed(
    () => this.desplazamiento() + this.anchoVisible() < this.anchoTotal() - 1,
  );

  private readonly movimientoReducido =
    typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;

  constructor() {
    // Tres disparadores, uno por cada forma real de que la medida quede vieja.
    // Ninguno cubre a los otros dos.

    // 1. Cambia el CONTENIDO: se entra en otro departamento y la tira pasa de
    //    dos objetivos a nueve sin que nadie toque el ancho ni desplace nada.
    //    El componente se reutiliza —solo cambia la entrada— así que un gancho
    //    de «primer render» no vuelve a correr y las flechas se quedarían
    //    contando los objetivos del departamento anterior.
    afterRenderEffect(() => {
      this.contribuciones();
      this.medir();
    });

    // 2. Cambia la POSICIÓN: eso lo declara la plantilla con `(scroll)`. Ver
    //    ahí por qué no se cuelga a mano.

    afterNextRender(() => {
      const elemento = this.pista().nativeElement;
      this.medir();

      // 3. Cambia el ANCHO sin tocar el contenido: se pliega el mapa, se gira
      //    el teléfono, se estrecha la ventana.
      //
      // Se comprueba que exista antes de usarlo: esto corre dentro de un gancho
      // de render, y ahí una excepción no se queda en su línea, aborta el resto
      // del gancho. Sin observador la tira sigue funcionando: pierde este
      // tercer caso, no los otros dos.
      const observador =
        typeof ResizeObserver === 'function' ? new ResizeObserver(() => this.medir()) : null;
      observador?.observe(elemento);

      this.destruir.onDestroy(() => observador?.disconnect());
    });
  }

  /**
   * Arrastrar la tira con el ratón, como se arrastra con el dedo.
   *
   * <p>Un contenedor con desplazamiento se arrastra solo con el dedo; con ratón
   * hay que rueda o barra, y en una tira estrecha dentro de un panel ninguna de
   * las dos está a mano. Las flechas cubren el caso, pero agarrar y tirar es lo
   * que la gente intenta primero al ver algo que se desliza.
   */
  private arrastre: { origen: number; desde: number; movido: boolean } | null = null;

  /**
   * Un arrastre termina en `click` sobre la ficha que quedó debajo del cursor.
   * Sin esta marca, deslizar la tira abriría un objetivo al azar —el que tocara
   * al soltar—, que es la forma más rápida de que un carrusel se sienta roto.
   */
  private huboArrastre = false;

  protected tinta(color: string): string {
    return tintaSobre(color);
  }

  protected pulsar(ods: ConteoOdsAgregado): void {
    if (this.huboArrastre) {
      this.huboArrastre = false;
      return;
    }
    this.abrir.emit(ods);
  }

  protected empezarArrastre(evento: PointerEvent): void {
    // Solo ratón: el dedo ya arrastra de forma nativa, y capturar el puntero
    // táctil le quitaría el impulso y el rebote que trae el navegador.
    if (evento.pointerType !== 'mouse' || evento.button !== 0 || !this.hayCarrusel()) {
      return;
    }
    // Aquí NO se captura el puntero, y es la línea que hace que el clic siga
    // funcionando. Capturar en `pointerdown` redirige a la pista todo lo que
    // venga después —el `pointerup` incluido—, así que el navegador calcula el
    // `click` sobre la pista y no sobre la ficha: pulsar un objetivo dejaba de
    // abrir nada, sin error ninguno. La captura espera a que haya arrastre.
    this.arrastre = {
      origen: evento.clientX,
      desde: this.pista().nativeElement.scrollLeft,
      movido: false,
    };
  }

  protected seguirArrastre(evento: PointerEvent): void {
    const arrastre = this.arrastre;
    if (!arrastre) {
      return;
    }
    const recorrido = evento.clientX - arrastre.origen;
    if (!arrastre.movido && Math.abs(recorrido) > UMBRAL_DE_ARRASTRE) {
      arrastre.movido = true;
      // Ahora sí: a partir de aquí ya no va a haber clic que estropear, y la
      // captura es lo que permite seguir arrastrando aunque el ratón se salga
      // de la tira.
      this.pista().nativeElement.setPointerCapture(evento.pointerId);
    }
    if (!arrastre.movido) {
      return;
    }
    // Se mueve al revés que el ratón: el contenido sigue a la mano, no huye de
    // ella. Es lo que hace que se sienta como agarrar la tira y no como empujar
    // una barra.
    this.pista().nativeElement.scrollLeft = arrastre.desde - recorrido;
  }

  protected soltarArrastre(evento: PointerEvent): void {
    const arrastre = this.arrastre;
    if (!arrastre) {
      return;
    }
    const elemento = this.pista().nativeElement;
    if (elemento.hasPointerCapture(evento.pointerId)) {
      elemento.releasePointerCapture(evento.pointerId);
    }
    this.huboArrastre = arrastre.movido;
    this.arrastre = null;
  }

  protected get arrastrando(): boolean {
    return this.arrastre !== null;
  }

  protected rotulo(ods: ConteoOdsAgregado): string {
    const cuantos = ods.proyectos === 1 ? '1 proyecto' : `${ods.proyectos} proyectos`;
    return `ODS ${ods.numero}, ${ods.nombre}: ${cuantos} en ${this.zona()}. Abrir la ficha del objetivo.`;
  }

  /**
   * Avanza casi una pantalla, no exactamente una: dejar una ficha de la vista
   * anterior a la vista es lo que permite saber que no se saltó nada.
   */
  protected mover(direccion: -1 | 1): void {
    const elemento = this.pista().nativeElement;
    elemento.scrollBy({
      left: direccion * Math.max(120, elemento.clientWidth * 0.8),
      behavior: this.movimientoReducido ? 'auto' : 'smooth',
    });
  }

  protected medir(): void {
    const elemento = this.pista().nativeElement;
    this.desplazamiento.set(elemento.scrollLeft);
    this.anchoVisible.set(elemento.clientWidth);
    this.anchoTotal.set(elemento.scrollWidth);
  }
}
