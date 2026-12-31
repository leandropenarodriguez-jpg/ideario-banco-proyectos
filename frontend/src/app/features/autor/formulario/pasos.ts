import { CampoFaltante, PasoDeBorrador } from '../../../core/models/modelos';

/**
 * Los pasos del formulario. **No** se declaran aquí: son los mismos que el
 * servidor guarda y devuelve, y escribir la lista dos veces significaría que un
 * día el formulario tiene un paso que la API no reconoce. Entonces guardar
 * respondería 400 sobre un paso que existe en pantalla, que es el fallo más
 * difícil de leer de todos.
 */
export type ClavePaso = PasoDeBorrador;

export interface DefinicionPaso {
  readonly clave: ClavePaso;
  readonly numero: number;
  readonly titulo: string;
  readonly nota: string;
}

export const PASOS: DefinicionPaso[] = [
  {
    clave: 'identificacion',
    numero: 1,
    titulo: 'Proyecto y comunidad',
    nota: 'Identidad, territorio y docente',
  },
  {
    clave: 'formulacion',
    numero: 2,
    titulo: 'Intervención y equipo',
    nota: 'Planteamiento, metodología y coautores',
  },
  {
    clave: 'documentos',
    numero: 3,
    titulo: 'Documento de la ficha',
    nota: 'Carga del documento principal y soportes',
  },
  {
    clave: 'envio',
    numero: 4,
    titulo: 'Revisión y envío',
    nota: 'Verificación, autorización y envío',
  },
];

/**
 * Convierte claves legadas del formulario anterior (`ubicacion`, `punto`)
 * a su bloque equivalente del formulario actual en cuatro pasos.
 */
export function normalizarPaso(paso: PasoDeBorrador | null | undefined): ClavePaso {
  if (paso === 'formulacion') {
    return 'formulacion';
  }
  if (paso === 'documentos') {
    return 'documentos';
  }
  if (paso === 'envio') {
    return 'envio';
  }
  return 'identificacion';
}

const PASO_POR_CAMPO: Record<string, ClavePaso> = {
  titulo: 'identificacion',
  tipo: 'identificacion',
  categoria: 'identificacion',
  grupo: 'identificacion',
  ano: 'identificacion',
  comunidad: 'identificacion',
  aliadoComunitario: 'identificacion',
  beneficiarios: 'identificacion',
  periodoAcademico: 'identificacion',
  municipio: 'identificacion',
  ubicaciones: 'identificacion',
  resumen: 'formulacion',
  planteamientoProblema: 'formulacion',
  justificacion: 'formulacion',
  objetivoGeneral: 'formulacion',
  objetivosEspecificos: 'formulacion',
  metodologia: 'formulacion',
  impacto: 'formulacion',
  coautores: 'formulacion',
  ods: 'formulacion',
  odsPrincipal: 'formulacion',
  contribucionesOds: 'formulacion',
  palabrasClave: 'formulacion',
  documentoPrincipal: 'documentos',
  autorPrincipal: 'envio',
  autorizaPublicacion: 'envio',
};

export function pasoDelCampo(campo: string): ClavePaso {
  if (campo.startsWith('ods') || campo.startsWith('contribucionesOds')) {
    return 'formulacion';
  }
  return PASO_POR_CAMPO[campo] ?? 'envio';
}

export function tituloDelPaso(clave: ClavePaso): string {
  const normalizado = normalizarPaso(clave);
  return PASOS.find((paso) => paso.clave === normalizado)?.titulo ?? 'Revisión y envío';
}

/** Faltantes agrupados por paso, para listarlos como los verá el usuario. */
export interface FaltantesDePaso {
  readonly paso: ClavePaso;
  readonly titulo: string;
  readonly campos: CampoFaltante[];
}

export function agruparFaltantes(campos: CampoFaltante[]): FaltantesDePaso[] {
  const porPaso = new Map<ClavePaso, CampoFaltante[]>();
  for (const campo of campos) {
    const paso = pasoDelCampo(campo.field);
    porPaso.set(paso, [...(porPaso.get(paso) ?? []), campo]);
  }
  return PASOS.filter((paso) => porPaso.has(paso.clave)).map((paso) => ({
    paso: paso.clave,
    titulo: paso.titulo,
    campos: porPaso.get(paso.clave) ?? [],
  }));
}
