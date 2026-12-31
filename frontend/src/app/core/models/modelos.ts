/**
 * Modelo de dominio de Ideario (Fase 1, frontend).
 * Estados, roles y campos de la ficha según el SDD: no ampliar sin acordarlo.
 */

export type EstadoProyecto =
  | 'borrador'
  | 'enviado'
  | 'en_revision'
  | 'devuelto'
  | 'aprobado'
  | 'rechazado'
  | 'publicado'
  | 'archivado';

/**
 * Los ocho estados en orden de flujo, que es el orden en que se recorren.
 *
 * <p>Es una secuencia y no un conjunto: ordenarlos por cuántos proyectos hay en
 * cada uno convertiría el recorrido de un proyecto en un ranking. Vive aquí, con
 * el tipo, porque lo necesitan el panel de control, el análisis y los filtros, y
 * escrito tres veces bastaría con añadir un estado para que dos listas se
 * quedaran cortas sin que nada avisara.
 */
export const ESTADOS_DEL_FLUJO: readonly EstadoProyecto[] = [
  'borrador',
  'enviado',
  'en_revision',
  'devuelto',
  'aprobado',
  'publicado',
  'rechazado',
  'archivado',
];

export const ETIQUETA_ESTADO: Record<EstadoProyecto, string> = {
  borrador: 'Borrador',
  enviado: 'Enviado',
  en_revision: 'En revisión',
  devuelto: 'Devuelto',
  aprobado: 'Aprobado',
  rechazado: 'Rechazado',
  publicado: 'Publicado',
  archivado: 'Archivado',
};

/**
 * Roles del sistema. El visitante no aparece: es un usuario anónimo, no una
 * cuenta. El contrato lo fija el backend (`ADMINISTRADOR`/`ESTUDIANTE`/
 * `PROFESOR`); aquí se recibe en minúsculas.
 */
export type Rol = 'administrador' | 'estudiante' | 'profesor';

export const ETIQUETA_ROL: Record<Rol, string> = {
  administrador: 'Administrador',
  estudiante: 'Estudiante',
  profesor: 'Profesor',
};

/** Rol de quien firma un proyecto; los administradores no son autores. */
export type TipoAutor = Extract<Rol, 'estudiante' | 'profesor'>;

export type EstadoCuenta = 'pendiente' | 'aprobada' | 'rechazada';

export interface Usuario {
  id: string;
  nombre: string;
  correo: string;
  rol: Rol;
  /** Los profesores quedan pendientes hasta que un administrador los apruebe. */
  estadoCuenta: EstadoCuenta;
  activo: boolean;
}

export interface Ubicacion {
  departamento: string;
  municipio: string;
}

export interface DocumentoAdjunto {
  id: string;
  nombre: string;
  tamanoKb: number;
  subidoEl: string; // ISO
}

/**
 * Autor tal como lo expone la API: solo lo publicable. El correo y el estado
 * de la cuenta no salen del backend en este contexto (RN-010).
 */
export interface AutorProyecto {
  id: string;
  nombre: string;
  tipoAutor: TipoAutor;
}

/** Ficha estructurada del proyecto. */
export interface Proyecto {
  id: string;
  codigo: string; // p. ej. PRY-2026-0148
  titulo: string;
  tipo: string;
  categoria: string;
  resumen: string;
  planteamientoProblema: string;
  justificacion: string;
  objetivoGeneral: string;
  objetivosEspecificos: string[];
  metodologia: string;
  impacto: string;
  palabrasClave: string[];
  ubicacion: Ubicacion;
  documentos: DocumentoAdjunto[];
  estado: EstadoProyecto;
  autor: AutorProyecto;
  recibidoEl: string; // ISO
}

/** Fila resumida para tablas del panel. */
export type ProyectoResumen = Pick<
  Proyecto,
  'id' | 'codigo' | 'titulo' | 'categoria' | 'ubicacion' | 'estado' | 'autor' | 'recibidoEl'
>;

/**
 * Los últimos proyectos publicados del panel.
 *
 * <p>No es `ProyectoResumen`: aquel lleva `recibidoEl`, la fecha del primer
 * envío, y esta lista ya no ordena por eso. Trae la fecha de la **publicación
 * vigente**, que es lo que el panel promete enseñar. Se declara aparte en vez
 * de añadir un campo opcional al resumen para que el tipo no admita las dos
 * fechas a la vez y haya que elegir en cada pantalla cuál se pinta.
 */
export type ProyectoPublicadoReciente = Omit<ProyectoResumen, 'recibidoEl'> & {
  readonly publicadoEl: string; // ISO
};

