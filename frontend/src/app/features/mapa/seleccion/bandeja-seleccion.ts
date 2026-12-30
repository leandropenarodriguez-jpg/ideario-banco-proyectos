import {
  ChangeDetectionStrategy,
  Component,
  afterRenderEffect,
  computed,
  input,
  output,
  viewChild,
} from '@angular/core';

import { EstadoProyecto } from '../../../core/models/modelos';
import { CarruselArrastrable } from '../../../shared/interaccion/carrusel-arrastrable';
import { EstadoBadge } from '../../../shared/ui/estado-badge/estado-badge';
import { Icono } from '../../../shared/ui/icono/icono';

/**
 * Lo que la bandeja necesita saber de un proyecto elegido.
 *
 * <p>Es una **copia**, no una referencia a la lista cargada. La selección es del
 * usuario y la lista es del filtro: si se guardara el código y se leyeran los
 * datos de {@code proyectos()}, cambiar de departamento o de filtro haría
 * desaparecer bloques que nadie quitó. Con la copia, la comparación aguanta lo
 * que haga el mapa por debajo —igual que una cesta aguanta que se cambie de
 * pasillo—.
 */
export interface ProyectoSeleccionado {
  readonly codigo: string;
  readonly titulo: string;
  /**
   * Puede no saberse todavía, y entonces no se dibuja.
   *
   * <p>Un proyecto se puede elegir desde el diálogo de un objetivo, que trae su
   * propia lista, así que a veces se añade uno que la página del panel no tiene.
   * Poner ahí un estado por defecto —«borrador», que es el primero— haría que la
   * pastilla mintiera durante los milisegundos que tarda la ficha en llegar, y
   * una pastilla de estado equivocada es peor que ninguna.
   */
  readonly estado: EstadoProyecto | null;
  readonly municipio: string;
  readonly departamento: string;
}

/**
 * Los proyectos que se están comparando, en bloques que se deslizan.
 *
 * <p><strong>Qué problema resuelve.</strong> El panel enseñaba un proyecto y
 * solo uno: elegir otro se llevaba por delante el anterior, así que comparar dos
 * obligaba a memorizar el primero. Con la bandeja, la selección deja de ser un
 * dato de un solo hueco y pasa a ser un conjunto que se ve entero.
 *
 * <p><strong>Por qué son pestañas y no fichas apiladas.</strong> Apilar tres
 * fichas completas en una columna de 420 px es no ver ninguna: cada una pide
 * unos 500 px de alto. Los bloques son el índice —título, estado, municipio— y
 * debajo se lee entera la que esté activa. Es el patrón de las pestañas del
 * navegador, y por eso no hace falta explicarlo.
 *
 * <p><strong>Los puntos NO son botones, y es a propósito.</strong> Sustituyen a
 * la barra de desplazamiento, así que su trabajo es decir por dónde va la tira.
 * Como botones tendrían 6 px de diana —muy por debajo de los 44 que exige una
 * diana táctil— y no aportarían ninguna vía nueva: para llegar a cualquier
 * proyecto ya están los bloques, que sí son botones grandes y alcanzables con el
 * tabulador. Un control diminuto que duplica otro no es accesibilidad, es ruido,
 * así que van marcados como decorativos y quien navegue con lector de pantalla
 * no tropieza con ellos.
 */
@Component({
  selector: 'app-bandeja-seleccion',
  standalone: true,
  imports: [CarruselArrastrable, EstadoBadge, Icono],
  templateUrl: './bandeja-seleccion.html',
  styleUrl: './bandeja-seleccion.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BandejaSeleccion {
  readonly proyectos = input.required<readonly ProyectoSeleccionado[]>();
  /** El código del que se está leyendo debajo. */
  readonly activo = input<string | null>(null);
  /**
   * El rótulo de la tira. Vacío significa el de la comparación.
   *
   * <p>Cuando lo elegido es exactamente lo que hay bajo una gota del mapa, el
   * rótulo lo dice —«9 proyectos en este punto de Valledupar»—, que es lo que
   * explica por qué han aparecido nueve de golpe. En cuanto se toca la selección
   * a mano deja de ser cierto y vuelve a ser una comparación.
   */
  readonly encabezado = input('');

  readonly activar = output<string>();
  readonly quitar = output<string>();
  /**
   * Vaciar la tira entera.
   *
   * <p>Hace falta desde que el clic en el mapa **acumula**: recorrer el
   * territorio va llenando la tira sin que nadie lo pida, y el único «vaciar»
   * que había era la equis de la ficha del proyecto, que se lee como «cerrar
   * esta ficha» y no como «soltar los trece que llevo». El control de vaciar una
   * cesta tiene que estar en la cesta.
   */
  readonly vaciar = output<void>();

  private readonly carrusel = viewChild.required(CarruselArrastrable);

  constructor() {
    /*
     * El bloque que se abre se trae a la vista.
     *
     * <p>Sin esto, añadir un cuarto proyecto lo abría debajo y dejaba su bloque
     * fuera del recorte: la ficha cambiaba y en la bandeja no se movía nada, así
     * que no había forma de saber cuál se estaba leyendo. Se vio en la captura,
     * no en el código.
     *
     * <p>No pelea con el arrastre: solo corre cuando cambia cuál está abierto, y
     * arrastrar no cambia eso.
     */
    afterRenderEffect(() => {
      // Depende también del ancho medido, y no por capricho: al salir de pantalla
      // completa el panel pasa de 420 a 370 y el bloque abierto se quedaba fuera
      // del recorte sin que la selección hubiera cambiado. Leer la medida es lo
      // que hace que un cambio de ancho vuelva a centrar. No hay bucle: centrar
      // mueve el desplazamiento, no el ancho.
      this.carrusel().anchoVisible();
      const abierto = this.activo();
      const indice = this.proyectos().findIndex((proyecto) => proyecto.codigo === abierto);
      if (indice >= 0) {
        this.carrusel().irA(indice);
      }
    });
  }

  protected readonly cuantos = computed(() => {
    const total = this.proyectos().length;
    return total === 1 ? '1 proyecto' : `${total} proyectos`;
  });

  protected readonly rotulo = computed(() => this.encabezado() || `Comparando ${this.cuantos()}`);

  /**
   * A partir de cuántos bloques los puntos dejan de decir una posición.
   *
   * <p>Diez: por encima, la fila de puntos ocupa lo mismo que una barra de
   * desplazamiento y se lee igual de mal que ella, que es justo lo que se quería
   * evitar. Con muchos elegidos se dice el número, que sí se lee de un vistazo.
   */
  protected readonly muchos = computed(() => this.proyectos().length > 10);
  protected readonly posicion = computed(() => `${this.indiceVisible() + 1} de ${this.proyectos().length}`);
  /** Lo publica el carrusel; se copia aquí para poder componer la frase. */
  protected readonly indiceVisible = computed(() => this.carrusel().indiceVisible());

  protected rotuloActivar(proyecto: ProyectoSeleccionado): string {
    // La zona solo se nombra si se sabe: «Proyecto X. , . Abrir» es lo que se
    // oiría si se compusiera la frase con los huecos vacíos.
    const zona = [proyecto.municipio, proyecto.departamento].filter(Boolean).join(', ');
    const donde = zona ? `${zona}. ` : '';
    return proyecto.codigo === this.activo()
      ? `${proyecto.titulo}. ${donde}Es el proyecto abierto.`
      : `Abrir ${proyecto.titulo}. ${donde}`.trimEnd();
  }

  protected rotuloQuitar(proyecto: ProyectoSeleccionado): string {
    return `Quitar ${proyecto.titulo} de la comparación`;
  }
}
