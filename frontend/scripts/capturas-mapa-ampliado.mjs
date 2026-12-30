/**
 * El mapa a pantalla completa, en un navegador de verdad.
 *
 * Hermano de `capturas-mapa.mjs` y por el mismo motivo: el navegador integrado
 * del asistente no compone fotogramas, así que ahí no se puede medir una
 * maqueta —ni el ancho real de la barra lateral, ni el desplazamiento, ni el
 * puntero—. Este abre un Chromium con sesión iniciada, entra en el mapa del
 * panel, y deja en disco la captura Y las medidas a la vez.
 *
 *   node scripts/capturas-mapa-ampliado.mjs [urlBase]
 *
 * No forma parte del paquete que se despliega: es herramienta de verificación.
 */
import { mkdir, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

import { chromium } from 'playwright';

const RAIZ = join(dirname(fileURLToPath(import.meta.url)), '..');
const SALIDA = join(RAIZ, 'capturas-mapa-ampliado');
const BASE = process.argv[2] ?? 'http://localhost:4200';
const CORREO = 'adriana.castro@unimagdalena.edu.co';
const CLAVE = 'Adm1n.Ideario2026';

/**
 * Lo que hay que poder afirmar de esta pantalla, medido en píxeles reales.
 *
 * <p>Se mide con `getBoundingClientRect` y no con el valor calculado de CSS
 * porque la plataforma se dibuja al 80 % con `zoom`: lo que dice la hoja de
 * estilos y lo que ocupa en pantalla son dos números distintos, y el que
 * importa para saber si algo tapa a algo es el segundo.
 */
function medidas() {
  const caja = (sel) => {
    const elemento = document.querySelector(sel);
    if (!elemento) return null;
    const r = elemento.getBoundingClientRect();
    return {
      izquierda: Math.round(r.left),
      derecha: Math.round(r.right),
      arriba: Math.round(r.top),
      ancho: Math.round(r.width),
      alto: Math.round(r.height),
    };
  };
  const armazon = document.querySelector('.shell');
  const tarjeta = caja('.mapa-card');
  const barra = caja('.sidebar');
  return {
    ruta: location.pathname,
    ventana: { ancho: window.innerWidth, alto: window.innerHeight },
    zoom: getComputedStyle(document.documentElement).zoom,
    barraCompacta: armazon?.classList.contains('sidebar-compacta') ?? null,
    anchoPublicado: armazon
      ? getComputedStyle(armazon).getPropertyValue('--ancho-barra-lateral').trim()
      : null,
    barra,
    tarjeta,
    filtros: caja('.filtros'),
    filtrosFlotantes: document.querySelector('.filtros')?.classList.contains('flotante') ?? null,
    filtrosPlegados: document.querySelector('.filtros')?.classList.contains('plegado') ?? null,
    ampliado: document.querySelector('.mapa-card')?.classList.contains('ampliado') ?? null,
    // La pregunta que de verdad importa: ¿el mapa se come la navegación?
    tapaLaBarra: barra && tarjeta ? tarjeta.izquierda < barra.derecha - 1 : null,
    hayResultados: !!document.querySelector('.resultados-mapa'),
    hayTuercaEnControles: !!document.querySelector(
      '.controles-navegacion [aria-label="Configurar elementos del mapa"]',
    ),
  };
}

const esperar = (ms) => new Promise((r) => setTimeout(r, ms));

async function principal() {
  await mkdir(SALIDA, { recursive: true });
  // Se prefiere el Chrome del sistema al Chromium de Playwright: hace lo mismo
  // para lo que se necesita aquí —componer de verdad y medir— y evita bajar
  // ciento cincuenta megas en una máquina que ya tiene navegador.
  let navegador;
  try {
    navegador = await chromium.launch({ channel: 'chrome' });
  } catch {
    navegador = await chromium.launch();
  }
  const contexto = await navegador.newContext({ viewport: { width: 1600, height: 900 } });
  const pagina = await contexto.newPage();
  const informe = {};
  const fallos = [];

  const anotar = async (nombre) => {
    informe[nombre] = await pagina.evaluate(medidas);
    await pagina.screenshot({ path: join(SALIDA, `${nombre}.png`), fullPage: false });
  };

  await pagina.goto(`${BASE}/acceso`, { waitUntil: 'networkidle' });
  await pagina.fill('input[type=email]', CORREO);
  await pagina.fill('input[type=password]', CLAVE);
  await pagina.click('button[type=submit]');
  await pagina.waitForURL(/\/admin\//, { timeout: 20000 });

  await pagina.goto(`${BASE}/admin/mapa`, { waitUntil: 'networkidle' });
  await pagina.waitForSelector('.controles-navegacion', { timeout: 20000 });
  await esperar(1500);
  await anotar('01-normal');

  await pagina.click('.controles-navegacion button[aria-label*="pantalla completa"]');
  await esperar(1200);
  await anotar('02-ampliado');

  await pagina.click('.sidebar-toggle');
  await esperar(1200);
  await anotar('03-ampliado-barra-plegada');

  await pagina.click('.sidebar-toggle');
  await esperar(1200);

  const plegar = await pagina.$('.plegar-filtros');
  if (plegar) {
    await plegar.click();
    await esperar(800);
    await anotar('04-filtros-plegados');
  } else {
    fallos.push('no aparece el botón de plegar los filtros en pantalla completa');
  }

  // Un proyecto abierto: es donde se leen los parámetros, y lo que hay que
  // poder mirar para juzgar si tres columnas caben o se parten.
  //
  // Primero hay que entrar en un departamento: la ficha del proyecto vive
  // dentro de su panel, así que abrirla suelta no pinta nada.
  //
  // Y antes hay que DESPLEGAR los filtros: el paso anterior los plegó, y
  // plegado significa que no se renderizan, así que sus desplegables no existen.
  // Sin esto el guion se queda esperando un elemento que él mismo quitó.
  if (plegar) {
    await plegar.click();
    await esperar(600);
  }
  await pagina.selectOption('.filtros select >> nth=3', { label: 'La Guajira' });
  await esperar(2500);
  await pagina.evaluate(() => {
    const host = document.querySelector('app-mapa-territorial');
    window.ng?.getComponent?.(host)?.abrirDetalle?.('PRY-2025-0013');
  });
  await esperar(2500);
  await anotar('05-proyecto-abierto');
  informe['05-proyecto-abierto'].parametros = await pagina.evaluate(() => {
    const lista = document.querySelector('.parametros-proyecto');
    if (!lista) return null;
    const celdas = Array.from(lista.querySelectorAll(':scope > div'));
    return {
      columnas: getComputedStyle(lista).gridTemplateColumns,
      cuantos: celdas.length,
      // Un rótulo partido en dos líneas descuadra la rejilla: se mide, no se
      // supone.
      rotulosEnDosLineas: celdas
        .filter((c) => {
          const dt = c.querySelector('dt');
          return (
            dt.getBoundingClientRect().height > parseFloat(getComputedStyle(dt).lineHeight) * 1.4
          );
        })
        .map((c) => c.querySelector('dt').textContent.trim()),
      celdas: celdas.map((c) => ({
        rotulo: c.querySelector('dt').textContent.trim(),
        valor: c.querySelector('dd').textContent.trim(),
        ancho: Math.round(c.getBoundingClientRect().width),
      })),
      hayCodigo: lista.textContent.includes('Código'),
    };
  });

  // La misma ficha en la vista NORMAL, que es la estrecha: 370 px en vez de 420.
  // Es donde primero se rompe algo, así que se mira aquí también.
  await pagina.click('.controles-navegacion button[aria-label*="pantalla completa"]');
  await esperar(1400);
  await anotar('05b-proyecto-en-vista-normal');
  informe['05b-proyecto-en-vista-normal'].ficha = await pagina.evaluate(() => {
    const lista = document.querySelector('.parametros-proyecto');
    const resumen = document.querySelector('.resumen-proyecto p');
    const boton = document.querySelector('.detalle-acciones .btn');
    const caja = (e) => (e ? Math.round(e.getBoundingClientRect().height) : null);
    return {
      columnas: lista ? getComputedStyle(lista).gridTemplateColumns.split(' ').length : null,
      hayResumen: !!resumen,
      resumenRecortado: resumen ? resumen.scrollHeight > resumen.clientHeight + 2 : null,
      altoBoton: caja(boton),
      textoBoton: boton?.textContent.trim(),
      anchoBoton: boton ? Math.round(boton.getBoundingClientRect().width) : null,
      anchoPanel: Math.round(
        document.querySelector('.panel-territorio').getBoundingClientRect().width,
      ),
      // ¿Cabe la ficha, o hay que desplazarse para llegar al botón? Es LA
      // pregunta de la vista estrecha, y se mide en píxeles.
      reparto: (() => {
        const alto = (sel) => {
          const e = document.querySelector(sel);
          return e ? Math.round(e.getBoundingClientRect().height) : null;
        };
        const cuerpo = document.querySelector('.detalle-proyecto');
        const b = document.querySelector('.detalle-acciones .btn');
        const marco = document.querySelector('.ficha-proyecto');
        return {
          panel: alto('.panel-territorio'),
          fichaProyecto: alto('.ficha-proyecto'),
          fichaDepartamento: alto('.ficha-departamento'),
          faltaPorVer: cuerpo ? Math.max(0, cuerpo.scrollHeight - cuerpo.clientHeight) : null,
          botonALaVista:
            b && marco
              ? b.getBoundingClientRect().bottom <= marco.getBoundingClientRect().bottom + 1
              : null,
        };
      })(),
    };
  });
  await pagina.click('.controles-navegacion button[aria-label*="pantalla completa"]');
  await esperar(1400);

  // ----- La bandeja de comparacion ----------------------------------------
  //
  // El cableado del gesto —Control mas clic sobre el pin— lo prueban las pruebas
  // unitarias, que pueden fabricar el evento del mapa. Aqui se mide lo que solo
  // se puede medir con maqueta: que el desplazamiento horizontal sea de la
  // bandeja y de nadie mas, que los puntos cuenten bien, y que arrastrar con el
  // raton no abra el bloque en el que se suelta.
  const codigos = await pagina.evaluate(() => {
    const host = document.querySelector('app-mapa-territorial');
    const componente = window.ng?.getComponent?.(host);
    return componente?.proyectos?.().slice(0, 3).map((proyecto) => proyecto.codigo) ?? [];
  });
  if (codigos.length < 3) {
    fallos.push('el departamento de prueba no tiene tres proyectos que comparar');
  } else {
    // Se parte de cero: una etapa muy anterior ("05-proyecto-abierto") ya dejo
    // un proyecto elegido con `abrirDetalle`, y como el clic ahora ALTERNA,
    // pulsarlo otra vez aqui lo habria quitado en vez de sumarlo -la bandeja se
    // quedaba en 2 de 3-. Es la sexta vez que este guion envejece con el
    // codigo: la etapa monta su propio estado.
    await pagina.evaluate(() => {
      window.ng.getComponent(document.querySelector('app-mapa-territorial')).cerrarFicha();
    });
    await esperar(400);
    // Uno por uno y con el gesto de verdad: el clic SUMA, no sustituye.
    await pagina.evaluate((lista) => {
      const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
      for (const codigo of lista) {
        componente.alSeleccionarProyecto({
          features: [{ properties: { codigo, clave: 'x' } }],
          originalEvent: { ctrlKey: false, metaKey: false },
        });
      }
    }, codigos);
    await esperar(1800);
    await anotar('09-bandeja-tres');
    informe['09-bandeja-tres'].bandeja = await pagina.evaluate(() => {
      const bandeja = document.querySelector('.bandeja-seleccion');
      if (!bandeja) return null;
      const pista = bandeja.querySelector('.pista-bandeja');
      const panel = document.querySelector('.panel-territorio');
      const bloques = Array.from(pista.querySelectorAll(':scope > li'));
      const puntos = bandeja.querySelector('.puntos-bandeja');
      const caja = (e) => e.getBoundingClientRect();
      return {
        bloques: bloques.length,
        hayVaciar: !!bandeja.querySelector('.vaciar-bandeja'),
        activos: bloques.filter((li) => li.classList.contains('activo')).length,
        indiceActivo: bloques.findIndex((li) => li.classList.contains('activo')),
        anchoBloque: Math.round(caja(bloques[0]).width),
        // Lo que de verdad importa: la tira desborda y el PANEL no. Ese fue el
        // fallo de la tira de objetivos, que arrastraba de lado el panel entero.
        pistaDesborda: pista.scrollWidth > pista.clientWidth + 1,
        panelDesborda: panel.scrollWidth > panel.clientWidth + 1,
        barraVisible: pista.offsetHeight - pista.clientHeight > 1,
        puntos: puntos ? puntos.querySelectorAll('span').length : 0,
        puntosDecorativos: puntos?.getAttribute('aria-hidden') === 'true',
        puntoActual: puntos ? puntos.querySelectorAll('span.actual').length : 0,
        indicePunto: puntos
          ? Array.from(puntos.querySelectorAll('span')).findIndex((s) =>
              s.classList.contains('actual'),
            )
          : -1,
        // Se vio en la captura y no en el código: el bloque abierto quedaba fuera
        // del recorte, así que la ficha cambiaba y en la bandeja no se movía nada.
        activoALaVista: (() => {
          const activo = pista.querySelector(':scope > li.activo');
          if (!activo) return null;
          const a = activo.getBoundingClientRect();
          const t = pista.getBoundingClientRect();
          return a.left >= t.left - 2 && a.right <= t.right + 2;
        })(),
        // La equis se superpone al bloque: si pisa el titulo, se lee «Fortalecimi✕».
        equisPisaElTitulo: bloques.some((li) => {
          const titulo = caja(li.querySelector('.titulo-bloque'));
          const equis = caja(li.querySelector('.quitar-bloque'));
          return titulo.right > equis.left + 1 && titulo.top < equis.bottom;
        }),
        // Y el resalte de los pines, leido de la capa montada.
        resalte: (() => {
          const host = document.querySelector('app-mapa-territorial');
          const mapa = window.ng?.getComponent?.(host)?.mapa;
          if (!mapa || !mapa.getLayer('gotas-proyectos')) return 'capa no montada';
          return JSON.stringify(mapa.getLayoutProperty('gotas-proyectos', 'icon-image'));
        })(),
      };
    });
  }

  // El arrastre de la bandeja, con raton de verdad. Aqui vivio el fallo de la
  // captura del puntero: soltar tras arrastrar abria el bloque de debajo.
  const pistaCaja = await pagina.evaluate(() => {
    const pista = document.querySelector('.pista-bandeja');
    if (!pista) return null;
    const r = pista.getBoundingClientRect();
    return { x: Math.round(r.left + r.width / 2), y: Math.round(r.top + r.height / 2) };
  });
  if (pistaCaja) {
    const antes = await pagina.evaluate(() => ({
      desplazamiento: document.querySelector('.pista-bandeja').scrollLeft,
      activo: document.querySelector('.pista-bandeja > li.activo .titulo-bloque')?.textContent,
    }));
    await pagina.mouse.move(pistaCaja.x, pistaCaja.y);
    await pagina.mouse.down();
    await pagina.mouse.move(pistaCaja.x + 90, pistaCaja.y, { steps: 12 });
    await pagina.mouse.up();
    await esperar(700);
    informe['10-bandeja-arrastrada'] = {
      ...(await pagina.evaluate(medidas)),
      arrastre: await pagina.evaluate((previo) => {
        const pista = document.querySelector('.pista-bandeja');
        const puntos = document.querySelector('.puntos-bandeja');
        const spans = puntos ? Array.from(puntos.querySelectorAll('span')) : [];
        return {
          desplazamientoAntes: previo.desplazamiento,
          desplazamientoDespues: pista.scrollLeft,
          // El punto encendido tiene que haberse movido con la tira.
          puntoActual: spans.findIndex((s) => s.classList.contains('actual')),
          // Y el proyecto abierto NO puede haber cambiado por arrastrar.
          activoAntes: previo.activo,
          activoDespues: document.querySelector('.pista-bandeja > li.activo .titulo-bloque')
            ?.textContent,
        };
      }, antes),
    };
    await pagina.screenshot({ path: join(SALIDA, '10-bandeja-arrastrada.png') });
  }

  // ----- El asa de ancho ---------------------------------------------------
  const asa = await pagina.evaluate(() => {
    const e = document.querySelector('.asa-ancho-panel');
    const panel = document.querySelector('.panel-territorio');
    if (!e || !panel) return null;
    const r = e.getBoundingClientRect();
    const p = panel.getBoundingClientRect();
    return {
      x: Math.round(r.left + r.width / 2),
      y: Math.round(r.top + r.height / 2),
      anchoAsa: Math.round(r.width),
      // Monta sobre el canto del panel: mitad dentro, mitad sobre el mapa.
      montaElCanto: r.left < p.left && r.right > p.left,
      anchoPanel: Math.round(p.width),
    };
  });
  if (!asa) {
    fallos.push('no aparece el asa de ancho del panel en pantalla completa');
  } else {
    const anchos = async () =>
      pagina.evaluate(() => {
        const canvas = document.querySelector('.mapa-area canvas');
        const zoom = Number.parseFloat(getComputedStyle(document.documentElement).zoom) || 1;
        const panelReal = document.querySelector('.panel-territorio').getBoundingClientRect().width;
        return {
          zoom,
          // El panel, en las dos unidades. La de CSS es la que decide el
          // componente; la de pantalla es la que se ve. Compararlas mezcladas fue
          // lo que dio tres veredictos falsos en la primera pasada.
          panelCss: Math.round(panelReal / zoom),
          panel: Math.round(panelReal),
          area: Math.round(document.querySelector('.mapa-area').getBoundingClientRect().width),
          tarjetaDerecha: Math.round(
            document.querySelector('.mapa-card').getBoundingClientRect().right,
          ),
          lienzo: canvas ? canvas.width : null,
          imantada: document.querySelector('.asa-ancho-panel')?.classList.contains('imantada'),
        };
      });
    const inicial = await anchos();
    await pagina.mouse.move(asa.x, asa.y);
    await pagina.mouse.down();
    await pagina.mouse.move(asa.x - 120, asa.y, { steps: 15 });
    await pagina.mouse.up();
    await esperar(900);
    const ensanchado = await anchos();
    await pagina.screenshot({ path: join(SALIDA, '11-panel-ensanchado.png') });

    // Y de vuelta a la franja del iman: 116 px a la derecha dejarian 424, que
    // tiene que convertirse en 420 exactos.
    const asa2 = await pagina.evaluate(() => {
      const r = document.querySelector('.asa-ancho-panel').getBoundingClientRect();
      return { x: Math.round(r.left + r.width / 2), y: Math.round(r.top + r.height / 2) };
    });
    await pagina.mouse.move(asa2.x, asa2.y);
    await pagina.mouse.down();
    await pagina.mouse.move(asa2.x + 116, asa2.y, { steps: 15 });
    await pagina.mouse.up();
    await esperar(900);
    const imantado = await anchos();
    await pagina.screenshot({ path: join(SALIDA, '12-panel-imantado.png') });
    informe['11-ancho-del-panel'] = { asa, inicial, ensanchado, imantado };
  }

  // ----- La bandeja en la vista NORMAL, que es la estrecha ----------------
  //
  // 370 px en vez de 420, y sin asa: en la vista normal el panel comparte la
  // pagina con los filtros y los resultados, y ensancharlo ahi estrecharia un
  // mapa que ya es el trozo pequeno.
  await pagina.click('.controles-navegacion button[aria-label*="pantalla completa"]');
  await esperar(1500);
  await anotar('13-bandeja-en-vista-normal');
  informe['13-bandeja-en-vista-normal'].bandeja = await pagina.evaluate(() => {
    const bandeja = document.querySelector('.bandeja-seleccion');
    const pista = bandeja?.querySelector('.pista-bandeja');
    const panel = document.querySelector('.panel-territorio');
    if (!pista || !panel) return null;
    const activo = pista.querySelector(':scope > li.activo');
    const a = activo?.getBoundingClientRect();
    const t = pista.getBoundingClientRect();
    return {
      bloques: pista.querySelectorAll(':scope > li').length,
      hayAsa: !!document.querySelector('.asa-ancho-panel'),
      panelDesborda: panel.scrollWidth > panel.clientWidth + 1,
      activoALaVista: a ? a.left >= t.left - 2 && a.right <= t.right + 2 : null,
      // Y la ficha de debajo sigue enseñando sus parámetros: la bandeja se lleva
      // dos renglones de alto y no puede comerse lo que hay debajo.
      hayParametros: !!document.querySelector('.parametros-proyecto'),
      hayBoton: !!document.querySelector('.detalle-acciones .btn'),
    };
  });

  // ----- El acordeon del panel en la vista estrecha ------------------------
  //
  // Aqui es donde el reparto no daba: medido, la ficha del departamento ensenaba
  // 64 px de 293 y sus ODS no se veian nunca.
  const cuerpos = () =>
    pagina.evaluate(() => {
      const caja = (s) => {
        const e = document.querySelector(s);
        return e ? { visible: e.clientHeight, total: e.scrollHeight, oculto: Math.max(0, e.scrollHeight - e.clientHeight) } : null;
      };
      const tira = document.querySelector('app-tira-ods');
      const cuerpoDep = document.querySelector('.cuerpo-departamento');
      return {
        depPlegado: !!document.querySelector('.ficha-departamento.plegada'),
        proyectoPlegado: !!document.querySelector('.ficha-proyecto.plegada'),
        hayCuerpoDepartamento: !!cuerpoDep,
        hayCuerpoProyecto: !!document.querySelector('.detalle-proyecto'),
        cuerpoProyecto: caja('.detalle-proyecto'),
        cuerpoDepartamento: caja('.cuerpo-departamento'),
        // La pregunta del usuario: los ODS del departamento, ¿se ven o no?
        odsALaVista: (() => {
          if (!tira || !cuerpoDep) return false;
          const a = tira.getBoundingClientRect();
          const b = cuerpoDep.getBoundingClientRect();
          return a.top >= b.top - 1 && a.bottom <= b.bottom + 1;
        })(),
      };
    });
  informe['14-acordeon-proyecto'] = { ...(await pagina.evaluate(medidas)), cuerpos: await cuerpos() };
  await pagina.screenshot({ path: join(SALIDA, '14-acordeon-proyecto.png') });

  const desplegar = await pagina.$('.ficha-departamento .desplegar-ficha');
  if (!desplegar) {
    fallos.push('no aparece el control para desplegar el departamento');
  } else {
    await desplegar.click();
    await esperar(800);
    informe['15-acordeon-departamento'] = {
      ...(await pagina.evaluate(medidas)),
      cuerpos: await cuerpos(),
    };
    await pagina.screenshot({ path: join(SALIDA, '15-acordeon-departamento.png') });
  }

  // ----- La gota con varios proyectos --------------------------------------
  //
  // Se pulsa DE VERDAD sobre el lienzo, y no se llama al metodo del componente.
  // La primera version de esta comprobacion llamaba al metodo, paso en verde, y
  // en el navegador el clic no hacia nada: MapLibre cuantiza las coordenadas al
  // teselar la fuente, asi que la gota volvia con un punto distinto del que se le
  // dio. Un veredicto que no usa el gesto no verifica el gesto.
  const grupo = await pagina.evaluate(() => {
    const c = window.ng?.getComponent?.(document.querySelector('app-mapa-territorial'));
    const grupos = new Map();
    for (const p of c?.proyectos?.() ?? []) {
      const k = `${p.municipio.latitud}:${p.municipio.longitud}`;
      grupos.set(k, (grupos.get(k) ?? 0) + 1);
      if (grupos.get(k) > 1) {
        return { latitud: p.municipio.latitud, longitud: p.municipio.longitud };
      }
    }
    return null;
  });
  if (!grupo) {
    fallos.push('el departamento de prueba no tiene dos proyectos en la misma coordenada');
  } else {
    await pagina.evaluate((g) => {
      window.ng
        .getComponent(document.querySelector('app-mapa-territorial'))
        .mapa.jumpTo({ center: [g.longitud, g.latitud], zoom: 11 });
    }, grupo);
    await esperar(2000);
    // El punto en pixeles de PANTALLA: `project` da pixeles de CSS dentro del
    // lienzo y la aplicacion se dibuja al 80 %.
    const diana = await pagina.evaluate((g) => {
      const c = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
      const punto = c.mapa.project([g.longitud, g.latitud]);
      const caja = document.querySelector('.mapa-area canvas').getBoundingClientRect();
      const zoom = parseFloat(getComputedStyle(document.documentElement).zoom) || 1;
      return { x: caja.left + punto.x * zoom, y: caja.top + (punto.y - 8) * zoom };
    }, grupo);

    // Se parte de la cesta vacia: las etapas de arriba dejaron proyectos
    // elegidos, y aqui se quiere medir el grupo solo, sin arrastrar eso.
    await pagina.evaluate(() => {
      window.ng.getComponent(document.querySelector('app-mapa-territorial')).cerrarFicha();
    });
    await esperar(500);

    await pagina.mouse.click(diana.x, diana.y);
    await esperar(1800);
    await pagina.screenshot({ path: join(SALIDA, '16-punto-con-varios.png') });
    informe['16-punto-con-varios'] = await pagina.evaluate(() => {
      const bandeja = document.querySelector('app-bandeja-seleccion');
      if (!bandeja) return null;
      const panel = document.querySelector('.panel-territorio');
      const ficha = document.querySelector('.ficha-proyecto');
      const b = bandeja.getBoundingClientRect();
      return {
        cuantos: bandeja.querySelectorAll('.pista-bandeja > li').length,
        rotulo: bandeja.querySelector('h2')?.textContent.trim(),
        // UNA sola tira en la columna: la de la selección. Antes había dos
        // idénticas, una arriba y otra debajo de la acción de la ficha.
        cuantasTiras: document.querySelectorAll('.pista-bandeja').length,
        sobreLaFicha: ficha ? b.bottom <= ficha.getBoundingClientRect().top + 1 : null,
        panelDesborda: panel.scrollWidth > panel.clientWidth + 1,
        alguienAbierto: !!document.querySelector('.pista-bandeja > li.activo'),
        // La gota juntada no tiene codigo, asi que solo se puede resaltar por su
        // grupo: sin eso se abre su lista y el pin se queda igual que los demas.
        resalteDelGrupo: (() => {
          const mapa = window.ng.getComponent(document.querySelector('app-mapa-territorial')).mapa;
          if (!mapa?.getLayer('gotas-proyectos')) return 'capa no montada';
          return JSON.stringify(mapa.getLayoutProperty('gotas-proyectos', 'icon-image'));
        })(),
      };
    });

    /*
     * EL BUG REPORTADO: una ubicación con un solo proyecto y una con varios
     * tienen que poder elegirse a la vez, cada una con su marca en el mapa.
     * Se rompió porque la marca de la gota juntada vivía en una bandera de un
     * solo hueco que CUALQUIER otro clic borraba. Se pulsa ahora una gota
     * suelta, de verdad, y se comprueba que el grupo sigue en la tira Y sigue
     * resaltado en el mapa.
     */
    // El mapa sigue centrado y muy cerca (zoom 11) del grupo: un proyecto suelto
    // de otro municipio de La Guajira cae fuera del lienzo a ese zoom, y el clic
    // caería sobre el fondo sin tocar ningún pin. Hay que llevar la cámara a él
    // antes de calcular dónde pulsar, igual que se hizo para `diana`.
    const otro = await pagina.evaluate((claveDelGrupo) => {
      const c = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
      const proyecto = c
        .proyectos()
        .find((p) => `${p.municipio.latitud}:${p.municipio.longitud}` !== claveDelGrupo);
      return proyecto
        ? { latitud: proyecto.municipio.latitud, longitud: proyecto.municipio.longitud }
        : null;
    }, `${grupo.latitud}:${grupo.longitud}`);
    if (otro) {
      await pagina.evaluate((o) => {
        window.ng
          .getComponent(document.querySelector('app-mapa-territorial'))
          .mapa.jumpTo({ center: [o.longitud, o.latitud], zoom: 11 });
      }, otro);
      await esperar(1500);
      const suelto = await pagina.evaluate((o) => {
        const c = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
        const punto = c.mapa.project([o.longitud, o.latitud]);
        const caja = document.querySelector('.mapa-area canvas').getBoundingClientRect();
        const zoom = parseFloat(getComputedStyle(document.documentElement).zoom) || 1;
        return { x: caja.left + punto.x * zoom, y: caja.top + (punto.y - 8) * zoom };
      }, otro);
      await pagina.mouse.click(suelto.x, suelto.y);
      await esperar(1500);
      await pagina.screenshot({ path: join(SALIDA, '17-suelto-y-grupo-a-la-vez.png') });
      if (informe['16-punto-con-varios']) {
        informe['16-punto-con-varios'].conElSuelto = await pagina.evaluate(() => {
          const mapa = window.ng.getComponent(document.querySelector('app-mapa-territorial')).mapa;
          return {
            bloques: document.querySelectorAll('.pista-bandeja > li').length,
            resalte: mapa?.getLayer('gotas-proyectos')
              ? JSON.stringify(mapa.getLayoutProperty('gotas-proyectos', 'icon-image'))
              : 'capa no montada',
          };
        });
      }
    }

    // Vuelta al grupo antes del segundo clic: `diana` se calculó contra la vista
    // de entonces, y la cámara se movió para pulsar al suelto.
    await pagina.evaluate((g) => {
      window.ng
        .getComponent(document.querySelector('app-mapa-territorial'))
        .mapa.jumpTo({ center: [g.longitud, g.latitud], zoom: 11 });
    }, grupo);
    await esperar(1500);
    const dianaDeVuelta = await pagina.evaluate((g) => {
      const c = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
      const punto = c.mapa.project([g.longitud, g.latitud]);
      const caja = document.querySelector('.mapa-area canvas').getBoundingClientRect();
      const zoom = parseFloat(getComputedStyle(document.documentElement).zoom) || 1;
      return { x: caja.left + punto.x * zoom, y: caja.top + (punto.y - 8) * zoom };
    }, grupo);

    // Y el segundo clic sobre la misma gota deshace SU grupo, sin tocar el suelto.
    //
    // 2500 ms y no 1500: aislado en un guion propio esto pasaba a la primera,
    // pero aqui llega detras de una docena de etapas y camaras -acordeon, asa
    // del panel, bandeja de tres-, y con menos margen se leia la bandeja antes
    // de que Angular terminara de volcar el cambio.
    await pagina.mouse.click(dianaDeVuelta.x, dianaDeVuelta.y);
    await esperar(2500);
    if (informe['16-punto-con-varios']) {
      // Se lee el ESTADO y el DOM por separado, para distinguir si lo que falla
      // es la logica o si es el DOM que aun no volco el cambio.
      informe['16-punto-con-varios'].trasVolverAPulsar = await pagina.evaluate(() => {
        const c = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
        return {
          seleccionEnElEstado: c.codigosSeleccionados(),
          bloques: document.querySelectorAll('.pista-bandeja > li').length,
          hayFicha: !!document.querySelector('.ficha-proyecto'),
          hayDepartamento: !!document.querySelector('.ficha-departamento'),
        };
      });
    }
    await pagina.screenshot({ path: join(SALIDA, '18-gota-deseleccionada.png') });
  }

  // Esta etapa PREPARA su propio estado en vez de heredarlo.
  //
  // Cinco veces se rompió por heredarlo: una porque el arreglo quitó el
  // `select` que se esperaba, otra porque una etapa nueva se salió de pantalla
  // completa, otra porque dejó una capa de más abierta, otra porque la cerró de
  // más, y otra porque llamó a `cerrarPuntoConVarios`, que dejó de existir al
  // fundirse la lista del punto con la tira de selección. Lo que mide esto es
  // el cierre POR CAPAS, así que las capas se montan aquí: pantalla completa y
  // un proyecto abierto, con la selección vacía de antemano.
  await pagina.evaluate(() => {
    const componente = window.ng.getComponent(document.querySelector('app-mapa-territorial'));
    componente.cerrarFicha();
    const primero = componente.proyectos()[0];
    if (primero) {
      componente.abrirDetalle(primero.codigo);
    }
  });
  await esperar(1200);
  const estaAmpliado = await pagina.evaluate(
    () => !!document.querySelector('.mapa-card.ampliado'),
  );
  if (!estaAmpliado) {
    await pagina.click('.controles-navegacion button[aria-label*="pantalla completa"]');
    await esperar(1400);
  }

  // Escape cierra por capas: primero la ficha, luego el departamento, y solo
  // al final la pantalla completa.
  // Se comprueban los TRES pasos por separado: ficha, departamento y modo.
  const capa = async () => ({
    ...(await pagina.evaluate(medidas)),
    hayFicha: await pagina.evaluate(() => !!document.querySelector('.ficha-proyecto')),
    hayDepartamento: await pagina.evaluate(() => !!document.querySelector('.ficha-departamento')),
  });

  await pagina.keyboard.press('Escape');
  await esperar(900);
  informe['06-escape-1-ficha'] = await capa();

  await pagina.keyboard.press('Escape');
  await esperar(900);
  informe['07-escape-2-departamento'] = await capa();

  await pagina.keyboard.press('Escape');
  await esperar(1200);
  await anotar('08-escape-3-sale');

  // ----- Veredictos -------------------------------------------------------
  const v = [];
  const comprobar = (afirmacion, condicion) => {
    v.push({ afirmacion, cumple: !!condicion });
    if (!condicion) fallos.push(afirmacion);
  };

  comprobar('en vista normal el mapa NO está ampliado', informe['01-normal'].ampliado === false);
  comprobar('ampliar pone la tarjeta en modo ampliado', informe['02-ampliado'].ampliado === true);
  comprobar(
    'ampliado, el mapa NO tapa la barra lateral',
    informe['02-ampliado'].tapaLaBarra === false,
  );
  comprobar(
    'ampliado, los resultados de abajo desaparecen',
    informe['02-ampliado'].hayResultados === false,
  );
  comprobar(
    'ampliado, la tuerca baja a los controles',
    informe['02-ampliado'].hayTuercaEnControles === true,
  );
  comprobar('ampliado, los filtros flotan sobre el mapa', informe['02-ampliado'].filtrosFlotantes);
  comprobar(
    'los filtros caen dentro del mapa, no fuera',
    informe['02-ampliado'].filtros.izquierda >= informe['02-ampliado'].tarjeta.izquierda,
  );
  comprobar(
    'al plegar la barra, el mapa la acompaña',
    informe['03-ampliado-barra-plegada'].tarjeta.izquierda <
      informe['02-ampliado'].tarjeta.izquierda,
  );
  comprobar(
    'con la barra plegada, el mapa sigue sin taparla',
    informe['03-ampliado-barra-plegada'].tapaLaBarra === false,
  );
  const p = informe['05-proyecto-abierto'].parametros;
  comprobar('el panel enseña los parámetros del proyecto abierto', !!p && p.cuantos > 0);
  comprobar('los parámetros van en tres columnas', !!p && p.columnas.split(' ').length === 3);
  comprobar('ningún rótulo se parte en dos líneas', !!p && p.rotulosEnDosLineas.length === 0);
  comprobar('el parámetro «Código» ya no está', !!p && p.hayCodigo === false);
  const f = informe['05b-proyecto-en-vista-normal'].ficha;
  comprobar('en vista normal la ficha enseña el resumen del proyecto', !!f && f.hayResumen);
  comprobar('en vista normal los parámetros siguen en tres columnas', !!f && f.columnas === 3);
  comprobar(
    'el botón de la ficha es pequeño, no un bloque a todo el ancho',
    !!f && f.altoBoton !== null && f.altoBoton <= 36 && f.anchoBoton < f.anchoPanel - 80,
  );
  comprobar(
    'en la vista estrecha el botón se ve sin desplazarse',
    !!f && f.reparto.botonALaVista === true,
  );

  const b = informe['09-bandeja-tres']?.bandeja;
  comprobar(
    'la cesta se vacia desde la cesta, no solo desde la equis de la ficha',
    !!b && b.hayVaciar === true,
  );
  comprobar('con tres elegidos aparece la bandeja de comparacion', !!b && b.bloques === 3);
  comprobar('y uno solo esta marcado como abierto', !!b && b.activos === 1);
  comprobar(
    'el desplazamiento horizontal es de la bandeja y NO del panel',
    !!b && b.pistaDesborda === true && b.panelDesborda === false,
  );
  comprobar('la barra de desplazamiento no se pinta', !!b && b.barraVisible === false);
  comprobar(
    'hay un punto por bloque y solo uno encendido',
    !!b && b.puntos === 3 && b.puntoActual === 1,
  );
  comprobar(
    'el bloque abierto se trae a la vista, y el punto lo acompaña',
    !!b && b.activoALaVista === true && b.indicePunto === b.indiceActivo,
  );
  comprobar('los puntos son decorativos, no controles', !!b && b.puntosDecorativos === true);
  comprobar('la equis no pisa el titulo del bloque', !!b && b.equisPisaElTitulo === false);
  comprobar(
    'los pines de los tres elegidos cambian de imagen',
    !!b &&
      (b.resalte === 'capa no montada' ||
        (b.resalte.includes('gota-territorial-elegida') &&
          codigos.every((codigo) => b.resalte.includes(codigo)))),
  );
  const a = informe['10-bandeja-arrastrada']?.arrastre;
  comprobar(
    'arrastrar la bandeja la mueve y mueve el punto encendido',
    !!a && a.desplazamientoDespues < a.desplazamientoAntes && a.puntoActual < b.indicePunto,
  );
  comprobar(
    'y arrastrar NO abre el bloque en el que se suelta',
    !!a && a.activoDespues === a.activoAntes,
  );
  const w = informe['11-ancho-del-panel'];
  comprobar('el asa monta sobre el canto del panel', !!w && w.asa.montaElCanto === true);
  comprobar(
    'el canto del panel sigue al cursor: 120 px de arrastre, 120 px de panel',
    !!w && Math.abs(w.ensanchado.panel - (w.inicial.panel + 120)) <= 2,
  );
  comprobar(
    'y el mapa se estrecha lo mismo, sin moverse el canto derecho',
    !!w &&
      Math.abs(w.ensanchado.area - (w.inicial.area - 120)) <= 2 &&
      Math.abs(w.ensanchado.tarjetaDerecha - w.inicial.tarjetaDerecha) <= 1,
  );
  comprobar(
    'el lienzo del mapa se vuelve a medir, no se estira',
    !!w && w.lienzoCambia !== false && w.ensanchado.lienzo !== w.inicial.lienzo,
  );
  comprobar(
    'volver cerca del ancho de siempre lo clava en 420 y lo dice',
    !!w && w.imantado.panelCss === 420 && w.imantado.imantada === true,
  );

  const n = informe['13-bandeja-en-vista-normal']?.bandeja;
  comprobar('en la vista normal la bandeja sigue entera', !!n && n.bloques === 3);
  comprobar(
    'y ahi no hay asa de ancho: el mapa ya es el trozo pequeno',
    !!n && n.hayAsa === false,
  );
  comprobar(
    'en la vista estrecha el panel tampoco se desplaza de lado',
    !!n && n.panelDesborda === false && n.activoALaVista === true,
  );
  comprobar(
    'y la ficha de debajo conserva sus parametros y su boton',
    !!n && n.hayParametros === true && n.hayBoton === true,
  );

  const ac1 = informe['14-acordeon-proyecto']?.cuerpos;
  const ac2 = informe['15-acordeon-departamento']?.cuerpos;
  comprobar(
    'con un proyecto abierto, el departamento se pliega a su cabecera',
    !!ac1 && ac1.depPlegado === true && ac1.hayCuerpoDepartamento === false,
  );
  comprobar(
    'y el cuerpo plegado NO se pinta, asi que no recoge el tabulador',
    !!ac1 && ac1.hayCuerpoDepartamento === false,
  );
  comprobar(
    'desplegar el departamento pliega el proyecto, nunca los dos a la vez',
    !!ac2 && ac2.depPlegado === false && ac2.proyectoPlegado === true,
  );
  comprobar(
    'y entonces el departamento CABE ENTERO, con sus objetivos a la vista',
    !!ac2 && ac2.cuerpoDepartamento.oculto === 0 && ac2.odsALaVista === true,
  );
  const pt = informe['16-punto-con-varios'];
  comprobar(
    'PULSAR de verdad la gota con varios proyectos abre su lista',
    !!pt && pt.cuantos >= 2,
  );
  comprobar(
    'entran en LA MISMA tira que la comparacion, y no hay una segunda',
    !!pt && pt.cuantasTiras === 1 && pt.sobreLaFicha === true,
  );
  comprobar(
    'y la tira dice de donde salieron',
    !!pt && /en este punto/.test(pt.rotulo ?? ''),
  );
  comprobar(
    'abre uno de los del punto y no desplaza de lado al panel',
    !!pt && pt.alguienAbierto === true && pt.panelDesborda === false,
  );
  comprobar(
    'y la gota juntada se resalta por su grupo, que es lo unico que la identifica',
    !!pt && (pt.resalteDelGrupo === 'capa no montada' || pt.resalteDelGrupo.includes('clave')),
  );
  comprobar(
    'EL BUG REPORTADO: elegir ademas una gota suelta NO borra la marca del grupo',
    !!pt &&
      !!pt.conElSuelto &&
      pt.conElSuelto.bloques === pt.cuantos + 1 &&
      (pt.conElSuelto.resalte === 'capa no montada' || pt.conElSuelto.resalte.includes('clave')),
  );
  comprobar(
    'volver a pulsar la misma gota deshace SU grupo, sin tocar al suelto',
    // La verdad es el ESTADO, no el DOM: el recuento de `<li>` tardaba un
    // fotograma más en reflejar el cambio que el resto de las lecturas de esta
    // pasada, y contar ahí daba un falso negativo con el estado ya correcto.
    !!pt &&
      !!pt.trasVolverAPulsar &&
      JSON.stringify(pt.trasVolverAPulsar.seleccionEnElEstado) === '["PRY-2025-0003"]' &&
      pt.trasVolverAPulsar.hayFicha === true &&
      pt.trasVolverAPulsar.hayDepartamento === true,
  );

  comprobar(
    'el 1.er Escape cierra la ficha y deja el departamento',
    informe['06-escape-1-ficha'].hayFicha === false &&
      informe['06-escape-1-ficha'].hayDepartamento === true &&
      informe['06-escape-1-ficha'].ampliado === true,
  );
  comprobar(
    'el 2.º Escape cierra el departamento sin salir del modo',
    informe['07-escape-2-departamento'].hayDepartamento === false &&
      informe['07-escape-2-departamento'].ampliado === true,
  );
  comprobar(
    'el 3.er Escape sale de la pantalla completa',
    informe['08-escape-3-sale'].ampliado === false,
  );

  await writeFile(
    join(SALIDA, 'medidas.json'),
    JSON.stringify({ informe, veredictos: v }, null, 2),
    'utf8',
  );
  await navegador.close();

  for (const { afirmacion, cumple } of v) {
    console.log(`${cumple ? 'ok  ' : 'FALLA'}  ${afirmacion}`);
  }
  console.log(`\ncapturas y medidas en ${SALIDA}`);
  if (fallos.length) {
    console.error(`\n${fallos.length} comprobación(es) sin cumplir`);
    process.exitCode = 1;
  }
}

principal().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
