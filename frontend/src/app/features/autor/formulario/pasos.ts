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
    titulo: 'Identificación',
    nota: 'De qué proyecto se trata',
  },
  { clave: 'formulacion', numero: 2, titulo: 'Formulación', nota: 'El núcleo del proyecto' },
  { clave: 'ubicacion', numero: 3, titulo: 'Ubicación', nota: 'Dónde ocurre' },
  { clave: 'punto', numero: 4, titulo: 'Punto en el mapa', nota: 'Dónde exactamente' },
  { clave: 'documentos', numero: 5, titulo: 'Documentos', nota: 'Lo que respalda la ficha' },
  { clave: 'envio', numero: 6, titulo: 'Revisión y envío', nota: 'Comprueba y envía' },
];

/**
 * Paso donde vive cada campo que el backend puede señalar como faltante.
 *
 * <p>El nombre del campo lo fija el backend en el 422; este mapa es lo que
 * permite que cada aviso lleve al usuario al paso exacto en vez de dejarlo
 * buscando por un formulario de seis pantallas.
 */
const PASO_POR_CAMPO: Record<string, ClavePaso> = {
  titulo: 'identificacion',
  tipo: 'identificacion',
  categoria: 'identificacion',
  grupo: 'identificacion',
  ano: 'identificacion',
  resumen: 'formulacion',
  planteamientoProblema: 'formulacion',
  justificacion: 'formulacion',
  objetivoGeneral: 'formulacion',
  objetivosEspecificos: 'formulacion',
  metodologia: 'formulacion',
  impacto: 'formulacion',
  ods: 'formulacion',
  odsPrincipal: 'formulacion',
  contribucionesOds: 'formulacion',
  palabrasClave: 'formulacion',
  municipio: 'ubicacion',
  ubicaciones: 'punto',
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
  return PASOS.find((paso) => paso.clave === clave)?.titulo ?? 'Revisión y envío';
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