/**
 * Fila del catálogo de gestión, con los huecos declarados.
 *
 * No es `ProyectoResumen`: aquel promete categoría, ubicación y autor, y el
 * catálogo **devuelve nulos a propósito**. Los cruces del servidor son por la
 * izquierda para que un proyecto a medio llenar aparezca, que es justo el que un
 * administrador necesita encontrar. Un tipo que prometa lo que no llega no da
 * error de compilación: revienta en pantalla con el primer borrador.
 */
export interface ProyectoDeCatalogo {
  readonly id: string;
  readonly codigo: string;
  readonly titulo: string;
  readonly estado: EstadoProyecto;
  readonly ano?: number | null;
  readonly categoria?: string | null;
  /**
   * La naturaleza del proyecto: investigación, innovación, institucional,
   * emprendimiento o aula.
   *
   * Es un eje **ortogonal** a la categoría —un proyecto de innovación puede ser
   * agropecuario—, así que son dos campos y no uno compuesto: fundirlos crearía
   * combinaciones que no existen.
   *
   * Opcional como el resto de los cruzados: el servidor los resuelve con `LEFT
   * JOIN` para que un proyecto sin tipo declarado siga apareciendo, que es justo
   * el que un administrador más necesita encontrar.
   */
  readonly tipoId?: string | null;
  readonly tipo?: string | null;
  readonly ubicacion?: {
    readonly departamento?: string | null;
    readonly municipio?: string | null;
  } | null;
  readonly autor?: {
    readonly id?: string | null;
    readonly nombre?: string | null;
    readonly tipoAutor?: string | null;
  } | null;
  readonly creadoEl: string; // ISO
  readonly recibidoEl: string; // ISO
}

// --------------------------------------------------------------------------
// Notificaciones dentro del sistema (bloque 2.C)
// --------------------------------------------------------------------------

/** Tipos que emite el backend, espejo del CHECK de `user_notifications`. */
export type TipoNotificacion =
  | 'proyecto_devuelto'
  | 'proyecto_aprobado'
  | 'proyecto_rechazado'
  | 'proyecto_publicado'
  | 'publicacion_retirada'
  | 'observacion_nueva'
  | 'proyecto_en_bandeja'
  | 'cuenta_por_aprobar'
  | 'espera_excesiva'
  | 'decision_reversible'
  | 'autoaprobacion_registrada';

export interface Notificacion {
  id: string;
  tipo: TipoNotificacion;
  proyectoId: string | null;
  codigoProyecto: string | null;
  tituloProyecto: string | null;
  cuentaId: string | null;
  nombreCuenta: string | null;
  leida: boolean;
  fecha: string;
}

export interface BandejaDeNotificaciones {
  content: Notificacion[];
  noLeidas: number;
}

// --------------------------------------------------------------------------
// Repositorio público (bloque 1.G)
// --------------------------------------------------------------------------

/**
 * Lo que el sistema muestra a un visitante anónimo. Son tipos aparte de los del
 * área autenticada a propósito: si compartieran forma, añadir un campo allí lo
 * publicaría aquí sin que nadie lo decidiera.
 */
/**
 * Un ODS tal como se enseña en una ficha de lista: número, nombre y su color
 * oficial. **Solo se compone con contribuciones validadas**; la declarada sin
 * revisar no sale a la cara pública, porque una cosa es lo que el autor dice y
 * otra lo que la revisión confirmó.
 */
export interface OdsEnFicha {
  numero: number;
  nombre: string;
  color: string;
}

export interface ProyectoPublico {
  codigo: string;
  titulo: string;
  resumen: string | null;
  categoria: string | null;
  tipo: string | null;
  departamento: string | null;
  municipio: string | null;
  autor: string | null;
  tipoDeAutor: TipoAutor | null;
  ano: number | null;
  publicadoEl: string | null;
  documentoPrincipal: AdjuntoPublico | null;
  /**
   * Contribución ODS **validada**. Opcional en el tipo porque una respuesta
   * anterior al 14-ago no la trae; ausente y vacía significan lo mismo para la
   * ficha, que simplemente no enseña la fila.
   */
  ods?: OdsEnFicha[];
  comunidad?: string | null;
  beneficiarios?: number | null;
  periodoAcademico?: string | null;
}

export interface AdjuntoPublico {
  id: string;
  nombre: string;
  tamano: number;
}

