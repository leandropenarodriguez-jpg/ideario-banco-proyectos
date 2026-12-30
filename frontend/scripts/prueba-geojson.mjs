/**
 * ¿Es el mapa el que no tesela GeoJSON, o son nuestras fuentes?
 *
 * Inyecta una fuente GeoJSON trivial en el mismo mapa y comprueba si carga y se
 * pinta. Si esta carga y las nuestras no, el fallo es de cómo las creamos; si
 * tampoco carga, el fallo está en el mapa.
 */
import { chromium } from 'playwright';

const navegador = await chromium.launch({
  args: ['--enable-unsafe-swiftshader', '--use-gl=angle', '--use-angle=swiftshader'],
});
const pagina = await navegador.newPage({ viewport: { width: 1440, height: 900 } });
const errores = [];
pagina.on('console', (m) => m.type() === 'error' && errores.push(m.text()));
pagina.on('pageerror', (e) => errores.push(String(e)));

await pagina.goto(process.argv[2] ?? 'http://localhost:4200/mapa', { waitUntil: 'networkidle' });
await pagina.waitForFunction(
  () => Boolean(window.ng?.getComponent?.(document.querySelector('app-mapa-territorial'))?.mapa),
  null,
  { timeout: 60_000 },
);
await pagina.waitForTimeout(6_000);

const resultado = await pagina.evaluate(async () => {
  const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
  const mapa = componente.mapa;
  const fallos = [];
  mapa.on('error', (evento) => fallos.push(String(evento?.error?.message ?? evento)));

  mapa.addSource('prueba-geojson', {
    type: 'geojson',
    data: {
      type: 'FeatureCollection',
      features: [
        {
          type: 'Feature',
          properties: {},
          geometry: {
            type: 'Polygon',
            coordinates: [
              [
                [-76, 9],
                [-73, 9],
                [-73, 12],
                [-76, 12],
                [-76, 9],
              ],
            ],
          },
        },
      ],
    },
  });
  mapa.addLayer({
    id: 'prueba-relleno',
    type: 'fill',
    source: 'prueba-geojson',
    paint: { 'fill-color': '#ff0000', 'fill-opacity': 0.8 },
  });

  await new Promise((resolver) => setTimeout(resolver, 5_000));

  const estadoDe = (id) => ({
    cargada: mapa.isSourceLoaded(id),
    enTeselas: mapa.querySourceFeatures(id).length,
  });

  return {
    prueba: {
      ...estadoDe('prueba-geojson'),
      pintada: mapa.queryRenderedFeatures({ layers: ['prueba-relleno'] }).length,
    },
    nuestras: {
      ubicaciones: estadoDe('municipios-ideario'),
      departamentos: estadoDe('departamentos-ideario'),
    },
    estiloCargado: mapa.isStyleLoaded(),
    mapaCargado: mapa.loaded(),
    fuentesDelEstilo: Object.keys(mapa.getStyle().sources),
    fallosDelMapa: fallos,
  };
});

await pagina.screenshot({ path: 'capturas-mapa/prueba-geojson.png' });
await navegador.close();
console.log(JSON.stringify({ ...resultado, erroresDeConsola: errores }, null, 2));
