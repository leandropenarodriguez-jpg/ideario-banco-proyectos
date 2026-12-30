import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Icono } from '../icono/icono';

/**
 * Un nivel cualquiera de una jerarquía que se puede filtrar.
 *
 * <p>Deliberadamente anónimo: no dice «región» ni «facultad». Zona y entidad son
 * dos jerarquías distintas de la plataforma y el control que las recorre tiene
 * que ser el mismo, porque en cuanto sean dos empiezan a comportarse distinto y
 * nadie sabe cuál es el bueno.
 */
export interface NodoDeFiltro {
  /**
   * Texto y no número a propósito: el servidor serializa todo identificador
   * como cadena —JavaScript pierde precisión por encima de 2^53 y los
   * identificadores son `bigint`—, así que lo que llega por la red ya es texto.
   * Quien construya estos nodos convierte con `String(...)` aunque su modelo lo
   * declare como número, que es justo donde se esconde el fallo: comparar un
   * número contra una cadena con `===` da siempre falso y la selección deja de
   * marcarse sin que nada avise.
   */
  readonly id: string;
  readonly nombre: string;
  /** Segundo dato del renglón: una sigla, un código, un periodo, un motivo. */
  readonly detalle?: string | null;
  /** Falso lo enseña apagado y sin poder elegirse. Por defecto, elegible. */
  readonly habilitado?: boolean;
  readonly hijos?: readonly NodoDeFiltro[];
}

/** Un renglón ya listo para pintar: el nodo, su profundidad y su estado. */
interface RenglonDelArbol {
  readonly clave: string;
  readonly nodo: NodoDeFiltro;
  readonly nivel: number;
  readonly ruta: readonly NodoDeFiltro[];
  readonly tieneHijos: boolean;
  readonly abierto: boolean;
  readonly elegido: boolean;
}

/** Un resultado del buscador interno: el nodo y de quién cuelga. */
interface Coincidencia {
  readonly clave: string;
  readonly nodo: NodoDeFiltro;
  readonly ruta: readonly NodoDeFiltro[];
  readonly procedencia: string;
  readonly elegido: boolean;
}

/**
 * Lo que identifica a un nodo dentro del árbol: su rama entera, no su
 * identificador.
 *
 * <p><strong>Esto no es una precaución teórica.</strong> Cada nivel de la
 * taxonomía tiene su propia secuencia en la base, así que la universidad 3, la
 * facultad 3, la asignatura 3 y el grupo 3 existen a la vez. Usando el
 * identificador como clave, elegir la Universidad del Magdalena marcaba también
 * como elegidas a la Facultad de Ingeniería y al Grupo 1, y abría de golpe una
 * rama que nadie había abierto. Se vio en pantalla con los datos reales; con
 * cuatro nodos de prueba numerados del uno al cuatro no habría salido nunca.
 *
 * <p>El identificador que sale del componente sigue siendo el del dominio: la
 * clave es asunto interno y no se asoma.
 */
function claveDe(ruta: readonly NodoDeFiltro[]): string {
  return ruta.map((nodo) => nodo.id).join('/');
}

/**
 * A partir de cuántos nodos aparece el buscador interno.
 *
 * <p>Con seis regiones el buscador es ruido: se lee la lista entera de un
 * vistazo. Con ciento noventa y siete municipios, sin él hay que ir abriendo
 * ramas a ciegas. El umbral hace que el control se adapte a la jerarquía que le
 * toque en vez de obligar a decidirlo desde fuera.
 */
const NODOS_PARA_MERECER_BUSCADOR = 12;

/**
 * Minúsculas y sin tildes: buscar «cienaga» tiene que encontrar «Ciénaga».
 *
 * <p>Separa cada letra de su tilde con NFD y borra los diacríticos por su
 * propiedad Unicode, no por un rango de caracteres literales: esos caracteres no
 * se ven en el editor, y un rango de caracteres invisibles dentro de una
 * expresión regular no hay forma de revisarlo en una lectura de código.
 *
 * <p>Es la misma normalización que aplica el servidor, pero <strong>no la
 * sustituye</strong>: esta solo recorta la lista que ya está en el navegador.
 * Lo que se busca contra la base lo normaliza la base.
 */