export interface FichaPublica extends ProyectoPublico {
  planteamientoProblema: string | null;
  justificacion: string | null;
  objetivoGeneral: string | null;
  objetivosEspecificos: string[];
  metodologia: string | null;
  impacto: string | null;
  palabrasClave: string[];
  universidad: string | null;
  facultad: string | null;
  adjuntos: AdjuntoPublico[];
  aliadoComunitario?: string | null;
  coautores?: string | null;
  tutorNombre?: string | null;
}

export interface FiltroPublico {
  categoriaId?: string;
  tipoId?: string;
  ano?: number;
  departamentoId?: string;
  municipioId?: string;
  facultadId?: string;
  universidadId?: string;
  texto?: string;
  orden?: 'recientes' | 'antiguos' | 'titulo';
}

// --------------------------------------------------------------------------
// Validación (bloque 1.E)
// --------------------------------------------------------------------------

/** Estados que esperan decisión; la bandeja no muestra ningún otro. */
export type EstadoPendiente = Extract<EstadoProyecto, 'enviado' | 'en_revision'>;

/** Fila de la bandeja: lo justo para decidir si abrir sin tener que abrir. */
export interface FilaBandeja {
  id: string;
  codigo: string;
  titulo: string;
  estado: EstadoPendiente;
  autor: string | null;
  grupo: string | null;
  facultad: string | null;
  categoria: string | null;
  recibidoEl: string;
  adjuntos: number;
}

export interface FiltroBandeja {
  estado?: EstadoPendiente;
  categoriaId?: string;
  facultadId?: string;
  grupoId?: string;
}

/** Las tres decisiones del administrador (RN-005). */
export type DecisionProyecto = 'aprobado' | 'rechazado' | 'devuelto';

export interface ObservacionProyecto {
  id: string;
  contenido: string;
  autor: string | null;
  fecha: string;
}

export interface AutorrevisionAuditoria {
  proyectoId: string;
  codigo: string;
  titulo: string;
  decision: DecisionProyecto;
  revisor: string | null;
  automatica: boolean;
  fecha: string;
}

/** `estadoAnterior` es nulo solo en la creación del borrador. */
export interface PasoHistorial {
  estadoAnterior: EstadoProyecto | null;
  estadoNuevo: EstadoProyecto;
  autor: string | null;
  /**
   * Si el movimiento lo decidió el análisis (bloque 2.A). El autor sigue siendo
   * quien autorizó el análisis, así que sin esta marca el historial contaría
   * que revisó a mano un proyecto que no llegó a abrir.
   */
  automatica: boolean;
  autorrevision: boolean;
  /** Si existe, esta fila registra la reversión de una decisión previa. */
  revertidaPor?: string | null;
  motivoReversion?: string | null;
  fecha: string;
}

// --------------------------------------------------------------------------
// Gestión de cuentas · nivel superior (bloque 1.F)
// --------------------------------------------------------------------------

/** Distinta de `activo`: aquella es la baja lógica, esta una medida reversible. */
export type GradoSuspension = 'ninguna' | 'total' | 'envio';

export const ETIQUETA_SUSPENSION: Record<GradoSuspension, string> = {
  ninguna: 'Sin restricción',
  total: 'Suspensión total',
  envio: 'Sin enviar proyectos',
};

/** Qué implica cada grado, en palabras del usuario y no del esquema. */
export const EXPLICACION_SUSPENSION: Record<GradoSuspension, string> = {
  ninguna: 'La cuenta vuelve a funcionar con normalidad.',
  total: 'No podrá iniciar sesión. Pierde el acceso a todo, incluido lo suyo.',
  envio:
    'Podrá entrar y consultar sus proyectos, pero no crear ni enviar ninguno nuevo. ' +
    'Sirve para frenar a alguien sin dejarlo fuera.',
};

export interface CuentaDeDirectorio {
  id: string;
  nombre: string;
  correo: string;
  rol: Rol;
  estadoCuenta: EstadoCuenta;
  activa: boolean;
  suspension: GradoSuspension;
  /** Solo para deshabilitar y explicar; no habilita nada. */
  nivelSuperior: boolean;
  institucion: string | null;
  programa: string | null;
  creadaEl: string;
}

export interface FiltroCuentas {
  rol?: Rol;
  estadoCuenta?: EstadoCuenta;
  suspension?: GradoSuspension;
  texto?: string;
}

// --------------------------------------------------------------------------
// Registro de autores (bloque 1.D)
// --------------------------------------------------------------------------

/**
 * Alta pública. El rol admite solo autor: `administrador` no aparece aquí
 * porque el backend lo rechaza (RN-002) y ofrecerlo insinuaría que existe.
 */
