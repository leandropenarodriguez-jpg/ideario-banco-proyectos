/** Requisito de contraseña, visible desde el principio y no como reproche. */
export interface RequisitoContrasena {
  readonly etiqueta: string;
  readonly cumple: boolean;
}

export interface FuerzaContrasena {
  readonly requisitos: RequisitoContrasena[];
  readonly cumplidos: number;
  readonly total: number;
  /** `debil` | `media` | `fuerte`, para el color de la barra. */
  readonly nivel: 'vacia' | 'debil' | 'media' | 'fuerte';
}

/**
 * Los requisitos se enuncian siempre, y se van marcando conforme se cumplen.
 * Enseñarlos solo al fallar convierte una guía en un castigo.
 */
export function evaluarContrasena(valor: string): FuerzaContrasena {
  const requisitos: RequisitoContrasena[] = [
    { etiqueta: 'Al menos 12 caracteres', cumple: valor.length >= 12 },
    { etiqueta: 'Una mayúscula y una minúscula', cumple: /[a-z]/.test(valor) && /[A-Z]/.test(valor) },
    { etiqueta: 'Un número', cumple: /\d/.test(valor) },
    { etiqueta: 'Un símbolo', cumple: /[^A-Za-z0-9]/.test(valor) },
  ];
  const cumplidos = requisitos.filter((requisito) => requisito.cumple).length;

  let nivel: FuerzaContrasena['nivel'] = 'vacia';
  if (valor.length > 0) {
    nivel = cumplidos <= 1 ? 'debil' : cumplidos <= 3 ? 'media' : 'fuerte';
  }
  return { requisitos, cumplidos, total: requisitos.length, nivel };
}
