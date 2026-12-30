import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';

import { PasoEnBandeja, ProyectoDeCatalogo, ProyectoResumen } from '../../../core/models/modelos';
import { hace } from '../../formato/tiempo-relativo';
import { Avatar } from '../avatar/avatar';
import { EstadoBadge } from '../estado-badge/estado-badge';
import { Icono } from '../icono/icono';
import { ProyectoAutoria } from '../proyecto-autoria/proyecto-autoria';

/**
 * Lo que la tarjeta necesita: la forma **más laxa** que sabe pintar.
 *
 * <p>No reutiliza `ProyectoResumen` tal cual porque aquel promete que la
 * categoría, la ubicación y el autor siempre vienen, y el catálogo de gestión
 * **devuelve nulos a propósito**: un proyecto a medio llenar tiene que
 * aparecer, que es justo el que un administrador más necesita encontrar. Un
 * tipo que miente sobre eso no da error de compilación y revienta en pantalla
 * con el primer borrador.
 *
 * <p>Los campos que pueden faltar se toman de `ProyectoDeCatalogo`, que es el
 * contrato del servidor, en vez de volver a describirlos aquí: dos descripciones
 * del mismo dato acaban discrepando, y la que se equivoque será la que nadie
 * mire. Así encajan las dos procedencias sin moldes — el resumen del panel, que
 * los trae completos, y el catálogo, que puede no traerlos.
 */
export type ProyectoEnTarjeta = Omit<ProyectoResumen, 'categoria' | 'ubicacion' | 'autor'> &
  Partial<Pick<ProyectoDeCatalogo, 'ano' | 'categoria' | 'ubicacion' | 'autor'>> & {
    /** Solo lo trae el repositorio público; cuando está, sustituye a la fecha de recepción. */
    readonly publicadoEl?: string | null;
    /** Solo lo trae la bandeja del autor: dónde dejó el formulario. */
    readonly paso?: PasoEnBandeja | null;
    /** Solo lo trae la bandeja del autor: cuándo se guardó por última vez. */
    readonly actualizadoEl?: string | null;
  };

/**
 * La tarjeta de proyecto del sistema.
 *
 * <p>Sale del panel de control, donde nació, porque la pantalla de proyectos usa
 * exactamente la misma y **copiarla habría dejado dos versiones que divergen**:
 * la primera corrección de una se olvida en la otra y a los quince días son dos
 * tarjetas distintas.
 *
 * <p>La superficie completa es un enlace. No lleva flecha ni el texto «Abrir»:
 * foco, cursor y hover ya comunican la navegación, y un segundo control dentro
 * de la misma tarjeta duplicaría la acción.
 */