export interface RegistroAutor {
  nombre: string;
  correo: string;
  contrasena: string;
  rol: TipoAutor;
  institucion: string;
  programa: string;
  municipioId: string;
  aceptaTerminos: boolean;
  autorizaTratamiento: boolean;
  tutorId?: string;
}

// --------------------------------------------------------------------------
// Proyectos del autor (bloque 1.D)
// --------------------------------------------------------------------------

/**
 * Un lugar donde se aplica el proyecto, tal como lo declara el autor.
 *
 * <p>Sin identificador: el servidor reemplaza la lista entera en cada guardado,
 * así que un identificador solo serviría para intentar editar el lugar de otro
 * proyecto. La coordenada va completa o no va —las dos o ninguna—, y el
 * servidor rechaza la mitad con un 400.
 */
export interface UbicacionDeFicha {
  municipioId: string;
  centroPoblado: string | null;
  resguardo: string | null;
  poblacionAfectada: boolean;
  poblacionObjetivo: boolean;
  latitud: number | null;
  longitud: number | null;
}

/** Profesor vigente disponible como tutor/revisor (sin correo, RN-010). */
export interface TutorDisponible {
  readonly id: string;
  readonly nombre: string;
  readonly institucion: string | null;
  readonly programa: string | null;
}

/** Ficha tal como viaja al backend. Sin estado, código ni dueño: no son del autor. */
export interface FichaEnviada {
  titulo: string | null;
  categoriaId: string | null;
  tipoId: string | null;
  municipioId: string | null;
  resumen: string | null;
  planteamientoProblema: string | null;
  justificacion: string | null;
  objetivoGeneral: string | null;
  objetivosEspecificos: string[];
  metodologia: string | null;
  impacto: string | null;
  palabrasClave: string[];
  ano: number | null;
  autorizaPublicacion: boolean;
  /**
   * Los lugares donde se aplica, con su punto en el mapa. Es la **única** fuente
   * de la ubicación de un proyecto: `municipioId` es el municipio principal de
   * la ficha y no responde a «dónde está esto» en un mapa.
   */
  ubicaciones: UbicacionDeFicha[];
  /** Profesor tutor elegido por el estudiante para revisión docente. */
  tutorId?: string | null;
  comunidad?: string | null;
  aliadoComunitario?: string | null;
  beneficiarios?: number | null;
  periodoAcademico?: string | null;
  coautores?: string | null;
}

/** Detalle que devuelve el backend para un proyecto. */
export interface ProyectoDetalle extends FichaEnviada {
  id: string;
  codigo: string;
  estado: EstadoProyecto;
  grupoId: string | null;
  tutorId?: string | null;
  tutorNombre?: string | null;
  /**
   * Quién es el autor. Es lo único con lo que se puede comparar: `autorPrincipal`
   * es para leer, y dos personas pueden llamarse igual o cambiarse el nombre en
   * su perfil.
   */
  autorId: string | null;
  autorPrincipal: string | null;
  /**
   * Paso en el que se dejó el formulario la última vez. Viaja también en un
   * proyecto que ya no se puede editar: ahí se abre en solo lectura, y hacerlo
   * por donde se dejó sigue siendo mejor que devolver al principio.
   */
  pasoGuardado: PasoDeBorrador;
  recibidoEl: string | null;
  creadoEl: string;
  actualizadoEl?: string;
}

/** Fila del listado propio del autor. */
/**
 * Un proyecto en la bandeja de su propio autor.
 *
 * <p>No lleva autor: en su bandeja siempre es él, y lo que no se necesita no se
 * serializa. El backend lo sirve como `ProyectoPropioResponse`, que es la misma
 * escalera del catálogo pero sin cruzar los roles de la cuenta.
 *
 * <p>`recibidoEl` es la fecha del **primer envío**, así que un borrador la trae
 * en nulo: nunca se envió. Es el dato que distingue las dos bandejas sin
 * preguntar por el estado.
 */
export interface ProyectoDeAutor {
  readonly id: string;
  readonly codigo: string;
  readonly titulo: string | null;
  readonly estado: EstadoProyecto;
  readonly ano: number | null;
  readonly categoria: string | null;
  readonly ubicacion: {
    readonly departamento: string | null;
    readonly municipio: string | null;
  } | null;
  readonly paso: PasoEnBandeja;
  readonly creadoEl: string;
  /** Última escritura. En la bandeja de borradores es con lo que se elige cuál se retoma. */
  readonly actualizadoEl: string;
  readonly recibidoEl: string | null;
}

