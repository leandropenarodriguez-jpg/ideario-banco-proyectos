import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  model,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

import { CatalogosService, OpcionCatalogo } from '../../core/data/catalogos.service';
import { TaxonomiaService } from '../../core/data/taxonomia.service';
import { RegionTerritorial, TerritorioService } from '../../core/data/territorio.service';
import {
  ESTADOS_DEL_FLUJO,
  ETIQUETA_ESTADO,
  EstadoProyecto,
  UniversidadTaxonomia,
} from '../../core/models/modelos';
import { Recorte, SIN_RECORTE, cuantosRecortes } from '../../shared/filtros/recorte-en-url';
import { ArbolDeFiltro, NodoDeFiltro } from '../../shared/ui/arbol-de-filtro/arbol-de-filtro';
import { FiltroDesplegable } from '../../shared/ui/filtro-desplegable/filtro-desplegable';
import { Icono } from '../../shared/ui/icono/icono';
import { ClaveDeRango, RANGOS_DE_CARGA } from '../../shared/ui/barra-de-filtros/rango-de-carga';
import { VistasGuardadas } from './vistas-guardadas';

/** El rótulo de un rango, o nada si no hay rango puesto. */
function etiquetaDelRango(clave: ClaveDeRango | null): string | null {
  return RANGOS_DE_CARGA.find((opcion) => opcion.clave === clave)?.etiqueta ?? null;
}

/** Qué panel está desplegado. Solo uno a la vez. */
type PanelAbierto = 'estado' | 'zona' | 'entidad' | 'categoria' | 'tipo' | 'ods' | 'fechas' | 'vistas';

/** Cada eje que se puede quitar de uno en uno desde la línea de lo aplicado. */
export type EjeDelRecorte =
  | 'estados'
  | 'categoria'
  | 'zona'
  | 'entidad'
  | 'ano'
  | 'creadoDesde'
  | 'texto'
  | 'proyectos';

/**
 * Los tres ejes de fecha que pide el encargo, y cuál de ellos se puede filtrar.
 *
 * <p>Solo uno: el catálogo acepta `cargadoDesde`, y en la consulta eso compara
 * contra `proyecto.created_at` —está en `CatalogoRepository`—, o sea la fecha de
 * **creación**. Envío y publicación existen en los datos y se devuelven en cada
 * fila, pero no hay parámetro que los recorte, así que salen declarados y
 * apagados con su motivo: quien busca «publicados desde marzo» tiene que ver que
 * la pregunta está contemplada y todavía no se puede hacer.
 */
const EJES_DE_FECHA: readonly NodoDeFiltro[] = [
  { id: 'creacion', nombre: 'Fecha de creación', detalle: 'Cuándo se cargó' },
  { id: 'envio', nombre: 'Fecha de envío', detalle: 'El primer envío del proyecto' },
  {
    id: 'publicacion',
    nombre: 'Fecha de publicación',
    detalle: 'La última vez que se publicó',
  },
];

/**
 * Los años que se ofrecen.
 *
 * <p>El año de la ficha es un campo del proyecto, no una fecha: se elige de una
 * lista corta alrededor del presente y no del catálogo visible, porque sacarlo
 * del resultado ya filtrado sería circular —al elegir 2025 la lista se queda con
 * un año y no hay forma de volver a 2026—.
 */
function anosOfrecidos(hasta: number): readonly NodoDeFiltro[] {
  return Array.from({ length: 6 }, (_, atras) => {
    const ano = hasta - atras;
    return { id: String(ano), nombre: String(ano) };
  });
}

/**
 * La barra de filtros del tablero: todos los ejes que el sistema sabe recortar.
 *
 * <p><strong>Los filtros son el producto y no un accesorio.</strong> Un tablero
 * que solo enseña el total no responde ninguna pregunta que alguien tenga de
 * verdad; las preguntas son «cómo va Salud en el Magdalena» y «cuánto tarda esta
 * facultad», y las dos son recortes.
 *
 * <p><strong>Dos reglas deciden si esto se usa.</strong> La primera: lo aplicado
 * se ve siempre, sin abrir ningún desplegable, porque un tablero que enseña doce
 * proyectos de cuatrocientos y no dice por qué no confunde, miente. La segunda:
 * quitar es tan fácil como poner —cada eje tiene su equis en la línea de abajo, y
 * hay un «limpiar todo»—.
 *
 * <p><strong>Se reutilizan los controles que ya existen.</strong> El panel que se
 * despliega y el árbol con buscador salen del bloque del catálogo, sin cambios:
 * son la misma pieza con otro contenido, y una copia propia habría divergido en
 * el primer arreglo.
 *
 * <p><strong>Y dos ejes salen apagados</strong>, tipo y ODS, con el motivo
 * delante. Ninguna consulta de listado con sesión los acepta —ni el parámetro ni
 * el dato en las filas—, así que no se pueden recortar en ningún lado. Quitarlos
 * de la barra habría hecho creer que la pregunta no existe.
 */
