import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { distinctUntilChanged, map } from 'rxjs';

import { mensajeDeError } from '../../../core/data/api';
import {
  FilaProyecto,
  ProyectoEnFila,
} from '../../../shared/ui/fila-proyecto/fila-proyecto';
import {
  OpcionPublica,
  RepositorioPublicoService,
} from '../../../core/data/repositorio-publico.service';
import { AdjuntoPublico, FiltroPublico, ProyectoPublico } from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { EstadoVacio } from '../../../shared/ui/estado-vacio/estado-vacio';
import { Icono } from '../../../shared/ui/icono/icono';
import { ProyectoAutoria } from '../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { CabeceraPublica } from '../cabecera/cabecera-publica';

type EstadoPantalla = 'cargando' | 'error' | 'datos';

const POR_PAGINA = 20;

/**
 * Cara pública del banco de proyectos (RF-022).
 *
 * <p>Lo primero de cada fila es de dónde es el proyecto. No es un adorno: este
 * repositorio existe para consultar qué se está investigando en cada municipio
 * del Caribe, así que el territorio es el dato con el que se busca, no un
 * metadato que acompaña al título.
 */
@Component({
  selector: 'app-repositorio-publico',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    FormsModule,
    RouterLink,
    CabeceraPublica,
    FilaProyecto,
    Icono,
    Skeleton,
    EstadoError,
    EstadoVacio,
  ],
  templateUrl: './repositorio.html',
  styleUrl: './repositorio.scss',
})
export class RepositorioPublico {
  private readonly servicio = inject(RepositorioPublicoService);
  private readonly ruta = inject(ActivatedRoute);

  /**
   * Se dibuja dentro del panel del administrador y no como página propia.
   *
   * <p>Cambia solo el marco —sin cabecera pública y sin el ancho de la web—, no
   * el contenido: la gracia de esta vista es que sea **la misma** que ve
   * cualquiera desde fuera. Una copia parecida acabaría divergiendo, y entonces
   * el administrador estaría comprobando algo que no es lo publicado.
   */
  readonly incrustado = input(false);

  /**
   * Lo mismo, pero dicho por la ruta. El panel del autor no tiene dónde poner un
   * atributo —entra por el enrutador, no por una plantilla—, así que la marca
   * viaja en los datos de la ruta y se une aquí con la del atributo.
   */
  private readonly incrustadoPorRuta = this.ruta.snapshot.data?.['incrustado'] === true;

  /**
   * Bajo qué sección se abre la ficha de un proyecto. Lo dice la ruta porque
   * cada panel tiene la suya, y abrir una ficha no puede sacar de la sección
   * desde la que se llegó: quien entra por el panel del autor sigue dentro.
   */
  private readonly baseDeLaFicha = this.ruta.snapshot.data?.['baseFicha'] as string | undefined;

  protected readonly rutaMapa =
    (this.ruta.snapshot.data?.['rutaMapa'] as string | undefined) ??
    (this.incrustadoPorRuta ? '/autor/mapa' : '/mapa');

  protected readonly sinCabecera = computed(() => this.incrustado() || this.incrustadoPorRuta);

  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly proyectos = signal<ProyectoPublico[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);

  protected readonly categorias = signal<OpcionPublica[]>([]);
  protected readonly tipos = signal<OpcionPublica[]>([]);
  protected readonly anos = signal<OpcionPublica[]>([]);
  protected readonly departamentos = signal<OpcionPublica[]>([]);
  protected readonly municipios = signal<OpcionPublica[]>([]);
  protected readonly facultades = signal<OpcionPublica[]>([]);
  protected readonly universidades = signal<OpcionPublica[]>([]);

  protected categoriaId = '';
  protected tipoId = '';
  protected ano = '';
  protected departamentoId = '';
  protected municipioId = '';
  protected facultadId = '';
  protected universidadId = '';
  protected texto = '';
  protected readonly orden = signal<'recientes' | 'antiguos' | 'titulo'>('recientes');
  protected readonly vista = signal<'lista' | 'tarjetas'>('lista');

  protected readonly hayMas = computed(() => this.proyectos().length < this.total());

  protected get parametrosMapa(): Record<string, string> {
    const params: Record<string, string> = {};
    if (this.departamentoId) params['departamentoId'] = this.departamentoId;
    if (this.municipioId) params['municipioId'] = this.municipioId;
    if (this.categoriaId) params['categoriaId'] = this.categoriaId;
    if (this.ano) params['ano'] = this.ano;
    return params;
  }

  constructor() {
    const qp = this.ruta.snapshot.queryParamMap;
    this.texto = qp?.get('texto') ?? '';
    this.departamentoId = qp?.get('departamentoId') ?? '';
    this.municipioId = qp?.get('municipioId') ?? '';
    this.categoriaId = qp?.get('categoriaId') ?? '';
    this.ano = qp?.get('ano') ?? '';
    this.ruta.queryParamMap
      .pipe(
        map((parametros) => parametros.get('texto')?.trim() ?? ''),
        distinctUntilChanged(),
        takeUntilDestroyed(),
      )
      .subscribe((texto) => {
        if (texto !== this.texto) {
          this.texto = texto;
          void this.cargar();
        }
      });
    void this.cargar();
    void this.cargarOpciones();
  }

