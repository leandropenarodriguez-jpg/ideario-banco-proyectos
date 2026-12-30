import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';

import { AdjuntoPublico, EstadoProyecto, OdsEnFicha } from '../../../core/models/modelos';
import { EstadoBadge } from '../estado-badge/estado-badge';
import { Icono } from '../icono/icono';
import { ProyectoAutoria } from '../proyecto-autoria/proyecto-autoria';

/**
 * Lo que la fila necesita para pintarse, con nombres suyos.
 *
 * <p>No reutiliza `ProyectoPublico` ni `ProyectoEnMapa` porque las dos
 * pantallas que la usan traen formas distintas del mismo hecho —el repositorio
 * llama `municipio` a un texto y el mapa a un objeto con coordenadas—. Con un
 * modelo propio, cada pantalla traduce lo suyo una vez y la fila no tiene que
 * conocer dos contratos ni elegir entre ellos.
 */
export interface ProyectoEnFila {
  readonly titulo: string;
  /** «Santa Marta, Magdalena», ya compuesto por quien lo tiene. */
  readonly territorio: string | null;
  readonly tipo: string | null;
  readonly categoria: string | null;
  readonly resumen: string | null;
  readonly autor: string | null;
  readonly ano: number | null;
  /**
   * Solo lo trae la cara autenticada. En el repositorio abierto **todo lo
   * visible está publicado**, así que una insignia que dijera siempre lo mismo
   * sería ruido.
   */
  readonly estado?: EstadoProyecto | null;
  readonly documento?: AdjuntoPublico | null;
  /** Contribución ODS **validada**, nunca la declarada sin revisar. */
  readonly ods?: readonly OdsEnFicha[];
  /** A dónde lleva la fila. Sin ruta se pinta sin enlace. */
  readonly ruta?: readonly unknown[] | null;
}

/**
 * La ficha de un proyecto en una lista.
 *
 * <p>Sale del repositorio público, donde nació, porque la lista bajo el mapa usa
 * **exactamente la misma** y estaba copiada. Dos copias de una ficha divergen a
 * las dos semanas: la primera corrección de una se olvida en la otra. Aquí vive
 * el marcado y la forma; qué proyectos se enseñan y a dónde llevan lo decide
 * cada pantalla.
 *
 * <p>La superficie completa es el enlace cuando hay ruta. No lleva flecha ni
 * «Abrir»: cursor, foco y hover ya lo comunican (`DISENO.md` §4).
 */
@Component({
  selector: 'app-fila-proyecto',
  standalone: true,
  imports: [NgTemplateOutlet, RouterLink, EstadoBadge, Icono, ProyectoAutoria],
  templateUrl: './fila-proyecto.html',
  styleUrl: './fila-proyecto.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FilaProyecto {
  readonly proyecto = input.required<ProyectoEnFila>();

  /**
   * Extensión del documento principal, en mayúscula, para la portada.
   *
   * <p>Sale del nombre del archivo y no del tipo MIME: `application/pdf` no se
   * puede enseñar en una etiqueta de nueve píxeles, y el nombre es lo que el
   * autor reconoce.
   */
  protected readonly tipoDeDocumento = computed(() => {
    const nombre = this.proyecto().documento?.nombre ?? '';
    const punto = nombre.lastIndexOf('.');
    return punto > 0 ? nombre.slice(punto + 1).toUpperCase().slice(0, 4) : 'DOC';
  });

  protected readonly hayOds = computed(() => (this.proyecto().ods?.length ?? 0) > 0);
}
