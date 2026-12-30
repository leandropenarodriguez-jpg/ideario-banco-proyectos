/**
 * Recorrido del mapa de la portada en un navegador de verdad.
 *
 * Hermano de `capturas-mapa.mjs`, y existe por el mismo motivo: el fallo que
 * dejó la portada sin cartografía —el worker de MapLibre pedido a una ruta que
 * devolvía 404— no se ve en la pantalla ni en la consola. Solo se ve
 * preguntándole al mapa si sus fuentes llegaron a teselar.
 *
 *   node scripts/capturas-portada.mjs [url]
 *
 * No forma parte del paquete que se despliega: es herramienta de verificación.
 */
import { mkdir, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

import { chromium } from 'playwright';

const RAIZ = join(dirname(fileURLToPath(import.meta.url)), '..');
const SALIDA = join(RAIZ, 'capturas-portada');
const URL_INICIO = process.argv[2] ?? 'http://localhost:4200/inicio';

/** Lo que el mapa de la portada dice de sí mismo. */
function diagnostico() {
  const cmp = window.ng?.getComponent?.(document.querySelector('app-mapa-portada mgl-map'));
  const mapa = cmp?.mapInstance;
  if (!mapa) return { error: 'sin instancia de mapa' };
  const fuentes = Object.keys(mapa.getStyle().sources ?? {});
  const pintadas = (ids) => {
    const presentes = ids.filter((id) => mapa.getLayer(id));
    return presentes.length ? mapa.queryRenderedFeatures({ layers: presentes }).length : 0;
  };
  return {
    // La prueba de que hay worker: sin él, `openmaptiles` nunca llega a true.
    basemapCargado: Object.fromEntries(
      fuentes
        .filter((id) => id === 'openmaptiles' || id === 'ne2_shaded')
        .map((id) => [id, mapa.isSourceLoaded(id)]),
    ),
    rasgosDelMapaBase: mapa.queryRenderedFeatures().length,
    territorio: pintadas(['velo-fuera-del-pais', 'departamentos-caribe']),
    pulsable: pintadas(['departamentos-caribe-pulsable']),
    proyectos: pintadas(['marcadores-portada', 'grupos-portada']),
    departamentoAbierto: document.querySelector('.hoja-portada h3')?.textContent?.trim() ?? null,
    filasDeLaLista: document.querySelectorAll('.hoja-lista button').length,
    fichaAbierta: Boolean(document.querySelector('.ficha-resumen, .ficha-meta')),
    // Ninguna ruta a documentos puede salir de la portada.
    enlacesADocumentos: [...document.querySelectorAll('app-mapa-portada a')]
      .map((a) => a.getAttribute('href') ?? '')
      .filter((href) => /adjunto|contenido|descarga/i.test(href)),
  };
}

const navegador = await chromium.launch({
  args: ['--enable-unsafe-swiftshader', '--use-gl=angle', '--use-angle=swiftshader'],
});
const contexto = await navegador.newContext({ viewport: { width: 1440, height: 900 } });
const pagina = await contexto.newPage();
const errores = [];
const fallosDeRed = [];
pagina.on('console', (m) => m.type() === 'error' && errores.push(m.text()));
pagina.on('pageerror', (e) => errores.push(String(e)));
pagina.on('response', (r) => {
  if (!r.ok() && /maplibre|worker/i.test(r.url())) fallosDeRed.push(`${r.status()} ${r.url()}`);
});

await mkdir(SALIDA, { recursive: true });
await pagina.goto(URL_INICIO, { waitUntil: 'networkidle' });
await pagina.waitForTimeout(8_000);

const informe = { url: URL_INICIO, momento: new Date().toISOString(), pasos: [], errores };
informe.pasos.push({ paso: 'inicio', ...(await pagina.evaluate(diagnostico)) });
await pagina.screenshot({ path: join(SALIDA, '0-portada.png') });

// El punto no se adivina: se le pide al propio mapa dónde cae un vértice del
// primer departamento. Un porcentaje del lienzo puede acabar sobre el mar y
// entonces la prueba diría «no se puede entrar» cuando sí se puede.
const punto = await pagina.evaluate(() => {
  const cmp = window.ng?.getComponent?.(document.querySelector('app-mapa-portada mgl-map'));
  const mapa = cmp?.mapInstance;
  if (!mapa) return null;
  const { width, height } = mapa.getCanvas().getBoundingClientRect();
  // Se barre la superficie preguntando lo mismo que preguntaría un clic. Es la
  // única forma fiable: cualquier proporción fija puede caer sobre el mar.
  for (let y = height * 0.15; y < height * 0.9; y += 8) {
    for (let x = width * 0.1; x < width * 0.95; x += 8) {
      const encima = mapa.queryRenderedFeatures([x, y], {
        layers: ['departamentos-caribe-pulsable'],
      });
      if (encima.length) {
        return { x, y, departamento: encima[0].properties?.nombre ?? null };
      }
    }
  }
  return null;
});
const lienzo = pagina.locator('app-mapa-portada canvas').first();
if (punto) {
  await lienzo.click({ position: { x: punto.x, y: punto.y } });
} else {
  const caja = await lienzo.boundingBox();
  await lienzo.click({ position: { x: caja.width * 0.55, y: caja.height * 0.42 } });
}
await pagina.waitForTimeout(3_500);
informe.pasos.push({ paso: 'departamento abierto', ...(await pagina.evaluate(diagnostico)) });
await pagina.screenshot({ path: join(SALIDA, '1-departamento.png') });

const primera = pagina.locator('.hoja-lista button').first();
if (await primera.count()) {
  await primera.click();
  await pagina.waitForTimeout(2_500);
  informe.pasos.push({ paso: 'ficha del proyecto', ...(await pagina.evaluate(diagnostico)) });
  await pagina.screenshot({ path: join(SALIDA, '2-ficha.png') });
} else {
  informe.pasos.push({
    paso: 'ficha del proyecto',
    omitido: 'el departamento no tiene publicados',
  });
}

informe.fallosDeRed = fallosDeRed;
await writeFile(join(SALIDA, 'informe.json'), JSON.stringify(informe, null, 2), 'utf8');
await navegador.close();
console.log(JSON.stringify(informe, null, 2));
