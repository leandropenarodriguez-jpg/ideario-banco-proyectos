import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { mensajeDeError } from '../../../core/data/api';
import { MapaService } from '../../../core/data/mapa.service';
import { ConteoOdsAgregado, FiltroTerritorial, ProyectoEnMapa } from '../../../core/models/modelos';
import { CATALOGO_EDITORIAL } from '../../ods/catalogo-editorial-ods';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { FocoModal } from '../../../shared/ui/foco-modal/foco-modal';
import { Icono, NombreIcono } from '../../../shared/ui/icono/icono';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { tintaSobre } from '../../../shared/formato/contraste';

type Paso = 'objetivo' | 'proyectos';
type Estado = 'quieto' | 'cargando' | 'datos' | 'error';

/** Cuántos proyectos se traen de una vez. Más allá, se dice en pantalla. */
const TOPE_DE_LISTA = 100;

/**
 * La ficha de un objetivo dentro de una zona, en dos pasos.
 *
 * <p><strong>Por qué dos pasos y no dos diálogos.</strong> Son la misma
 * pregunta a distinta profundidad —qué es este objetivo, y cuáles son esos
 * proyectos—, así que apilar un segundo diálogo encima del primero obligaría a
 * cerrar dos cosas para volver al mapa y dejaría dos velos superpuestos. Un
 * solo diálogo que cambia de contenido conserva un único camino de vuelta:
 * atrás lleva al objetivo, escape y la equis llevan al mapa.
 *
 * <p><strong>Qué resuelve.</strong> La tira de fichas dice «ODS 4 · 3
 * proyectos» y ahí se acaba. Faltaban dos cosas que nadie puede deducir de un
 * número: qué persigue ese objetivo —el nombre completo y qué cuenta como
 * aportar a él— y cuáles son esos tres proyectos. La primera ya estaba escrita
 * en el catálogo editorial de la guía; la segunda se pide al servidor con la
 * misma vara con la que se contó, la contribución validada.
 */
@Component({
  selector: 'app-ficha-ods',
  standalone: true,
  imports: [EstadoError, EstadoVacio, FocoModal, Icono, Skeleton],
  templateUrl: './ficha-ods.html',
  styleUrl: './ficha-ods.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FichaOds {
  private readonly servicio = inject(MapaService);
  private readonly inyector = inject(Injector);

  private readonly titulo = viewChild<ElementRef<HTMLElement>>('titulo');

  readonly ods = input.required<ConteoOdsAgregado>();
  readonly zona = input.required<string>();
  readonly departamentoId = input.required<string>();
  /** El mismo recorte que tiene puesto el mapa: si no, las cifras no cuadran. */
  readonly filtro = input.required<FiltroTerritorial>();

  readonly cerrar = output<void>();
  readonly abrirProyecto = output<string>();

  protected readonly paso = signal<Paso>('objetivo');
  protected readonly estado = signal<Estado>('quieto');
  protected readonly proyectos = signal<readonly ProyectoEnMapa[]>([]);
  protected readonly total = signal(0);
  protected readonly mensajeError = signal('');

  protected readonly tinta = computed(() => tintaSobre(this.ods().color));
  protected readonly icono = computed<NombreIcono>(() => `ods-${this.ods().numero}` as NombreIcono);

  /**
   * Lo que la guía cuenta del objetivo, escrito desde el lado del autor. Si
   * algún día llega un número sin ficha, el diálogo se lee igual: enseña el
   * nombre y la cuenta, que es lo que sí viene del servidor.
   */
  protected readonly editorial = computed(
    () => CATALOGO_EDITORIAL.find((ficha) => ficha.numero === this.ods().numero) ?? null,
  );

  /** Para el botón: «Ver 1 proyecto», «Ver 3 proyectos». */
  protected readonly cuantos = computed(() =>
    this.ods().proyectos === 1 ? '1 proyecto' : `${this.ods().proyectos} proyectos`,
  );

  /**
   * Para la frase. El adjetivo va dentro y no suelto en la plantilla porque la
   * concordancia es de los dos: «1 proyecto visibles» es lo que sale cuando el
   * número se declina y la palabra que lo acompaña, no.
   */
  protected readonly cuantosVisibles = computed(() =>
    this.ods().proyectos === 1
      ? '1 proyecto visible'
      : `${this.ods().proyectos} proyectos visibles`,
  );

  /**
   * Solo se dice cuando aporta algo. «3 de 3 lo declaran como principal» es
   * ruido: repite el total con otras palabras.
   */
  protected readonly hayMatizDePrincipales = computed(() => {
    const ods = this.ods();
    return ods.principales > 0 && ods.principales < ods.proyectos;
  });

  /**
   * Que una contribución partiera de una sugerencia automática no la hace menos
   * válida —una persona la validó— pero es un dato que quien lee un indicador
   * tiene derecho a saber, y callarlo sería vender el número como más humano de
   * lo que es.
   */
  protected readonly hayOrigenAutomatico = computed(
    () => this.ods().originadosEnSugerenciaAutomatica > 0,
  );

  protected readonly seRecorto = computed(() => this.total() > this.proyectos().length);

  protected async verProyectos(): Promise<void> {
    this.paso.set('proyectos');
    this.llevarElFocoAlTitulo();
    if (this.estado() === 'datos') {
      return;
    }
    await this.pedirProyectos();
  }

  protected volverAlObjetivo(): void {
    this.paso.set('objetivo');
    this.llevarElFocoAlTitulo();
  }

  /**
   * Cambiar de paso sustituye el contenido entero del diálogo, y con él el
   * botón que se acaba de pulsar. El foco se queda sin dónde estar y cae al
   * {@code <body>}: fuera de la trampa, que solo sabe retener a quien ya está
   * dentro. Con teclado eso obliga a tabular desde el principio de la página
   * para volver a entrar en un diálogo que sigue tapando la pantalla.
   *
   * <p>Va al encabezado y no al primer botón porque el encabezado es lo que
   * dice dónde se ha llegado; un lector de pantalla lo anuncia al recibirlo.
   */
  private llevarElFocoAlTitulo(): void {
    afterNextRender(() => this.titulo()?.nativeElement.focus(), { injector: this.inyector });
  }

  protected async reintentar(): Promise<void> {
    await this.pedirProyectos();
  }

  private async pedirProyectos(): Promise<void> {
    this.estado.set('cargando');
    this.mensajeError.set('');
    try {
      const pagina = await firstValueFrom(
        this.servicio.proyectos(
          { departamentoId: this.departamentoId(), numeroOds: this.ods().numero },
          this.filtro(),
          0,
          TOPE_DE_LISTA,
        ),
      );
      this.proyectos.set(pagina.content);
      this.total.set(pagina.page.totalElements);
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }
}
