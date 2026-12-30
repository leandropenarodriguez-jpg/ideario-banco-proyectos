/**
 * Contraste según WCAG 2.2, para decidir tinta sobre un color que no elegimos.
 *
 * <p>Los colores de los ODS son de Naciones Unidas y no se negocian: el 7 es
 * amarillo y el 13 verde oscuro, y sobre uno hay que escribir en tinta y sobre
 * el otro en blanco. Esa decisión no se puede tomar a ojo ni con la fórmula de
 * brillo YIQ que circula por ahí —la que pesa 299/587/114 y compara con 155—:
 * <strong>esa fórmula falla</strong> en varios de los diecisiete. Con el verde
 * del ODS 3 (#4C9F38) elige blanco, y blanco sobre ese verde da 3,3:1, por
 * debajo del 4,5:1 que exige la AA para texto normal.
 *
 * <p>Aquí se calcula la luminancia relativa de verdad (WCAG 2.2, 1.4.3) y se
 * elige la tinta que más contraste da. Es una función pura y con prueba, así que
 * la afirmación «todos los ODS pasan la AA» es comprobable y no una promesa.
 */

/** Negro azulado del sistema. La misma tinta que el resto de la interfaz. */
const TINTA_OSCURA = '#0d1b2e';

/** Papel. */
const TINTA_CLARA = '#ffffff';

/** El mínimo de la AA para texto normal. */
export const MINIMO_AA = 4.5;

/**
 * Luminancia relativa de un color, según la fórmula de WCAG 2.2.
 *
 * No es el brillo percibido a ojo: es la definición que usa el criterio de
 * contraste, y por eso es la única que sirve para afirmar que algo cumple.
 */
export function luminanciaRelativa(hex: string): number {
  const canales = descomponer(hex);
  if (!canales) {
    return 0;
  }
  const [rojo, verde, azul] = canales.map(linealizar);
  return 0.2126 * rojo + 0.7152 * verde + 0.0722 * azul;
}

/** Razón de contraste entre dos colores. Va de 1 a 21. */
export function razonDeContraste(uno: string, otro: string): number {
  const claro = Math.max(luminanciaRelativa(uno), luminanciaRelativa(otro));
  const oscuro = Math.min(luminanciaRelativa(uno), luminanciaRelativa(otro));
  return (claro + 0.05) / (oscuro + 0.05);
}

/**
 * La tinta que mejor se lee sobre ese fondo: la del sistema o papel.
 *
 * Devuelve el color literal y no una variable CSS porque quien lo usa lo pinta
 * sobre un color que llega en tiempo de ejecución, y una variable no se puede
 * medir contra él.
 */
export function tintaSobre(fondo: string): string {
  return razonDeContraste(fondo, TINTA_OSCURA) >= razonDeContraste(fondo, TINTA_CLARA)
    ? TINTA_OSCURA
    : TINTA_CLARA;
}

/** Cuánto contraste da la tinta elegida. Para poder afirmarlo con número. */
export function contrasteDeLaTinta(fondo: string): number {
  return razonDeContraste(fondo, tintaSobre(fondo));
}

function descomponer(hex: string): [number, number, number] | null {
  const valor = hex.trim().replace('#', '');
  if (!/^[0-9A-Fa-f]{6}$/.test(valor)) {
    return null;
  }
  return [
    Number.parseInt(valor.slice(0, 2), 16),
    Number.parseInt(valor.slice(2, 4), 16),
    Number.parseInt(valor.slice(4, 6), 16),
  ];
}

/** El paso que la fórmula de brillo se salta, y por el que se equivoca. */
function linealizar(canal: number): number {
  const proporcion = canal / 255;
  return proporcion <= 0.04045 ? proporcion / 12.92 : Math.pow((proporcion + 0.055) / 1.055, 2.4);
}
