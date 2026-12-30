import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  BandejaDelAutor,
  CampoFaltante,
  CupoDeBorradores,
  FichaEnviada,
  PasoDeBorrador,
  ProyectoDeAutor,
  ProyectoDeCatalogo,
  ProyectoDetalle,
} from '../models/modelos';

/**
 * Lo que la pantalla de gestión puede recortar. Todo opcional: ausente es «sin
 * recorte», que no es lo mismo que un recorte vacío.
 */
export interface FiltroDeCatalogo {
  /**
   * Estados admitidos. Viaja como `estado` repetido porque el catálogo de
   * gestión enseña lo ya validado, y eso son dos estados a la vez. Recortarlo en
   * el cliente rompería el recuento y la paginación, que el servidor calcula
   * sobre el recorte real.
   */
  readonly estados?: readonly string[];
  readonly categoriaId?: string | null;
  readonly ano?: number | null;
  /** Instante ISO que calcula el navegador: el servidor no sabe en qué huso está quien mira. */
  readonly cargadoDesde?: string | null;
  /** Zona de aplicación: dónde se lleva a cabo el proyecto. */
  readonly regionId?: string | null;
  readonly departamentoId?: string | null;
  readonly municipioId?: string | null;
  /** Origen académico: de qué entidad y de qué grupo sale. No es lo mismo que la zona. */
  readonly entidadId?: string | null;
  readonly facultadId?: string | null;
  readonly asignaturaId?: string | null;
  readonly grupoId?: string | null;
  /**
   * Naturaleza del proyecto. Ortogonal a la categoría: un proyecto de innovación
   * puede ser agropecuario, así que son dos ejes y no uno compuesto.
   */
  readonly tipoId?: string | null;
  /** Las otras dos fechas del ciclo, además de la de carga. Instantes ISO. */
  readonly enviadoDesde?: string | null;
  readonly publicadoDesde?: string | null;
  /**
   * Objetivos declarados. Viajan repetidos y se suman con **O**: quien pide «3 y
   * 4» busca lo que toque salud o educación, no lo que toque las dos cosas.
   */
  readonly ods?: readonly number[];
  readonly texto?: string | null;
}

export interface PaginaDeCatalogo {
  readonly content: ProyectoDeCatalogo[];
  readonly page: { readonly totalElements: number; readonly totalPages: number };
}

/** Añade el parámetro solo si trae algo; una cadena vacía es un filtro, no su ausencia. */
function conValor(
  params: HttpParams,
  nombre: string,
  valor: string | number | null | undefined,
): HttpParams {
  return valor === null || valor === undefined || valor === '' ? params : params.set(nombre, valor);
}

/**
 * De una jerarquía, manda solo el primer nivel que traiga valor. Los niveles
 * llegan del más fino al más general, así que el primero que exista es el que
 * eligió el usuario.
 *
 * <p>Está extraído porque son dos jerarquías con la misma regla: escrito dos
 * veces, la de zona y la de origen acabarían divergiendo el día que alguien
 * añada un nivel a una de las dos.
 */
function elNivelMasFino(
  params: HttpParams,
  niveles: readonly (readonly [string, string | null | undefined])[],
): HttpParams {
  const elegido = niveles.find(([, valor]) => valor !== null && valor !== undefined && valor !== '');
  return elegido ? params.set(elegido[0], elegido[1] as string) : params;
}

/**
 * Traduce un recorte a parámetros de consulta. Es **uno solo** para el catálogo
 * del administrador y para la bandeja del autor: son la misma escalera de
 * filtros contra la misma consulta, y escritos dos veces habrían divergido en
 * cuanto alguien añadiera un nivel a una de las dos jerarquías.
 *
 * <p>Los filtros viajan **solo si tienen valor**: mandar `categoriaId=` vacío no
 * es «sin filtro», es un filtro por la cadena vacía, y el servidor no tiene
 * forma de distinguirlo.
 *
 * <p>De cada jerarquía se manda **el nivel más fino elegido** y no todos a la
 * vez. Las dos jerarquías sí viajan juntas: son recortes distintos —dónde se
 * aplica y de dónde sale— y se suman como cualquier otro filtro.
 */
