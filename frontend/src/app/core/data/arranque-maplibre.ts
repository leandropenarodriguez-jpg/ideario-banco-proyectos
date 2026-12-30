import { setWorkerUrl } from 'maplibre-gl';

let preparado = false;

/**
 * Declara dónde vive el *worker* de MapLibre. **Cualquier pantalla que monte un
 * mapa tiene que llamar a esto antes.**
 *
 * <p>MapLibre 6 es ESM y carga su worker desde un archivo suelto en tiempo de
 * ejecución, no empaquetado. El empaquetador no puede reescribir esa URL, así
 * que hay que declararla: sin esto el navegador pide `maplibre-gl-worker.mjs`
 * junto al paquete, recibe un 404 y el mapa se queda sin worker.
 *
 * <p>Un mapa sin worker no tesela nada: ni las teselas vectoriales del mapa
 * base —de ahí un lienzo en blanco sin calles ni nombres— ni ninguna fuente
 * GeoJSON. No lanza error ni ensucia la consola; simplemente no se dibuja.
 *
 * <p>Vive aquí y no en un componente porque eso fue justo el fallo: la llamada
 * estaba en el componente de la ruta `/mapa`, que se carga de forma diferida.
 * La portada monta su propio mapa sin pasar por esa ruta, así que se quedaba
 * sin worker y llevaba la página de entrada del sitio con la cartografía en
 * blanco. Comprobado en navegador real: `openmaptiles` sin cargar y cero
 * rasgos pintados en `/inicio`, contra 491 en `/mapa`.
 */
export function prepararMapLibre(): void {
  if (preparado) {
    return;
  }
  setWorkerUrl('maplibre/maplibre-gl-worker.mjs');
  preparado = true;
}
