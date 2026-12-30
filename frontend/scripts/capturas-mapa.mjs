/**
 * Capturas del mapa territorial en un navegador de verdad.
 *
 * Existe porque el fallo de los tres modos no se podía diagnosticar: quien veía
 * la pantalla no podía leer el estado interno de MapLibre, y quien leía el
 * estado no podía ver el píxel. Esto hace las dos cosas a la vez y deja las
 * pruebas en disco.
 *
 *   node scripts/capturas-mapa.mjs [url]
 *
 * No forma parte del paquete que se despliega: es herramienta de verificación.
 */
import { mkdir, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

import { chromium } from 'playwright';

const RAIZ = join(dirname(fileURLToPath(import.meta.url)), '..');
const SALIDA = join(RAIZ, 'capturas-mapa');
const URL_MAPA = process.argv[2] ?? 'http://localhost:4200/mapa';
const MODOS = ['Mapa de calor', 'Relieve 3D', 'Mapa departamental'];

/** Lo que el mapa dice de sí mismo, para poder leer la captura con contexto. */
function diagnostico() {
  const elemento = document.querySelector('app-mapa-territorial');
  if (!elemento) return { error: 'sin componente de mapa en la página actual' };
  const componente = window.ng?.getComponent?.(elemento);
  const mapa = componente?.mapa;
  if (!mapa) return { error: 'sin instancia de mapa' };
  const estilo = mapa.getStyle();
  const visibilidad = (id) => {
    const capa = (estilo.layers ?? []).find((x) => x.id === id);
    return capa ? (capa.layout?.visibility ?? 'visible') : 'NO EXISTE';
  };
  const pintadas = (ids) => {
    const presentes = ids.filter((id) => mapa.getLayer(id));
    return presentes.length ? mapa.queryRenderedFeatures({ layers: presentes }).length : 0;
  };
  return {
    modo: componente.modoDelMapa(),
    zoom: Number(mapa.getZoom().toFixed(2)),
    centro: mapa
      .getCenter()
      .toArray()
      .map((n) => Number(n.toFixed(3))),
    terreno: Boolean(mapa.getTerrain()),
    lienzo: `${mapa.getCanvas().width}x${mapa.getCanvas().height}`,
    contenedor: `${mapa.getContainer().clientWidth}x${mapa.getContainer().clientHeight}`,
    calorDisponible: componente.calorDisponible(),
    limitesCargados: Boolean(componente.limitesTerritoriales()),
    visibilidad: {
      velo: visibilidad('velo-fuera-del-pais'),
      departamentos: visibilidad('departamentos-caribe'),
      calor: visibilidad('calor-hexagonos'),
      sombreado: visibilidad('sombreado-terreno-ideario'),
      gotasDepartamentos: visibilidad('gotas-departamentos'),
      gotasHexagonales: visibilidad('gotas-hexagonales'),
      gotasProyectos: visibilidad('gotas-proyectos'),
      gotasGruposMunicipales: visibilidad('gotas-grupos-municipales'),
      gotasUbicaciones: visibilidad('gotas-ubicaciones'),
    },
    departamentoAbierto: componente.departamentoAbierto()?.nombre ?? null,
    proyectoAbierto: componente.codigoDetalle(),
    proyectosEnLaLista: componente.proyectos().length,
    fichasApiladas: document.querySelectorAll('.ficha-apilada').length,
    // Cada ficha tiene que desplazarse por dentro; si el desplazamiento se lo
    // queda el panel, estos dos serían iguales al alto del panel entero.
    cuerposConScroll: [...document.querySelectorAll('.detalle-proyecto, .cuerpo-departamento')].map(
      (cuerpo) => ({
        clase: cuerpo.className,
        alto: cuerpo.clientHeight,
        contenido: cuerpo.scrollHeight,
      }),
    ),
    filasResaltadas: document.querySelectorAll('.lista-proyectos button.elegido').length,
    tramosDelReparto: [...document.querySelectorAll('.barra-estados > span')].map((tramo) =>
      tramo.getAttribute('data-estado'),
    ),
    pintadoEnPantalla: {
      calor: pintadas(['calor-hexagonos']),
      territorio: pintadas(['departamentos-caribe', 'velo-fuera-del-pais']),
      gotas: pintadas([
        'gotas-departamentos',
        'gotas-hexagonales',
        'gotas-proyectos',
        'gotas-grupos-municipales',
        'gotas-ubicaciones',
      ]),
      gotasDepartamentos: pintadas(['gotas-departamentos']),
      gotasHexagonales: pintadas(['gotas-hexagonales']),
      gotasProyectos: pintadas(['gotas-proyectos']),
      gotasGruposMunicipales: pintadas(['gotas-grupos-municipales']),
      gotasUbicaciones: pintadas(['gotas-ubicaciones']),
      departamentoPulsable: pintadas(['departamentos-caribe-pulsable']),
    },
    // Distingue «no llegaron los datos» de «llegaron y no se pintan», que son
    // dos fallos distintos y se arreglan en sitios distintos.
    fuentes: Object.fromEntries(
      [
        'departamentos-ideario',
        'limites-ideario',
        'municipios-ideario',
        'agregados-ideario',
        'calor-ideario',
      ].map((id) => {
        const fuente = mapa.getSource(id);
        const datos = fuente?._data;
        return [
          id,
          {
            rasgosEnMemoria: datos?.features?.length ?? (datos ? 1 : 0),
            cargada: mapa.isSourceLoaded(id),
            rasgosEnTeselas: mapa.querySourceFeatures(id).length,
          },
        ];
      }),
    ),
  };
}

/**
 * El mapa tarda en quedarse quieto; sin esto se fotografía a medio pintar. Si
 * no llega a reposo se sigue igualmente: una captura de un mapa que no carga es
 * justo la prueba que hace falta, no un motivo para abortar.
 */
async function esperarReposo(pagina) {
  try {
    await pagina.waitForFunction(
      () => {
        const componente = window.ng?.getComponent?.(
          document.querySelector('app-mapa-territorial'),
        );
        return Boolean(componente?.mapa?.loaded());
      },
      null,
      { timeout: 90_000 },
    );
  } catch {
    console.warn('El mapa no llegó a reposo; se captura el estado en el que quedó.');
  }
  await pagina.waitForTimeout(2_000);
}

const navegador = await chromium.launch({
  // SwiftShader: sin esto el headless no tiene WebGL y MapLibre no dibuja nada.
  args: ['--enable-unsafe-swiftshader', '--use-gl=angle', '--use-angle=swiftshader'],
});
const contexto = await navegador.newContext({ viewport: { width: 1440, height: 900 } });
const pagina = await contexto.newPage();
const errores = [];
pagina.on('console', (mensaje) => {
  if (mensaje.type() === 'error') errores.push(mensaje.text());
});
pagina.on('pageerror', (error) => errores.push(String(error)));

await mkdir(SALIDA, { recursive: true });
await pagina.goto(URL_MAPA, { waitUntil: 'networkidle' });
await esperarReposo(pagina);

const informe = { url: URL_MAPA, momento: new Date().toISOString(), pasos: [], errores };
informe.pasos.push({ paso: 'inicio', ...(await pagina.evaluate(diagnostico)) });
await pagina.screenshot({ path: join(SALIDA, '0-inicio.png') });

// La prueba geométrica: en cada corte solo puede existir una escala de gotas,
// y al subir de zoom la celda debe subdividirse sin cambiar de iconografía.
for (const zoom of [6, 6.5, 8, 10, 12, 13]) {
  await pagina.evaluate((nivel) => {
    const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
    componente.mapa.jumpTo({ zoom: nivel });
  }, zoom);
  await pagina.waitForTimeout(1_000);
  if (zoom >= 6.5 && zoom < 13) {
    const centroDeUnDato = await pagina.evaluate(() => {
      const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
      const rasgo = componente.mapa.queryRenderedFeatures({ layers: ['gotas-hexagonales'] })[0];
      return rasgo?.geometry?.type === 'Point' ? rasgo.geometry.coordinates : null;
    });
    if (centroDeUnDato) {
      await pagina.evaluate((centro) => {
        const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
        componente.mapa.jumpTo({ center: centro });
      }, centroDeUnDato);
      await pagina.waitForTimeout(500);
    }
  }
  informe.pasos.push({ paso: `relevo zoom ${zoom}`, ...(await pagina.evaluate(diagnostico)) });
}
await pagina.screenshot({ path: join(SALIDA, '0-relevo-municipal.png') });
await pagina.evaluate(() => {
  const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
  componente.mapa.jumpTo({ zoom: 6 });
});
await pagina.waitForTimeout(1_000);

for (const [indice, modo] of MODOS.entries()) {
  const boton = pagina.locator('.capas-mapa button', { hasText: modo });
  const deshabilitado = await boton.isDisabled();
  if (!deshabilitado) {
    await boton.click();
    await pagina.waitForTimeout(2_500);
  }
  informe.pasos.push({
    paso: modo,
    deshabilitado,
    titulo: await boton.getAttribute('title'),
    ...(await pagina.evaluate(diagnostico)),
  });
  const nombre = `${indice + 1}-${modo.toLowerCase().replace(/[^a-z0-9]+/g, '-')}.png`;
  await pagina.screenshot({ path: join(SALIDA, nombre) });
}

// Los pines no son una fotografía del arranque: una categoría vuelve a pedir
// ambos agregados y tiene que cambiar los conteos/distribución sin cambiar de
// iconografía. Se registra incluso si los datos demo solo tienen una categoría.
const filtroCategoria = pagina.locator('.filtros select').first();
if ((await filtroCategoria.count()) && (await filtroCategoria.locator('option').count()) > 1) {
  await filtroCategoria.selectOption({ index: 1 });
  await pagina.waitForTimeout(2_500);
  informe.pasos.push({ paso: 'filtro de categoría', ...(await pagina.evaluate(diagnostico)) });
  await pagina.screenshot({ path: join(SALIDA, '4-filtro-categoria.png') });
  await filtroCategoria.selectOption('');
  await pagina.waitForTimeout(2_500);
}

// Un departamento es un filtro global, no solo una ficha: municipios, gotas y
// resultados tienen que quedar dentro del mismo recorte.
const filtroDepartamento = pagina
  .locator('.filtros label', { hasText: 'Departamento' })
  .locator('select');
if (
  (await filtroDepartamento.count()) &&
  (await filtroDepartamento.locator('option').count()) > 1
) {
  await filtroDepartamento.selectOption({ label: 'Cesar' });
  await pagina.waitForTimeout(3_000);
  informe.pasos.push({
    paso: 'filtro global Cesar',
    ...(await pagina.evaluate(diagnostico)),
    filtro: await pagina.evaluate(() => {
      const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
      return componente.filtro();
    }),
    departamentosMunicipales: await pagina.locator('.resultado-ubicacion').allTextContents(),
    resultados: await pagina.locator('.lista-resultados-mapa > li').count(),
  });
  await pagina.screenshot({ path: join(SALIDA, '5-filtro-cesar-resultados.png'), fullPage: true });

  await filtroDepartamento.selectOption({ label: 'La Guajira' });
  await pagina.waitForTimeout(3_000);
  await pagina.evaluate(() => {
    const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
    componente.mapa.jumpTo({ zoom: 8.5 });
  });
  await pagina.waitForTimeout(3_000);

  const diagLaGuajira = await pagina.evaluate(diagnostico);
  const resultadosLaGuajira = await pagina.locator('.lista-resultados-mapa > li').count();
  const proyectosPanel = diagLaGuajira.proyectosEnLaLista;

  informe.pasos.push({
    paso: 'filtro global La Guajira zoom > 8',
    ...diagLaGuajira,
    resultadosInferiores: resultadosLaGuajira,
    comprobacion: {
      gotasHexagonalesRenderizadas: diagLaGuajira.pintadoEnPantalla.gotasHexagonales,
      gotasProyectosRenderizadas: diagLaGuajira.pintadoEnPantalla.gotasProyectos,
      resultadosInferiores: resultadosLaGuajira,
      proyectosDelPanel: proyectosPanel,
      sinErroresDeConsola: errores.length === 0,
    }
  });

  await pagina.screenshot({ path: join(SALIDA, '5-filtro-laguajira-proyectos-unicos.png'), fullPage: true });

  await filtroDepartamento.selectOption('');
  await pagina.waitForTimeout(2_500);
}

// ----- El recorrido completo: entrar, abrir un proyecto y salir --------------
//
// Es lo que no se puede comprobar con una prueba unitaria: que el clic sobre el
// territorio llegue a la capa correcta, que las dos fichas quepan a la vez y
// que la fila resaltada y la marca del mapa aparezcan del mismo clic.
// Se vuelve al mapa liso —el modo departamental quedó activo en el bucle
// anterior y volver a pulsarlo lo apaga— porque entrar en un departamento tiene
// que funcionar sin ninguna lectura encima, que es como el mapa abre.
await pagina.locator('.capas-mapa button', { hasText: 'Mapa departamental' }).click();
await pagina.waitForTimeout(1_500);

const lienzo = pagina.locator('.mapa-area canvas');
const caja = await lienzo.boundingBox();
// Sobre el centro del encuadre inicial, que es el Caribe: ahí siempre hay
// departamento debajo.
await lienzo.click({ position: { x: caja.width / 2, y: caja.height / 2 } });
await pagina.waitForTimeout(3_000);
informe.pasos.push({ paso: 'departamento abierto', ...(await pagina.evaluate(diagnostico)) });
await pagina.screenshot({ path: join(SALIDA, '5-departamento-abierto.png') });

const primerProyecto = pagina.locator('.lista-proyectos button').first();
if (await primerProyecto.count()) {
  await primerProyecto.click();
  await pagina.waitForTimeout(2_500);
  informe.pasos.push({ paso: 'ficha apilada', ...(await pagina.evaluate(diagnostico)) });
  await pagina.screenshot({ path: join(SALIDA, '6-ficha-apilada.png') });

  await pagina.locator('.ficha-proyecto .cabecera-apilada button').click();
  await pagina.waitForTimeout(1_000);
  informe.pasos.push({ paso: 'ficha cerrada', ...(await pagina.evaluate(diagnostico)) });
} else {
  informe.pasos.push({ paso: 'ficha apilada', omitido: 'el departamento no tiene proyectos' });
}

// En vista estrecha el panel es una hoja de media pantalla. Dos fichas ahí
// dentro es lo que más fácil se rompe, así que se comprueba que las dos siguen
// desplazándose por separado y que ninguna se queda sin alto.
await pagina.setViewportSize({ width: 390, height: 844 });
await pagina.waitForTimeout(1_500);
const primeroEnMovil = pagina.locator('.lista-proyectos button').first();
if (await primeroEnMovil.count()) {
  await primeroEnMovil.click();
  await pagina.waitForTimeout(2_000);
}
informe.pasos.push({ paso: 'vista estrecha', ...(await pagina.evaluate(diagnostico)) });
await pagina.screenshot({ path: join(SALIDA, '7-vista-estrecha.png') });

await writeFile(join(SALIDA, 'informe.json'), JSON.stringify(informe, null, 2), 'utf8');
await navegador.close();

console.log(JSON.stringify(informe, null, 2));