/**
 * Dónde quedó el autor dentro del formulario. Es un **marcador de lectura**, no
 * un progreso: dice en qué pantalla se quedó, no cuánto lleva relleno. Nadie
 * puede deducir de aquí que la ficha esté completa hasta el paso 4, y por eso no
 * se pinta como una barra que se llena.
 *
 * <p>El número y el total los calcula el servidor. Contarlos en el cliente
 * obligaría a que la lista del formulario y la de la API coincidieran para
 * siempre, y el día que dejaran de hacerlo la bandeja diría «paso 6 de 5» sin
 * que nada fallara.
 */
export interface PasoEnBandeja {
  readonly clave: PasoDeBorrador;
  readonly numero: number;
  readonly total: number;
}

/**
 * Los pasos del formulario, tal como los nombra el servidor. Es **el** contrato:
 * la pantalla del formulario lo reexporta como `ClavePaso` en vez de declarar su
 * propia lista, porque dos listas de lo mismo acaban discrepando y la que se
 * equivoque romperá al guardar, no al compilar.
 */
export type PasoDeBorrador =
  | 'identificacion'
  | 'formulacion'
  | 'ubicacion'
  | 'punto'
  | 'documentos'
  | 'envio';

/** Bandejas del autor. El nombre viaja al servidor tal cual. */
export type BandejaDelAutor = 'proyectos' | 'borradores';

/** Ocupación y tope de la bandeja de borradores. */
export interface CupoDeBorradores {
  readonly borradores: number;
  readonly maximo: number;
}

export interface AdjuntoProyecto {
  id: string;
  nombre: string;
  tipo: string;
  tamano: number;
  publico: boolean;
  subidoEl: string;
}

/** Campo que el backend señala como faltante al intentar enviar (422). */
export interface CampoFaltante {
  field: string;
  message: string;
}

// --------------------------------------------------------------------------
// Taxonomía académica (bloque 1.C)
// --------------------------------------------------------------------------

/** Niveles de la jerarquía académica, del más alto al más bajo. */
export type NivelTaxonomia = 'universidad' | 'facultad' | 'asignatura' | 'grupo';

export interface GrupoTaxonomia {
  id: string;
  nombre: string;
  codigo: string;
  periodo: string; // p. ej. 2026-1
  activa: boolean;
  /** Proyectos anclados directamente a este grupo. */
  proyectos: number;
}

export interface AsignaturaTaxonomia {
  id: string;
  nombre: string;
  codigo: string;
  activa: boolean;
  grupos: GrupoTaxonomia[];
}

export interface FacultadTaxonomia {
  id: string;
  nombre: string;
  codigo: string;
  activa: boolean;
  asignaturas: AsignaturaTaxonomia[];
}

export interface UniversidadTaxonomia {
  id: string;
  nombre: string;
  sigla: string;
  activa: boolean;
  facultades: FacultadTaxonomia[];
}

export interface ArbolTaxonomia {
  universidades: UniversidadTaxonomia[];
}

/** Diff de una carga por nivel: lo que se crearía, actualizaría o desactivaría. */
export interface NivelDeCarga {
  creaciones: number;
  actualizaciones: number;
  desactivaciones: number;
  sinCambios: number;
  creadas: string[];
  actualizadas: string[];
  desactivadas: string[];
}

export interface ResultadoCargaTaxonomia {
  version: string;
  universidades: NivelDeCarga;
  facultades: NivelDeCarga;
  asignaturas: NivelDeCarga;
  grupos: NivelDeCarga;
}

/** Error de validación de la carga, con su ruta dentro del JSON. */
export interface ErrorDeCarga {
  field: string;
  message: string;
}

/**
 * Municipio del catálogo DANE, para ubicar una universidad nueva o encuadrar el
 * mapa sobre el territorio elegido. El centroide puede faltar: el catálogo
 * admite municipios sin coordenada y quien lo use tiene que resolver ese caso.
 */
export interface MunicipioCatalogo {
  id: string;
  nombre: string;
  codigoDane: string;
  latitud: number | null;
  longitud: number | null;
}

// --------------------------------------------------------------------------
// Dashboard del administrador
// --------------------------------------------------------------------------

export interface Indicador {
  etiqueta: string;
  valor: number;
  nota: string;
}

export interface ConteoPorClave {
  clave: string;
  etiqueta: string;
  valor: number;
}

export interface PuntoSerieMensual {
  mes: string; // etiqueta corta, p. ej. "ago"
  valor: number;
}

export type TipoActividad =
  'envio' | 'aprobacion' | 'devolucion' | 'rechazo' | 'publicacion' | 'usuario' | 'documento';