function llano(texto: string): string {
  return texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();
}

/**
 * Recorre una jerarquía y deja elegir un nivel cualquiera de ella.
 *
 * <p><strong>Qué resuelve.</strong> Las dos jerarquías de Ideario son profundas
 * —territorio en tres niveles, taxonomía académica en cuatro— y en las dos hace
 * falta poder quedarse a media altura: «todo el Magdalena» es una pregunta tan
 * legítima como «Santa Marta». Cuatro desplegables encadenados lo permitirían,
 * pero ocuparían la fila entera y obligarían a rellenar los de arriba para
 * llegar al de abajo.
 *
 * <p><strong>Cómo.</strong> Un solo control. Se despliega, se baja por la rama
 * que interese y se elige donde haga falta. Al elegir un nivel se abre, así que
 * bajar es un gesto y no dos.
 *
 * <p><strong>Quitar lo elegido.</strong> Volver a pulsar la opción ya elegida la
 * suelta. Existe «Todo» arriba, pero obliga a subir hasta el principio de una
 * lista que puede tener ciento noventa y siete renglones para deshacer algo que
 * se está señalando con el dedo. Al soltar **no se cierra ni se abre ninguna
 * rama**: quitar un recorte no es moverse por el árbol, y plegar la rama debajo
 * del cursor deja al usuario mirando otro sitio del que estaba.
 *
 * <p>Que se pueda no basta: sobre la opción elegida la marca de verificación pasa
 * a ser una equis. Sin eso, «vuelve a pulsar» es una regla que hay que saberse de
 * antes, y las reglas que no se ven no existen.
 *
 * <p><strong>El buscador interno.</strong> Aparece solo cuando la jerarquía es
 * grande. Al escribir, el árbol se aplana: los resultados salen en una lista con
 * el padre en el segundo renglón, porque «Ciénaga» sin más no distingue el
 * municipio del Magdalena del de Atlántico. Buscar en un árbol y tener que
 * seguir abriendo ramas para encontrar lo buscado es no haber buscado.
 */
@Component({
  selector: 'app-arbol-de-filtro',
  standalone: true,
  imports: [FormsModule, Icono],
  templateUrl: './arbol-de-filtro.html',
  styleUrl: './arbol-de-filtro.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'arbol-de-filtro',
    '(keydown.arrowdown)': 'moverFoco($event, 1)',
    '(keydown.arrowup)': 'moverFoco($event, -1)',
  },
})
export class ArbolDeFiltro {
  private readonly anfitrion = inject<ElementRef<HTMLElement>>(ElementRef);

  readonly raices = input.required<readonly NodoDeFiltro[]>();
  /** Identificadores de la rama elegida, de la raíz al nodo. Vacía es «todo». */
  readonly rutaElegida = input<readonly string[]>([]);
  readonly etiquetaDeTodo = input('Todo');
  readonly marcadorDeBusqueda = input('Buscar…');

  /** La rama completa, para que quien escuche sepa a qué nivel corresponde. */
  readonly elegida = output<readonly NodoDeFiltro[]>();

  protected readonly consulta = signal('');
  private readonly abiertos = signal<ReadonlySet<string>>(new Set());

  /** Todos los nodos con su rama, calculado una vez y reutilizado por el buscador. */
  private readonly indice = computed<Coincidencia[]>(() => {
    const elegida = this.rutaElegida().join('/');
    const plano: Coincidencia[] = [];
    const recorrer = (nodos: readonly NodoDeFiltro[], ruta: readonly NodoDeFiltro[]): void => {
      for (const nodo of nodos) {
        const propia = [...ruta, nodo];
        const clave = claveDe(propia);
        plano.push({
          clave,
          nodo,
          ruta: propia,
          procedencia: ruta.map((antepasado) => antepasado.nombre).join(' · '),
          elegido: clave === elegida,
        });
        recorrer(nodo.hijos ?? [], propia);
      }
    };
    recorrer(this.raices(), []);
    return plano;
  });

  protected readonly hayBuscador = computed(
    () => this.indice().length > NODOS_PARA_MERECER_BUSCADOR,
  );

  protected readonly buscando = computed(() => this.consulta().trim().length > 0);