function parametrosDe(filtro: FiltroDeCatalogo, page: number, size: number): HttpParams {
  let params = new HttpParams().set('page', page).set('size', size);

  for (const estado of filtro.estados ?? []) {
    params = params.append('estado', estado);
  }

  params = conValor(params, 'categoriaId', filtro.categoriaId);
  params = conValor(params, 'ano', filtro.ano);
  params = conValor(params, 'cargadoDesde', filtro.cargadoDesde);
  params = conValor(params, 'enviadoDesde', filtro.enviadoDesde);
  params = conValor(params, 'publicadoDesde', filtro.publicadoDesde);
  params = conValor(params, 'texto', filtro.texto);
  params = conValor(params, 'tipoId', filtro.tipoId);
  // Repetido y no separado por comas, como los estados: es una suma con O y así
  // lo lee Spring en un `List<Integer>` sin que nadie tenga que partir cadenas.
  for (const objetivo of filtro.ods ?? []) {
    params = params.append('ods', objetivo);
  }
  params = elNivelMasFino(params, [
    ['municipioId', filtro.municipioId],
    ['departamentoId', filtro.departamentoId],
    ['regionId', filtro.regionId],
  ]);
  return elNivelMasFino(params, [
    ['grupoId', filtro.grupoId],
    ['asignaturaId', filtro.asignaturaId],
    ['facultadId', filtro.facultadId],
    ['entidadId', filtro.entidadId],
  ]);
}

export interface PaginaDeProyectosPropios {
  readonly content: ProyectoDeAutor[];
  readonly page: { readonly totalElements: number; readonly totalPages: number };
}

/**
 * Error de envío con la ficha incompleta. El backend devuelve en `errors` la
 * lista completa de campos que faltan; se transporta tal cual porque el
 * mensaje ya viene en español y redactar otro aquí duplicaría la regla.
 */
export class FichaIncompleta extends Error {
  constructor(readonly campos: CampoFaltante[], mensaje: string) {
    super(mensaje);
    this.name = 'FichaIncompleta';
  }
}