export interface Actividad {
  id: string;
  tipo: TipoActividad;
  descripcion: string;
  codigoProyecto?: string;
  fecha: string; // ISO
}

export interface ResumenDashboard {
  indicadores: Indicador[];
  enviosPorMes: PuntoSerieMensual[];
  porEstado: ConteoPorClave[];
  porCategoria: ConteoPorClave[];
  actividadReciente: Actividad[];
  proyectosRecientes: ProyectoPublicadoReciente[];
}

// --------------------------------------------------------------------------
// Análisis por IA (bloque 2.A)
// --------------------------------------------------------------------------

export type ModoDeAnalisis = 'automatico' | 'semiautomatico' | 'manual';

export type EstadoDelAnalisis =
  'pendiente' | 'en_proceso' | 'completado' | 'fallido' | 'descartado';

export type DimensionDeRubrica =
  'PLANTEAMIENTO' | 'COHERENCIA' | 'RIGOR' | 'VIABILIDAD' | 'IMPACTO' | 'COMPLETITUD';

export type ConfianzaDelAnalisis = 'ALTA' | 'MEDIA' | 'BAJA';

/**
 * De dónde sale una observación. Sin origen el hallazgo no se guarda: es lo que
 * permite al ingeniero verificar, y sin verificación esto no es auditable.
 */
export interface OrigenDelHallazgo {
  tipo: 'CAMPO_DE_FICHA' | 'BLOQUE_DE_TEXTO';
  referencia: string;
}

export interface HallazgoDelAnalisis {
  observacion: string;
  origen: OrigenDelHallazgo;
}

export interface ValoracionDeDimension {
  dimension: DimensionDeRubrica;
  /** `AUSENTE` no es un fallo: es lo que impide que el modelo rellene el hueco. */
  estado: 'VALORADA' | 'AUSENTE';
  valoracion: string;
  hallazgos: HallazgoDelAnalisis[];
  recomendaciones: string[];
  confianza: ConfianzaDelAnalisis;
}

export interface ResultadoDelAnalisis {
  versionDelPrompt: string;
  modelo: string;
  dimensiones: ValoracionDeDimension[];
}

/**
 * El análisis vigente de un proyecto.
 *
 * <p>`resultado` trae la edición si existe, y `resultadoOriginal` conserva lo
 * que dijo la máquina: sin él no se podría comparar, que es justamente para lo
 * que se guarda aparte. Ambos llegan como texto JSON sin interpretar.
 */
export interface AnalisisProyecto {
  id: string;
  proyectoId: string;
  estado: EstadoDelAnalisis;
  resultado: string | null;
  resultadoOriginal: string | null;
  editado: boolean;
  editadoPor: string | null;
  editadoEl: string | null;
  modelo: string | null;
  versionDelPrompt: string | null;
  unidadesEntrada: number | null;
  unidadesSalida: number | null;
  duracionMs: number | null;
  motivoDelFallo: string | null;
  terminadoEl: string | null;
  /**
   * Por dónde va el análisis, y solo mientras corre.
   *
   * Los tres son `null` fuera de `en_proceso`, y eso es parte del contrato: un
   * análisis terminado con un «7 de 12» al lado obligaría a decidir cuál de los
   * dos datos creer. El servidor los borra al terminar.
   *
   * Llegan también por el flujo de `/analisis/eventos`, que empuja este mismo
   * objeto cada vez que el motor avanza.
   */
  fase: FaseDelAnalisis | null;
  progresoActual: number | null;
  progresoTotal: number | null;
}

/**
 * Las dos partes del análisis que tardan y cuyo tamaño se conoce de antemano.
 *
 * No son estados: viven dentro de `en_proceso`. El resto del flujo es
 * instantáneo, y anunciarlo como fase daría un porcentaje que salta del diez al
 * noventa sin trabajo en medio.
 */
export type FaseDelAnalisis = 'extraccion' | 'evaluacion';

export interface ConfiguracionDeAnalisis {
  modo: ModoDeAnalisis;
  motorDisponible: boolean;
  motivoDeIndisponibilidad: string | null;
}

// --------------------------------------------------------------------------
// Objetivos de Desarrollo Sostenible y mapa territorial (bloque 3)
// --------------------------------------------------------------------------

/** Catálogo oficial y cerrado de los 17 ODS. */
export interface ObjetivoDesarrolloSostenible {
  numero: number;
  nombre: string;
  color: string;
}

export type EstadoValidacionOds = 'sin_declaracion' | 'sin_validar' | 'validada' | 'objetada';
export type ResultadoRevisionOds = Extract<EstadoValidacionOds, 'validada' | 'objetada'>;