  protected readonly coincidencias = computed<Coincidencia[]>(() => {
    const termino = llano(this.consulta().trim());
    if (!termino) {
      return [];
    }
    return this.indice().filter((entrada) => llano(entrada.nodo.nombre).includes(termino));
  });

  /**
   * Los renglones visibles, ya aplanados con su profundidad.
   *
   * <p>Se aplana aquí y no se pinta con una plantilla que se llame a sí misma
   * porque la recursión en la plantilla obliga a repetir el marcado en cada
   * nivel, y entonces el renglón de municipio puede acabar comportándose
   * distinto que el de departamento sin que nadie lo note. Aplanado, el renglón
   * está escrito una sola vez y la profundidad es solo un número.
   */
  protected readonly renglones = computed<RenglonDelArbol[]>(() => {
    const abiertos = this.abiertos();
    const elegida = this.rutaElegida().join('/');
    const visibles: RenglonDelArbol[] = [];

    const recorrer = (
      nodos: readonly NodoDeFiltro[],
      nivel: number,
      ruta: readonly NodoDeFiltro[],
    ): void => {
      for (const nodo of nodos) {
        const propia = [...ruta, nodo];
        const clave = claveDe(propia);
        const hijos = nodo.hijos ?? [];
        const abierto = abiertos.has(clave);
        visibles.push({
          clave,
          nodo,
          nivel,
          ruta: propia,
          tieneHijos: hijos.length > 0,
          abierto,
          elegido: clave === elegida,
        });
        if (abierto) {
          recorrer(hijos, nivel + 1, propia);
        }
      }
    };

    recorrer(this.raices(), 0, []);
    return visibles;
  });

  protected readonly sinRecorte = computed(() => this.rutaElegida().length === 0);

  protected elegir(renglon: RenglonDelArbol): void {
    if (renglon.nodo.habilitado === false) {
      return;
    }
    if (renglon.elegido) {
      this.quitarRecorte();
      return;
    }
    // Elegir un nivel lo abre. Separarlo obligaría a dos gestos para lo que se
    // entiende como uno: entrar en el Caribe *es* filtrar por el Caribe hasta
    // que se baje otro nivel.
    this.abiertos.update((actuales) => new Set(actuales).add(renglon.clave));
    this.elegida.emit(renglon.ruta);
  }

  protected elegirCoincidencia(coincidencia: Coincidencia): void {
    if (coincidencia.nodo.habilitado === false) {
      return;
    }
    if (coincidencia.elegido) {
      // A diferencia de elegir, aquí **no** se vacía el buscador: quien quita el
      // recorte desde un resultado sigue mirando esa búsqueda, y devolverle el
      // árbol entero le obligaría a escribirla otra vez para elegir el vecino.
      this.quitarRecorte();
      return;
    }
    // La rama entera queda abierta: al vaciar el buscador, la lista vuelve al
    // árbol con lo elegido a la vista y no plegado en algún sitio.
    this.abiertos.update((actuales) => {
      const siguientes = new Set(actuales);
      for (let hasta = 1; hasta <= coincidencia.ruta.length; hasta++) {
        siguientes.add(claveDe(coincidencia.ruta.slice(0, hasta)));
      }
      return siguientes;
    });
    this.consulta.set('');
    this.elegida.emit(coincidencia.ruta);
  }

  protected quitarRecorte(): void {
    this.elegida.emit([]);
  }

  protected limpiarConsulta(): void {
    this.consulta.set('');
  }

  /**
   * Las flechas recorren las opciones. Sin esto, con el buscador enfocado no hay
   * forma de llegar a la lista salvo tabulando por todos los renglones, que en
   * el territorio son ciento noventa y siete.
   */
  protected moverFoco(evento: Event, paso: number): void {
    const opciones = Array.from(
      this.anfitrion.nativeElement.querySelectorAll<HTMLElement>('[data-opcion]'),
    );
    if (opciones.length === 0) {
      return;
    }
    evento.preventDefault();

    const activo = document.activeElement as HTMLElement | null;
    const actual = activo ? opciones.indexOf(activo) : -1;
    const siguiente = actual < 0 ? 0 : Math.min(Math.max(actual + paso, 0), opciones.length - 1);
    opciones[siguiente].focus();
  }
}