  protected async cargar(): Promise<void> {
    this.estado.set('cargando');
    this.pagina.set(0);
    try {
      const resultado = await this.servicio.listar(this.filtro(), 0, POR_PAGINA);
      this.proyectos.set(resultado.proyectos);
      this.total.set(resultado.total);
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  /** Trae la siguiente página sin perder lo ya leído. */
  protected async verMas(): Promise<void> {
    const siguiente = this.pagina() + 1;
    try {
      const resultado = await this.servicio.listar(this.filtro(), siguiente, POR_PAGINA);
      this.proyectos.update((actuales) => [...actuales, ...resultado.proyectos]);
      this.total.set(resultado.total);
      this.pagina.set(siguiente);
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  /** Todas las opciones se calculan sobre proyectos que ya son visibles públicamente. */
  private async cargarOpciones(): Promise<void> {
    try {
      const filtros = await this.servicio.filtros();
      this.categorias.set(filtros['categorias'] ?? []);
      this.tipos.set(filtros['tipos'] ?? []);
      this.anos.set(filtros['anos'] ?? []);
      this.departamentos.set(filtros['departamentos'] ?? []);
      this.municipios.set(filtros['municipios'] ?? []);
      this.facultades.set(filtros['facultades'] ?? []);
      this.universidades.set(filtros['universidades'] ?? []);
    } catch {
      // El filtro es una ayuda, no un requisito: si no llega, el listado sigue
      // siendo usable y los desplegables simplemente no se pueblan.
      this.categorias.set([]);
      this.tipos.set([]);
      this.anos.set([]);
      this.departamentos.set([]);
      this.municipios.set([]);
      this.facultades.set([]);
      this.universidades.set([]);
    }
  }

  private filtro(): FiltroPublico {
    const filtro: FiltroPublico = { orden: this.orden() };
    if (this.categoriaId) {
      filtro.categoriaId = this.categoriaId;
    }
    if (this.tipoId) {
      filtro.tipoId = this.tipoId;
    }
    if (this.ano) {
      filtro.ano = Number(this.ano);
    }
    if (this.departamentoId) {
      filtro.departamentoId = this.departamentoId;
    }
    if (this.municipioId) {
      filtro.municipioId = this.municipioId;
    }
    if (this.facultadId) {
      filtro.facultadId = this.facultadId;
    }
    if (this.universidadId) {
      filtro.universidadId = this.universidadId;
    }
    if (this.texto.trim()) {
      filtro.texto = this.texto.trim();
    }
    return filtro;
  }

  protected cambiarVista(valor: string): void {
    if (valor === 'lista' || valor === 'tarjetas') {
      this.vista.set(valor);
    }
  }

  protected cambiarOrden(valor: string): void {
    if (valor === 'recientes' || valor === 'antiguos' || valor === 'titulo') {
      this.orden.set(valor);
      void this.cargar();
    }
  }

  protected limpiar(): void {
    this.categoriaId = '';
    this.tipoId = '';
    this.ano = '';
    this.departamentoId = '';
    this.municipioId = '';
    this.facultadId = '';
    this.universidadId = '';
    this.texto = '';
    this.orden.set('recientes');
    void this.cargar();
  }

  protected get hayFiltros(): boolean {
    return (
      this.categoriaId !== '' ||
      this.tipoId !== '' ||
      this.ano !== '' ||
      this.departamentoId !== '' ||
      this.municipioId !== '' ||
      this.facultadId !== '' ||
      this.universidadId !== '' ||
      this.texto.trim() !== ''
    );
  }

  /** «1 proyecto», «14 proyectos»: concordado siempre. */
  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }

  /**
   * Traduce un proyecto publicado a la fila compartida.
   *
   * <p>El marcado de esta fila salió de aquí a `shared/ui/fila-proyecto` porque
   * la lista bajo el mapa lo tenía copiado. Esta pantalla sigue decidiendo lo
   * suyo —el territorio compuesto y a dónde lleva la ficha, que cambia según se
   * consulte dentro o fuera del panel—; la forma ya no vive en dos sitios.
   *
   * <p>No pasa `estado`: aquí **todo lo visible está publicado** (RN-006), así
   * que la insignia diría siempre lo mismo.
   */
  protected filaDe(proyecto: ProyectoPublico): ProyectoEnFila {
    return {
      titulo: proyecto.titulo,
      territorio: this.territorio(proyecto),
      tipo: proyecto.tipo,
      categoria: proyecto.categoria,
      resumen: proyecto.resumen,
      autor: proyecto.autor,
      ano: proyecto.ano,
      documento: proyecto.documentoPrincipal,
      ods: proyecto.ods,
      ruta: this.rutaDetalle(proyecto),
    };
  }

  protected tipoDocumento(adjunto: AdjuntoPublico): string {
    const extension = adjunto.nombre.split('.').pop()?.toUpperCase();
    return extension && extension.length <= 5 ? extension : 'DOC';
  }

  protected elegirCategoria(id: string): void {
    this.categoriaId = this.categoriaId === id ? '' : id;
    void this.cargar();
  }

  protected territorio(proyecto: ProyectoPublico): string {
    const partes = [proyecto.comunidad, proyecto.municipio, proyecto.departamento].filter(Boolean);
    return partes.length ? partes.join(' · ') : 'Sin territorio indicado';
  }

  /**
   * La misma cara pública se usa fuera y dentro del panel, pero abrir una ficha
   * no puede borrar el lugar desde el que se llegó. Dentro de Proyectos se
   * conserva el shell y se vuelve al catálogo; fuera se mantiene el recorrido
   * anónimo del repositorio.
   */
  protected rutaDetalle(proyecto: ProyectoPublico): readonly string[] {
    if (this.baseDeLaFicha) {
      return [this.baseDeLaFicha, proyecto.codigo];
    }
    return this.incrustado()
      ? ['/admin/proyectos/publico', proyecto.codigo]
      : ['/repositorio', proyecto.codigo];
  }
}
