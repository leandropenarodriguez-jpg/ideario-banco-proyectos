import { DestroyRef, inject } from '@angular/core';

const ATRIBUTO = 'data-escala';

/**
 * Cuántos armazones del área autenticada hay montados a la vez. Se cuenta en
 * vez de poner y quitar la marca a secas porque, si un día dos armazones
 * llegaran a solaparse durante una navegación, el que se destruye borraría la
 * escala del que acaba de entrar y la pantalla daría un salto de tamaño.
 */
let montados = 0;

/**
 * Enciende la escala compacta —el 80 % del puesto de trabajo— mientras el
 * armazón que la llama esté vivo, y la apaga al salir.
 *
 * <p>La reducción es una decisión de densidad de quien trabaja horas dentro:
 * muchas filas, muchas cifras. La cara pública se dibuja a tamaño natural, que
 * es donde manda la primera impresión y la tipografía está compuesta para leerse
 * de lejos.
 *
 * <p>La llaman los <strong>armazones</strong> —`Shell` y el del análisis, que
 * vive fuera de él—, no las pantallas: son la frontera que ya significa «hay
 * sesión». Así una pantalla pública nueva nace a tamaño natural sin que nadie
 * tenga que acordarse, y no hay lista de rutas que mantener.
 *
 * <p>Debe invocarse en un contexto de inyección (el constructor del armazón).
 */
export function usarEscalaCompacta(): void {
  const raiz = document.documentElement;
  montados += 1;
  raiz.setAttribute(ATRIBUTO, 'compacta');
  inject(DestroyRef).onDestroy(() => {
    montados -= 1;
    if (montados <= 0) {
      montados = 0;
      raiz.removeAttribute(ATRIBUTO);
    }
  });
}