@Component({
  selector: 'app-filtros-del-tablero',
  standalone: true,
  imports: [FormsModule, ArbolDeFiltro, FiltroDesplegable, Icono],
  templateUrl: './filtros-del-tablero.html',
  styleUrl: './filtros-del-tablero.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FiltrosDelTablero {
  private readonly catalogos = inject(CatalogosService);
  private readonly territorio = inject(TerritorioService);
  private readonly taxonomia = inject(TaxonomiaService);
  protected readonly guardadas = inject(VistasGuardadas);

  readonly recorte = model.required<Recorte>();

  /** Cuántos proyectos se están midiendo, para que la línea de lo aplicado lo diga. */
  readonly medidos = input<number | null>(null);

  protected readonly ejesDeFecha = EJES_DE_FECHA;
  protected readonly anos = anosOfrecidos(new Date().getFullYear());
  protected readonly rangos: readonly NodoDeFiltro[] = RANGOS_DE_CARGA.filter(
    (opcion) => opcion.clave !== 'siempre',
  ).map((opcion) => ({ id: opcion.clave, nombre: opcion.etiqueta }));

  protected readonly desplegado = signal<PanelAbierto | null>(null);
  protected readonly nombreDeLaVista = signal('');
  protected readonly avisoDeGuardado = signal('');

  private readonly categorias = signal<OpcionCatalogo[]>([]);
  private readonly tipos = signal<OpcionCatalogo[]>([]);
  private readonly regiones = signal<RegionTerritorial[]>([]);
  private readonly entidades = signal<UniversidadTaxonomia[]>([]);

  // ----- Árboles -------------------------------------------------------------

  /**
   * El territorio en sus tres niveles. Las regiones cerradas salen apagadas y con
   * el motivo: que aparezcan dice que la plataforma las contempla, y que no se
   * puedan pulsar dice que aún no operan.
   */
  protected readonly arbolDeZona = computed<NodoDeFiltro[]>(() =>
    this.regiones().map((region) => ({
      id: String(region.id),
      nombre: region.nombre,
      habilitado: region.habilitada,
      detalle: region.habilitada ? null : 'Todavía no opera',
      hijos: region.departamentos.map((departamento) => ({
        id: String(departamento.id),
        nombre: departamento.nombre,
        hijos: departamento.municipios.map((municipio) => ({
          id: String(municipio.id),
          nombre: municipio.nombre,
        })),
      })),
    })),
  );

  protected readonly arbolDeEntidades = computed<NodoDeFiltro[]>(() =>
    this.entidades().map((entidad) => ({
      id: String(entidad.id),
      nombre: entidad.nombre,
      detalle: entidad.sigla,
      hijos: entidad.facultades.map((facultad) => ({
        id: String(facultad.id),
        nombre: facultad.nombre,
        hijos: facultad.asignaturas.map((asignatura) => ({
          id: String(asignatura.id),
          nombre: asignatura.nombre,
          hijos: asignatura.grupos.map((grupo) => ({
            id: String(grupo.id),
            nombre: grupo.nombre,
            detalle: grupo.periodo,
          })),
        })),
      })),
    })),
  );

  protected readonly listaDeCategorias = computed<NodoDeFiltro[]>(() =>
    this.categorias().map((categoria) => ({ id: categoria.id, nombre: categoria.nombre })),
  );

  /**
   * La taxonomía real del servidor, ya elegible.
   *
   * <p>Estuvo apagada mientras `GET /proyectos` no aceptaba `tipoId` y sus filas
   * no traían el dato: se declaraba con el motivo a la vista en vez de
   * esconderla, porque una barra que no menciona un eje hace creer que la
   * pregunta no se puede hacer. Desde el 18-ago el servidor recorta por tipo y
   * lo devuelve resuelto en cada fila.
   */
  protected readonly listaDeTipos = computed<NodoDeFiltro[]>(() =>
    this.tipos().map((tipo) => ({ id: tipo.id, nombre: tipo.nombre })),
  );

  /**
   * Los diecisiete, elegibles. El número basta como identidad: el catálogo está
   * cerrado y los nombres y colores oficiales los pone la guía de ODS.
   *
   * <p>Se suman con O, igual que los estados.
   */
  protected readonly listaDeOds: readonly NodoDeFiltro[] = Array.from(
    { length: 17 },
    (_, indice) => ({
      id: String(indice + 1),
      nombre: `ODS ${indice + 1}`,
    }),
  );

  // ----- Chips de estado -----------------------------------------------------

  protected readonly chips = computed(() =>
    ESTADOS_DEL_FLUJO.map((clave) => ({
      clave,
      etiqueta: ETIQUETA_ESTADO[clave],
      elegido: this.recorte().estados.includes(clave),
    })),
  );

  // ----- Lo que se lee en cada ficha ----------------------------------------

  protected readonly resumenDeEstado = computed(() => {
    const estados = this.recorte().estados;
    if (!estados.length) {
      return 'Todos';
    }
    return estados.length === 1
      ? ETIQUETA_ESTADO[estados[0]]
      : `${estados.length} estados`;
  });

  protected readonly resumenDeZona = computed(
    () => this.nombreDeLaRama(this.arbolDeZona(), this.recorte().zona) ?? 'Todo el territorio',
  );

  protected readonly resumenDeEntidad = computed(
    () =>
      this.nombreDeLaRama(this.arbolDeEntidades(), this.recorte().entidad) ?? 'Todas las entidades',
  );

  protected readonly resumenDeCategoria = computed(
    () =>
      this.categorias().find((categoria) => categoria.id === this.recorte().categoriaId)?.nombre ??
      'Todas',
  );

  protected readonly resumenDeFechas = computed(() => {
    const recorte = this.recorte();
    const partes = [
      recorte.ano === null ? null : String(recorte.ano),
      etiquetaDelRango(recorte.creadoDesde),
    ].filter(Boolean);
    return partes.length ? partes.join(' · ') : 'Cualquiera';
  });

  protected readonly rutaDelRango = computed(() => {
    const rango = this.recorte().creadoDesde;
    return rango ? [rango] : [];
  });

  protected readonly rutaDelAno = computed(() => {
    const ano = this.recorte().ano;
    return ano === null ? [] : [String(ano)];
  });

  protected readonly rutaDeCategoria = computed(() => {
    const elegida = this.recorte().categoriaId;
    return elegida ? [elegida] : [];
  });

  protected readonly hayFechas = computed(
    () => this.recorte().ano !== null || this.recorte().creadoDesde !== null,
  );

  protected readonly puestos = computed(() => cuantosRecortes(this.recorte()));

  protected readonly resumenDeVistas = computed(() => {
    const cuantas = this.guardadas.vistas().length;
    if (!cuantas) {
      return 'Ninguna';
    }
    return cuantas === 1 ? '1 guardada' : `${cuantas} guardadas`;
  });

  /**
   * Lo aplicado, eje por eje y con su forma de quitarlo.
   *
   * <p>Uno por eje y no una frase: para quitar un recorte de una frase hay que
   * volver a abrir el panel del que salió y acordarse de cuál era, y eso hace que
   * en la práctica nadie los quite —se recarga la página—.
   */
  protected readonly aplicado = computed<readonly { eje: EjeDelRecorte; texto: string }[]>(() => {
    const recorte = this.recorte();
    const puestos: { eje: EjeDelRecorte; texto: string }[] = [];

    if (recorte.proyectos.length) {
      puestos.push({
        eje: 'proyectos',
        texto: `${recorte.proyectos.length} ${
          recorte.proyectos.length === 1 ? 'proyecto elegido' : 'proyectos elegidos'
        }`,
      });
    }
    if (recorte.estados.length) {
      puestos.push({
        eje: 'estados',
        texto: `Estado: ${recorte.estados.map((clave) => ETIQUETA_ESTADO[clave]).join(', ')}`,
      });
    }
    if (recorte.zona.length) {
      puestos.push({ eje: 'zona', texto: `Zona: ${this.resumenDeZona()}` });
    }
    if (recorte.entidad.length) {
      puestos.push({ eje: 'entidad', texto: `Entidad: ${this.resumenDeEntidad()}` });
    }
    if (recorte.categoriaId !== null) {
      puestos.push({ eje: 'categoria', texto: `Categoría: ${this.resumenDeCategoria()}` });
    }
    if (recorte.ano !== null) {
      puestos.push({ eje: 'ano', texto: `Año ${recorte.ano}` });
    }
    if (recorte.creadoDesde !== null) {
      puestos.push({
        eje: 'creadoDesde',
        texto: `Creados ${etiquetaDelRango(recorte.creadoDesde)?.toLowerCase()}`,
      });
    }
    if (recorte.texto) {
      puestos.push({ eje: 'texto', texto: `«${recorte.texto}»` });
    }
    return puestos;
  });

  constructor() {
    void this.cargarCatalogos();
  }

  // ----- Cambiar el recorte -------------------------------------------------

  protected alternar(panel: PanelAbierto): void {
    this.avisoDeGuardado.set('');
    this.desplegado.update((abierto) => (abierto === panel ? null : panel));
  }

  protected cerrarPaneles(): void {
    this.desplegado.set(null);
  }

  protected alternarEstado(clave: EstadoProyecto): void {
    const actuales = this.recorte().estados;
    this.cambiar({
      estados: actuales.includes(clave)
        ? actuales.filter((estado) => estado !== clave)
        : // En orden de flujo y no de clic: el orden del recorrido es
          // información, el de los clics no.
          ESTADOS_DEL_FLUJO.filter((estado) => estado === clave || actuales.includes(estado)),
    });
  }

  protected fijarZona(ruta: readonly NodoDeFiltro[]): void {
    this.cambiar({ zona: ruta.map((nodo) => nodo.id) });
  }

  protected fijarEntidad(ruta: readonly NodoDeFiltro[]): void {
    this.cambiar({ entidad: ruta.map((nodo) => nodo.id) });
  }

  protected fijarCategoria(ruta: readonly NodoDeFiltro[]): void {
    this.cambiar({ categoriaId: ruta.at(-1)?.id ?? null });
    this.cerrarPaneles();
  }

  protected fijarAno(ruta: readonly NodoDeFiltro[]): void {
    const elegido = ruta.at(-1)?.id;
    this.cambiar({ ano: elegido ? Number(elegido) : null });
  }

  protected fijarRango(ruta: readonly NodoDeFiltro[]): void {
    this.cambiar({ creadoDesde: (ruta.at(-1)?.id as ClaveDeRango) ?? null });
  }

  protected escribir(valor: string): void {
    this.cambiar({ texto: valor.trim() || null });
  }

  /** Quita un solo eje. Es la equis de la línea de lo aplicado. */
  quitar(eje: EjeDelRecorte): void {
    switch (eje) {
      case 'estados':
        return this.cambiar({ estados: [] });
      case 'categoria':
        return this.cambiar({ categoriaId: null });
      case 'zona':
        return this.cambiar({ zona: [] });
      case 'entidad':
        return this.cambiar({ entidad: [] });
      case 'ano':
        return this.cambiar({ ano: null });
      case 'creadoDesde':
        return this.cambiar({ creadoDesde: null });
      case 'texto':
        return this.cambiar({ texto: null });
      case 'proyectos':
        return this.cambiar({ proyectos: [] });
    }
  }

  limpiarTodo(): void {
    this.recorte.set(SIN_RECORTE);
    this.cerrarPaneles();
  }

  // ----- Vistas guardadas ---------------------------------------------------

  protected guardarVista(): void {
    const nombre = this.nombreDeLaVista().trim();
    if (!nombre) {
      this.avisoDeGuardado.set('Ponle un nombre para poder reconocerla después.');
      return;
    }
    const reemplaza = this.guardadas.existe(nombre);
    if (!this.guardadas.guardar(nombre, this.recorte())) {
      this.avisoDeGuardado.set(
        'No caben más vistas. Borra una de la lista para guardar esta.',
      );
      return;
    }
    this.nombreDeLaVista.set('');
    this.avisoDeGuardado.set(reemplaza ? `«${nombre}» actualizada.` : `«${nombre}» guardada.`);
  }

  protected aplicarVista(recorte: Recorte): void {
    this.recorte.set(recorte);
    this.cerrarPaneles();
  }

  protected borrarVista(nombre: string): void {
    this.guardadas.borrar(nombre);
    this.avisoDeGuardado.set(`«${nombre}» borrada.`);
  }

  // ----- Interno ------------------------------------------------------------

  private cambiar(parte: Partial<Recorte>): void {
    this.recorte.set({ ...this.recorte(), ...parte });
  }

  /** El nombre del nivel más fino de una rama, buscándolo en el árbol. */
  private nombreDeLaRama(
    raices: readonly NodoDeFiltro[],
    ruta: readonly string[],
  ): string | null {
    let nivel: readonly NodoDeFiltro[] = raices;
    let nombre: string | null = null;
    for (const id of ruta) {
      const encontrado: NodoDeFiltro | undefined = nivel.find((nodo) => nodo.id === id);
      if (!encontrado) {
        break;
      }
      nombre = encontrado.nombre;
      nivel = encontrado.hijos ?? [];
    }
    return nombre;
  }

  /**
   * Los cuatro catálogos se piden a la vez y por separado: que falle la taxonomía
   * no puede dejar sin territorio al filtro de zona.
   */
  private async cargarCatalogos(): Promise<void> {
    const [categorias, tipos, regiones, arbol] = await Promise.allSettled([
      this.catalogos.categorias(),
      this.catalogos.tiposDeProyecto(),
      this.territorio.regiones(),
      this.taxonomia.obtenerArbol(false),
    ]);
    if (categorias.status === 'fulfilled') {
      this.categorias.set(categorias.value);
    }
    if (tipos.status === 'fulfilled') {
      this.tipos.set(tipos.value);
    }
    if (regiones.status === 'fulfilled') {
      this.regiones.set(regiones.value);
    }
    if (arbol.status === 'fulfilled') {
      this.entidades.set(arbol.value.universidades);
    }
  }
}