@Injectable({ providedIn: 'root' })
export class ProyectosService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/proyectos`;

  /** Todo proyecto nace anclado a su grupo académico y, opcionalmente, a un profesor tutor. */
  crear(grupoId: string, tutorId?: string | null): Promise<ProyectoDetalle> {
    const cuerpo = tutorId ? { grupoId, tutorId } : { grupoId };
    return firstValueFrom(this.http.post<ProyectoDetalle>(this.base, cuerpo));
  }

  detalle(id: string): Promise<ProyectoDetalle> {
    return firstValueFrom(this.http.get<ProyectoDetalle>(`${this.base}/${id}`));
  }

  /**
   * El catálogo completo para la pantalla de gestión.
   *
   * <p>Los filtros viajan **solo si tienen valor**: mandar `categoriaId=` vacío
   * no es «sin filtro», es un filtro por la cadena vacía, y el servidor no
   * tiene forma de distinguirlo.
   *
   * <p>De cada jerarquía se manda **el nivel más fino que el usuario haya
   * elegido** y no todos a la vez: municipio si lo hay, si no departamento, si
   * no región; y lo mismo bajando por entidad, facultad, asignatura y grupo.
   * Enviar varios obligaría al servidor a decidir cuál manda, y esa decisión ya
   * la tomó quien pulsó.
   *
   * <p>Las dos jerarquías **sí** viajan juntas: son recortes distintos —dónde se
   * aplica y de dónde sale— y se suman como cualquier otro filtro.
   */
  async catalogo(filtro: FiltroDeCatalogo, page = 0, size = 24): Promise<PaginaDeCatalogo> {
    return firstValueFrom(
      this.http.get<PaginaDeCatalogo>(this.base, { params: parametrosDe(filtro, page, size) }),
    );
  }

  /**
   * Proyectos de estudiantes asignados al profesor tutor autenticado.
   * El backend acota la consulta por identidad (`tutor_id = actorId`).
   */
  async tutorados(filtro: FiltroDeCatalogo, page = 0, size = 24): Promise<PaginaDeCatalogo> {
    return firstValueFrom(
      this.http.get<PaginaDeCatalogo>(`${this.base}/tutorados`, {
        params: parametrosDe(filtro, page, size),
      }),
    );
  }

  /**
   * La bandeja privada del autor: sus proyectos, con los mismos filtros del
   * catálogo y sin ver nada de nadie más.
   *
   * <p>El identificador del autor **no viaja**. Lo pone el servidor a partir de
   * la sesión, y su consulta lo exige por construcción: mandarlo desde aquí
   * habría convertido la propiedad en un filtro más, olvidable.
   *
   * <p>La bandeja manda sobre el estado. Pedir borradores desde la bandeja de
   * proyectos devuelve vacío, no borradores; esa regla vive en el servidor y
   * aquí no se replica, porque dos copias de la misma regla acaban discrepando.
   */
  async misProyectos(
    bandeja: BandejaDelAutor,
    filtro: FiltroDeCatalogo,
    page = 0,
    size = 60,
  ): Promise<PaginaDeProyectosPropios> {
    const params = parametrosDe(filtro, page, size).set('bandeja', bandeja);
    return firstValueFrom(
      this.http.get<PaginaDeProyectosPropios>(`${this.base}/mios`, { params }),
    );
  }

  cupoDeBorradores(): Promise<CupoDeBorradores> {
    return firstValueFrom(this.http.get<CupoDeBorradores>(`${this.base}/mios/cupo`));
  }

  /**
   * Guarda la ficha y, con ella, el paso donde se quedó el autor.
   *
   * <p>El paso viaja **en este mismo guardado** y no por una llamada suya. Es la
   * misma fila del servidor y la misma comprobación de concurrencia: separarlos
   * haría que navegar por el formulario mientras se autoguarda compitiera
   * consigo mismo y acabara rechazando el guardado por un conflicto que provocó
   * el propio usuario sin tocar nada.
   *
   * <p>Va como parámetro y no dentro de `ficha` porque no es contenido del
   * proyecto: es dónde estaba mirando quien lo escribe. Mezclarlo con la ficha
   * lo habría convertido en un campo más que se envía «porque estaba ahí».
   */
  guardarFicha(
    id: string,
    ficha: FichaEnviada,
    grupoId: string | null,
    actualizadoEl: string | null,
    pasoGuardado: PasoDeBorrador,
    tutorId?: string | null,
  ): Promise<ProyectoDetalle> {
    const tutor = tutorId !== undefined ? tutorId : ficha.tutorId;
    const cuerpo =
      tutor !== undefined
        ? { ...ficha, grupoId, tutorId: tutor, actualizadoEl, pasoGuardado }
        : { ...ficha, grupoId, actualizadoEl, pasoGuardado };
    return firstValueFrom(this.http.put<ProyectoDetalle>(`${this.base}/${id}`, cuerpo));
  }

  /**
   * @throws FichaIncompleta cuando el backend rechaza el envío con 422 y la
   *         lista de campos que faltan
   */
  async enviar(id: string): Promise<ProyectoDetalle> {
    try {
      return await firstValueFrom(
        this.http.post<ProyectoDetalle>(`${this.base}/${id}/envio`, {}),
      );
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 422) {
        const cuerpo = error.error as { message?: string; errors?: CampoFaltante[] } | null;
        throw new FichaIncompleta(
          cuerpo?.errors ?? [],
          cuerpo?.message ?? 'La ficha está incompleta.',
        );
      }
      throw error;
    }
  }

  /**
   * Archivado lógico (RN-007). El autor puede archivar sus proyectos en borrador
   * o devueltos (liberando cupo de borradores); un administrador puede archivar
   * cualquier proyecto que no esté ya archivado.
   */
  archivar(id: string): Promise<ProyectoDetalle> {
    return firstValueFrom(
      this.http.post<ProyectoDetalle>(`${this.base}/${id}/archivado`, {}),
    );
  }
}