@Component({
  selector: 'app-tarjeta-proyecto',
  standalone: true,
  imports: [DatePipe, NgTemplateOutlet, RouterLink, Avatar, EstadoBadge, Icono, ProyectoAutoria],
  host: {
    // `display: contents` deja al anfitrión sin ser contenedor de posición, así
    // que el modo seleccionable lo convierte en bloque relativo: es lo que
    // permite anclar el botón dentro de la tarjeta sin meterlo en el enlace.
    '[class.tarjeta--seleccionable]': 'seleccionable()',
    '[class.tarjeta--seleccionada]': 'seleccionable() && seleccionado()',
  },
  templateUrl: './tarjeta-proyecto.html',
  styleUrl: './tarjeta-proyecto.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TarjetaProyecto {
  readonly proyecto = input.required<ProyectoEnTarjeta>();

  /**
   * Escala tipográfica reducida, para cuando la tarjeta se repite muchas veces.
   *
   * <p>El panel de control enseña cuatro tarjetas como muestra y ahí el título a
   * dieciocho píxeles es el peso justo: es lo único que se lee de esa zona. En
   * el catálogo hay decenas en rejilla y ese mismo tamaño convierte la pantalla
   * en un muro de titulares del mismo peso, donde no se distingue una tarjeta de
   * la siguiente y los títulos largos se cortan con puntos suspensivos.
   *
   * <p>Por defecto **falso**: el panel no pasa nada y se queda exactamente como
   * estaba. La variante se pide desde donde hace falta, no se impone desde aquí.
   */
  readonly compacta = input(false);

  /**
   * A dónde lleva la tarjeta. Sin nada, a la ficha de gestión, que es de donde
   * salió.
   *
   * <p>Entra como ruta ya armada y no como prefijo porque las dos pantallas no
   * apuntan a lo mismo: el administrador abre `/admin/proyectos/:id` y el autor
   * su propio formulario, `/autor/proyectos/:id/editar`, que además de abrirse
   * en solo lectura cuando el estado no deja tocarlo es el sitio donde él
   * trabaja. Un prefijo no sabría poner ese último tramo.
   */
  readonly ruta = input<readonly unknown[] | null>(null);

  /**
   * Con `false`, la tarjeta no enseña el bloque de autor.
   *
   * <p>En la bandeja de alguien, **todos los proyectos son suyos**: repetir su
   * nombre y su avatar en cada tarjeta ocupa la mitad de la ficha para decir lo
   * que ya dice la pantalla. El servidor tampoco lo manda ahí —lo que no se
   * necesita no se serializa—, así que dejarlo puesto pintaría «Procedencia sin
   * indicar» en todas.
   */
  readonly mostrarAutor = input(true);

  /**
   * La tarjeta como **borrador**: sin insignia de estado y con lo que un
   * borrador sí tiene.
   *
   * <p>En una bandeja donde todos son borradores, la insignia repite el rótulo
   * de la pantalla en cada ficha y no distingue ninguna de ninguna. Peor aún:
   * dice «estado» de algo que no está en el flujo todavía —un borrador no ha
   * salido de las manos de su autor y no tiene estado que consultar—, así que
   * pintarlo con la misma escala que «En revisión» o «Aprobado» sugiere una
   * cola y una espera que no existen.
   *
   * <p>En su sitio va lo único que separa un borrador de otro: por dónde iba y
   * cuándo se tocó. Eso es lo que se mira para decidir cuál se retoma.
   */
  readonly comoBorrador = input(false);

  /**
   * La tarjeta se puede elegir para el análisis.
   *
   * <p>Por defecto **falso**: las cinco pantallas que ya la usan no pasan nada y
   * se quedan exactamente como estaban.
   *
   * <p><strong>La acción va siempre visible, nunca al pasar por encima.</strong>
   * En una pantalla táctil no existe «pasar por encima»: una tarjeta que solo se
   * puede añadir con el cursor encima no se puede añadir desde un móvil. Y va en
   * el pie, a la derecha del estado, que es el único sitio de la tarjeta donde
   * no tapa nada y el que queda más a mano del pulgar.
   */
  readonly seleccionable = input(false);
  readonly seleccionado = input(false);

  /**
   * Abre la ficha en otra pestaña.
   *
   * <p>Existe para el panel de selección del análisis: allí la tarjeta se pulsa
   * para consultar de qué va el proyecto **antes de decidir si entra**, y
   * navegar en la misma pestaña saca del apartado y deja atrás una selección a
   * medio armar. Es el mismo motivo por el que la ayuda de los ODS del
   * formulario también sale en pestaña nueva.
   */
  readonly nuevaPestana = input(false);

  /** Qué se lee en el botón según en qué lado esté la tarjeta. */
  readonly textoAnadir = input('Añadir');
  readonly textoQuitar = input('Quitar');

  readonly alternarSeleccion = output<void>();

  protected readonly textoDeSeleccion = computed(() =>
    this.seleccionado() ? this.textoQuitar() : this.textoAnadir(),
  );

  /**
   * Lo que oye quien no ve la tarjeta. El texto del botón —«Añadir»— no basta:
   * en una rejilla de treinta, treinta botones que dicen «Añadir» no distinguen
   * ninguno de ninguno.
   */
  protected readonly etiquetaDeSeleccion = computed(
    () => `${this.textoDeSeleccion()}: ${this.proyecto().titulo}`,
  );

  protected readonly rutaDetalle = computed<readonly unknown[]>(
    () => this.ruta() ?? ['/admin/proyectos', this.proyecto().id],
  );

  /**
   * El paso, solo cuando la tarjeta va como borrador y el servidor lo manda. Sin
   * las dos cosas se queda en nulo y el pie vuelve a la insignia: una tarjeta a
   * la que le falte el dato no puede quedarse con el hueco vacío.
   */
  protected readonly pasoDelBorrador = computed<PasoEnBandeja | null>(() =>
    this.comoBorrador() ? (this.proyecto().paso ?? null) : null,
  );

  /**
   * «hace 2 h». Se mide contra un instante fijado al construir la tarjeta y no
   * contra `new Date()` en cada lectura: dentro de una misma rejilla, dos fichas
   * guardadas a la vez tienen que decir lo mismo.
   */
  protected readonly guardadoHace = computed(() => {
    const guardado = this.proyecto().actualizadoEl;
    return this.comoBorrador() && guardado ? hace(guardado, this.ahora) : null;
  });

  private readonly ahora = new Date();

  /**
   * Lo que lee quien navega con lector de pantalla. La tarjeta fusionada es
   * siempre un enlace; el modo seleccionable pertenecía al panel lateral que
   * ya no existe.
   */
  protected readonly etiquetaAccesible = computed(() => `Abrir proyecto ${this.proyecto().titulo}`);

  /**
   * El avatar necesita un nombre del que sacar las iniciales. Sin autor se le
   * pasa el título: da una inicial estable y distinta por proyecto, y no
   * inventa una persona que no consta.
   */
  protected readonly nombreDelAutor = computed(
    () => this.proyecto().autor?.nombre || this.proyecto().titulo,
  );

  /**
   * «Estudiante · Barranquilla», con lo que haya. Se compone en vez de
   * escribirse en la plantilla porque, faltando una de las dos partes, el punto
   * de en medio quedaría suelto delante o detrás de la nada.
   */
  protected readonly procedencia = computed(() => {
    const proyecto = this.proyecto();
    const tipo = proyecto.autor?.tipoAutor;
    const partes = [
      tipo ? (tipo === 'profesor' ? 'Profesor' : 'Estudiante') : null,
      proyecto.ubicacion?.municipio ?? null,
    ].filter(Boolean);
    return partes.join(' · ');
  });
}