export interface ContribucionOds {
  id: string;
  numeroOds: number;
  nombreOds: string;
  color: string;
  principal: boolean;
  contribucion: string;
  automatica: boolean;
  analisisId: string | null;
  estadoValidacion: Exclude<EstadoValidacionOds, 'sin_declaracion'>;
  observacion: string | null;
}

export interface DeclaracionOdsProyecto {
  declaracionId: string | null;
  version: number | null;
  requiereDeclaracion: boolean;
  declaradaPorId: string | null;
  declaradaEl: string | null;
  estadoValidacion: EstadoValidacionOds;
  validadaEl: string | null;
  validadaPorId: string | null;
  validadaPor: string | null;
  via: 'revision' | 'publicacion' | null;
  contribuciones: ContribucionOds[];
}

export interface ContribucionOdsEnviada {
  numeroOds: number;
  principal: boolean;
  contribucion: string;
}

export interface RevisionOdsEnviada {
  declaracionId: string;
  resultados: Array<{
    contribucionId: string;
    resultado: ResultadoRevisionOds;
    observacion: string | null;
  }>;
}

export type DimensionIndicadorOds =
  'municipio' | 'departamento' | 'categoria' | 'universidad' | 'ano';

export interface FiltroTerritorial {
  categoriaId?: string;
  estado?: EstadoProyecto;
  grupoId?: string;
  ano?: number;
  departamentoId?: string;
  municipioId?: string;
}

/**
 * Encuadre inicial del mapa. Lo declara el backend junto al resto de la
 * cartografía: el frontend no decide dónde empieza el territorio. Alejarse
 * después es del usuario, así que esto solo fija la primera vista.
 */
export interface LimitesMapa {
  oeste: number;
  sur: number;
  este: number;
  norte: number;
}

export interface ConfiguracionMapa {
  styleUrl: string;
  attribution: string;
  limitesIniciales?: LimitesMapa;
}

/**
 * Celda hexagonal ya contada por el servidor.
 *
 * Los vértices llegan resueltos —el cliente no descifra el índice— como pares
 * **latitud-longitud** y **sin cerrar**: quien construye la geometría invierte
 * el orden al de GeoJSON y repite el primer vértice al final.
 */
export interface CeldaCalorMapa {
  indice: string;
  proyectos: number;
  vertices: Array<[number, number]>;
}

/** Un tramo de la escala del calor. Sin `hasta` es el último, abierto. */
export interface TramoCalorMapa {
  desde: number;
  hasta: number | null;
}

/**
 * `disponible` en falso con su `motivo` es una respuesta legítima y no un
 * error: con pocas observaciones el servidor se niega a dibujar una densidad
 * que no existe. `ladoEnKilometros` es lo que permite a la leyenda decir de qué
 * tamaño es cada celda, y una mancha sin escala no se puede interpretar.
 */
export interface RespuestaCalorMapa {
  resolucion: number;
  ladoEnKilometros: number;
  disponible: boolean;
  motivo: string | null;
  content: CeldaCalorMapa[];
}

/** Centro y recuento de una celda usada como marcador progresivo. */
export interface CeldaAgregadaMapa {
  indice: string;
  proyectos: number;
  latitud: number;
  longitud: number;
}

/**
 * Marcadores de la resolución elegida por el servidor. No tienen bandera de
 * disponibilidad porque, a diferencia del calor, persisten con cualquier
 * volumen de datos.
 */
export interface RespuestaAgregadosMapa {
  resolucion: number;
  ladoEnKilometros: number;
  content: CeldaAgregadaMapa[];
}

/** Geometría ya simplificada por el servidor, en [longitud, latitud]. */
export interface RegionTerritorial {
  id: string;
  nombre: string;
  codigoDane: string | null;
  poligonos: Array<Array<Array<[number, number]>>>;
}

export interface LimitesTerritoriales {
  pais: RegionTerritorial;
  departamentos: RegionTerritorial[];
}

export interface OpcionFiltroMapa {
  id: string;
  nombre: string;
}

export interface PaginaApi {
  size: number;
  number: number;
  totalElements: number;
  totalPages: number;
}

export interface TramoMapa {
  desde: number;
  hasta: number | null;
  representacion: RepresentacionMapa;
}

export interface MedicionMapa {
  tipo: string;
  unidad: string;
  ajustadoPorPoblacion: boolean;
  ajustadoPorUniversidades: boolean;
  calorDisponible: boolean;
  razonNoDisponible: string | null;
  minimoTotalUbicable: number;
  minimoMunicipios: number;
  minimoPorMunicipioParaCalor: number;
  tramos: TramoMapa[];
}

export interface CoberturaMapa {
  proyectosVisibles: number;
  /** Cuántos proyectos se pueden situar. Uno cuenta una vez aunque esté en varios municipios. */
  ubicables: number;
  /**
   * En cuántos sitios están, contando una vez por municipio. **Es lo que suman
   * las chinchetas del mapa**, y por eso se enseña: sin este número, contar las
   * gotas nunca daba `ubicables` y parecía que el mapa se inventaba proyectos
   * al hacer zoom.
   */
  ubicaciones: number;
  sinMunicipio: number;
  municipiosConDatos: number;
}

export type RepresentacionMapa = 'conteo_puntual' | 'calor_bajo' | 'calor_medio' | 'calor_alto';

export interface MunicipioMapa {
  municipio: { id: string; nombre: string; codigoDane: string };
  departamento: { id: string; nombre: string; codigoDane: string };
  latitud: number;
  longitud: number;
  proyectos: number;
  pesoCalor: number;
  representacion: RepresentacionMapa;
}

export interface RespuestaMunicipiosMapa {
  medicion: MedicionMapa;
  cobertura: CoberturaMapa;
  content: MunicipioMapa[];
  page: PaginaApi;
}

export interface DepartamentoMapa {
  id: string;
  nombre: string;
  codigoDane: string;
  proyectos: number;
}

export interface RespuestaDepartamentosMapa {
  content: DepartamentoMapa[];
}

export interface ProyectoEnMapa {
  id: string;
  codigo: string;
  titulo: string;
  estado: EstadoProyecto;
  autorId?: string | null;
  tutorId?: string | null;
  categoria: { id: string; nombre: string; slug: string } | null;
  municipio: {
    id: string;
    nombre: string;
    latitud: number;
    longitud: number;
  };
  departamento: string;
  resumen: string | null;
  autor: string | null;
  tipo: string | null;
  ano: number | null;
  /**
   * Contribución ODS **validada**, la misma que enseña el repositorio público:
   * la lista del mapa es esa lista vista desde el territorio, así que del mismo
   * proyecto tienen que decir lo mismo.
   */
  ods?: OdsEnFicha[];
  /** Adjunto público más antiguo; la fila lo pinta como portada. */
  documento?: AdjuntoPublico | null;
}

export interface DetalleProyectoMapa {
  id: string;
  codigo: string;
  titulo: string;
  estado: EstadoProyecto;
  autorId?: string | null;
  tutorId?: string | null;
  autor: string | null;
  grupo: string | null;
  categoria: { id: string; nombre: string; slug: string } | null;
  tipo: string | null;
  fechas: {
    creadoEl: string;
    recibidoEl: string | null;
    publicadoEl: string | null;
  };
  resumen: string | null;
  objetivoGeneral: string | null;
  objetivosEspecificos: string[];
  impactoNarrativo: string | null;
  ubicacion: {
    municipio: { id: string; nombre: string };
    departamento: { id: string; nombre: string };
    latitud: number;
    longitud: number;
  } | null;
  adjuntosPublicos: Array<{
    id: string;
    nombre: string;
    tamano: number;
    contenidoUrl: string;
  }>;
  /**
   * Fotografía de la zona. Decide el servidor: si no la hay, la ficha se lee
   * igual —el encabezado no es un hueco a la espera de una imagen—.
   */
  fotoZona?: {
    url: string;
    descripcion: string;
    atribucion: string | null;
  } | null;
  ods: Array<{
    numero: number;
    nombre: string;
    color: string;
    principal: boolean;
    contribucion: string;
    origenAutomatico: boolean;
  }>;
}

export interface GrupoIndicadorOds {
  tipo: DimensionIndicadorOds;
  id: string;
  nombre: string;
  latitud: number | null;
  longitud: number | null;
}

export interface ConteoOdsAgregado {
  numero: number;
  nombre: string;
  color: string;
  proyectos: number;
  principales: number;
  secundarios: number;
  originadosEnSugerenciaAutomatica: number;
}

export interface FilaIndicadorOds {
  grupo: GrupoIndicadorOds;
  proyectosUnicos: number;
  ods: ConteoOdsAgregado[];
}

export interface RespuestaIndicadoresOds {
  criterio: {
    medida: 'proyectos_con_contribucion_ods_validada';
    nota: string;
  };
  cobertura: {
    proyectosVisibles: number;
    sinDeclaracion: number;
    declaradoSinValidar: number;
    validado: number;
  };
  content: FilaIndicadorOds[];
  page: PaginaApi;
}
