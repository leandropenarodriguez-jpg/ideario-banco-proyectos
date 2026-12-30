# Decisiones y pendientes

Aquí queda lo que **ya está decidido pero todavía no se puede construir**, y lo
que se construyó a medias a sabiendas. No es una lista de tareas: es el registro
de por qué las cosas están como están, para que nadie las «arregle» sin saber.

Cómo se usa:

- Cada bloque dice **qué se decidió**, **por qué** y **qué falta**. El «por qué»
  es la parte que no se puede reconstruir leyendo el código.
- Cuando un pendiente se cierra, se marca en la tabla y se deja el bloque: sirve
  de historia. No se borra.
- Si una decisión contradice `DISENO.md` o `AGENTS.md`, se dice **en voz alta**
  aquí y se explica quién la tomó. Lo contrario es dejar una trampa.
- Lo operativo del día a día sigue en `ESTADO_DEL_PROYECTO.md` y
  `PROMPTS_PENDIENTES.md`. Este archivo es solo para decisiones que sobreviven a
  la semana en que se tomaron.

## De un vistazo

| # | Asunto | Decidido | Estado |
|---|---|---|---|
| 1 | Panel de proyectos — disposición y filtros | 11-ago-2026, filtros revisados el 12-ago | Construido; la columna de análisis sigue maquetada |
| 2 | Resumen del análisis por IA (columna derecha) | 11-ago-2026 | **Bloqueado** — falta el análisis |
| 3 | Tablero completo de análisis | 11-ago-2026 | Sin diseñar |
| 4 | Regiones del país como tabla | 11-ago-2026 | En construcción |
| 5 | Gestión de regiones (habilitar / deshabilitar) | 11-ago-2026 | Aplazado a propósito |
| 6 | Degradado de las tarjetas de indicador | 10-ago-2026 | Cerrado — se queda |
| 7 | Deudas técnicas abiertas | — | Abiertas |
| 8 | Proyectos reales en formato MGA | 12-ago-2026 | Fase 1 construida |
| 9 | Validación en dos pasos | 11-ago-2026 | Construido (frontend) |

---

## 1 · Panel de proyectos

**Qué es.** Pantalla propia y de primer nivel en `/admin/proyectos`, para
administradores y nivel superior, con su propia gestión.

> **Corregido el 12-ago, y es un cambio de alcance, no un detalle.** Este catálogo
> enseña **solo lo ya validado**: `aprobado` —pasó las dos validaciones y espera
> publicación— y `publicado` —ya accesible—. Los borradores, los envíos, lo que
> está en revisión y lo devuelto **no salen aquí**: viven en Validación, que es
> donde se trabaja sobre ellos. Mezclarlos juntaría dos oficios distintos,
> consultar un catálogo y despachar una cola.
>
> El recorte va en la petición y **no** como filtro de la pantalla: no es una
> preferencia de quien mira, es qué pantalla es esta. Por eso `estado` admite
> repetirse en la API.
>
> Las **dos validaciones —el analizador por IA y los ODS— van ambas en
> Validación**, no aquí. Pendiente y todavía sin construir: la **autorización del
> autor** para el acceso público, que es lo que decidirá qué se publica de lo
> aprobado.

**Disposición decidida** (dos tercios / un tercio):

```
┌──────────────────────────────────────────────────────────────┐
│  buscador (el de la barra superior, ya existe)               │
├──────────────────────────────────────────────────────────────┤
│  filtros en una fila: categoría · año · carga · zona         │
├────────────────────────────────────┬─────────────────────────┤
│                                    │                         │
│  catálogo de tarjetas              │  ficha vertical del     │
│  rejilla, con desplazamiento       │  proyecto elegido       │
│  propio                            │  (resumen del análisis) │
│                                    │                         │
│  ~2/3 del ancho                    │  ~1/3 del ancho         │
└────────────────────────────────────┴─────────────────────────┘
```

**El catálogo.** Todos los proyectos del sistema, en la **misma tarjeta que ya
usa el panel de control**. Esa tarjeta es ahora el patrón de todo el sistema y no
se rediseña por pantalla. Rejilla de unas cuatro columnas y tres filas visibles,
y el resto se alcanza desplazando dentro del catálogo, no moviendo la página
entera: los filtros y la ficha de la derecha tienen que seguir a la vista.

**Los filtros.** Cuatro, y no más de cinco. Añadir un filtro «porque cabe» es
justo lo que convierte una pantalla en un formulario.

> **Revisado el 12-ago-2026.** Siguen siendo cuatro, pero no los mismos y no en
> ese orden, y encima de todos va un buscador. La tabla de abajo es la de la
> decisión original; lo vigente es esto:
>
> | # | Filtro | Origen | Niveles |
> |---|---|---|---|
> | — | **Buscador** | título, código, autor, lugar, entidad, palabras clave, resumen | — |
> | 1 | **Zona** — dónde se aplica | territorio | región → departamento → municipio |
> | 2 | **Entidad** — de dónde sale | taxonomía académica | entidad → facultad → asignatura → grupo |
> | 3 | **Categoría** | taxonomía existente | uno |
> | 4 | **Periodo** | año del proyecto **y** fecha de carga, juntos | uno cada uno |
>
> Tres cambios y su motivo:
>
> - **Entra «Entidad»**, que no estaba. La taxonomía académica es el segundo eje
>   estructural de la plataforma y no había forma de filtrar por ella. Se rotula
>   «Entidad» y no «Universidad» porque el día que entre un centro de
>   investigación el rótulo ya será cierto; la tabla sigue llamándose
>   `universities` y no se renombra por una palabra.
> - **Año y fecha de carga se juntan** en «Periodo». Eran dos desplegables que
>   nadie distinguía; juntos y con los rótulos completos —«Año del proyecto» y
>   «Cargado en la plataforma»— la diferencia se lee sin explicarla.
> - **El buscador va primero y solo**, en su propio renglón. Quien ya sabe lo que
>   busca no debería tener que filtrar.
>
> El orden lo decide cuánto divide cada filtro: primero los estructurales, luego
> el temático, y al final el temporal, que afina algo que ya se tiene.
> El detalle completo está en `ESTADO_DEL_PROYECTO.md`, apartado «Catálogo de
> proyectos · buscador y filtros».

| Filtro | Origen |
|---|---|
| Categoría | taxonomía existente |
| Año de publicación | año del proyecto |
| Fecha de carga | fecha de creación |
| Zona | territorio, ver abajo |

**La zona es un filtro anidado, en acordeón y de tres niveles:**

```
Región Caribe            ← habilitada
  ├ Atlántico            ← al elegir región se despliegan sus departamentos
  │   ├ Barranquilla     ← y al elegir departamento, sus municipios
  │   └ …
  └ …
Región Andina            ← modelada y visible, deshabilitada
Región Pacífica          ← modelada y visible, deshabilitada
Región Orinoquía         ← modelada y visible, deshabilitada
Región Amazonía          ← modelada y visible, deshabilitada
Región Insular           ← modelada y visible, deshabilitada
```

Tres niveles y no dos porque es lo fiel al territorio y porque encaja con lo que
ya existe: el mapa recorta por departamento y el repositorio público filtra por
municipio. Las cinco regiones cerradas **se dibujan igual**, deshabilitadas: la
plataforma es escalable y abrir una región tiene que ser un cambio de dato, no de
código.

**Cómo está repartido** (11-ago-2026, con los roles intercambiados esa misma
noche): **Ana Karina** va con el frontend de la pantalla y **Jesús** con lo que
queda de backend. El backend del catálogo se entrega ya cerrado. El prompt de cada
frente está en `PROMPTS_PENDIENTES.md`, bloques 5 y 6.

**Lo que falta.** La pantalla en sí. Del backend está hecho el modelo territorial
y los filtros; falta enriquecer la respuesta del listado con categoría, autor,
municipio y año, que es lo que la tarjeta enseña y hoy no viene. La columna
derecha entra maquetada, ver el bloque 2.

---

## 2 · El resumen del análisis por IA

**Decidido el 11-ago-2026 por Ana Karina.** La columna derecha es un modal
vertical con **lo más importante del análisis estadístico de cada proyecto**, de
lectura rápida. Ese análisis no existe todavía: no hay motor de IA conectado ni
tabla donde guardar su resultado. Así que la columna entra **maquetada y rotulada
como en construcción**, diciendo qué irá ahí.

**Se descartó rellenarla con lo que el sistema ya tiene.** Propuse poner mientras
tanto fechas del flujo, categoría, grupo, ubicación, contribuciones ODS y
documentos. Se rechazó, y la razón está bien puesta:

> «Esos datos ya están en el resto del sistema. No es el análisis que buscamos,
> no es el análisis del proyecto en sí. Queremos ver el impacto de los
> proyectos.»

A eso se suma que `DISENO.md` prohíbe el estado inventado —contadores e insignias
que ningún dato alimenta—, de modo que cifras de ejemplo estarían fuera de sitio
por partida doble.

**Cómo se construirá.** El análisis por proyecto se guarda en el backend
siguiendo SOLID: una clase responsable del análisis, persistida por proyecto, y
el modal lee una **vista resumida de esa misma clase**. El modal no calcula nada
por su cuenta ni tiene su propia fuente de datos; si lo hiciera, el resumen y el
tablero podrían decir cosas distintas del mismo proyecto.

---

## 3 · El tablero completo

Pantalla posterior, **sin diseñar todavía**, del estilo de un tablero de Power
BI: el análisis estadístico completo generado por IA. El modal del bloque 2 es su
versión corta, no una pantalla distinta ni una fuente distinta.

Queda anotado aquí para que quede claro el orden: primero la clase de análisis en
el backend, después el tablero, y el resumen de la derecha se enchufa solo.

---

## 4 · Las regiones del país

**Decidido el 11-ago-2026: una tabla en base de datos**, no un catálogo declarado
en el backend. La razón, en palabras de Ana Karina, es que las relaciones de la
plataforma tienen que quedar bien hechas y respaldadas como cualquier otro dato:
las copias de seguridad se llevan la tabla, no el código.

- Se siembran **las seis regiones**; solo **Caribe** queda habilitada.
- El departamento pasa a colgar de una región.
- La marca de habilitada es un dato, y solo decide **qué se ofrece**; quien
  autoriza sigue siendo el backend, igual que con `nivelSuperior`.

**Consecuencia asumida.** El modelo de base de datos de los documentos iniciales
queda desactualizado a propósito. Se rehará más adelante, junto con el resto de
los esquemas, cuando toque; no ahora.

---

## 5 · Gestión de regiones

Habrá una pantalla para **gestionar** las regiones existentes —habilitarlas y
deshabilitarlas—, no para crearlas a mano. Es tema aparte y se abordará cuando
Ana Karina lo indique. No se adelanta trabajo aquí: el bloque 4 ya deja el modelo
preparado para que esa pantalla sea corta.

---

## 6 · El degradado de las tarjetas de indicador

**Cerrado el 10-ago-2026: se queda.** `DISENO.md` prohíbe los degradados y las
tarjetas de indicador del panel llevan uno. Se señaló la contradicción y la
decisión del cliente fue mantenerlo.

Queda escrito para que nadie lo retire creyendo que es un descuido. Si algún día
se revisa, se revisa con el cliente, no en una limpieza de estilos.

---

## 7 · Deudas técnicas abiertas

| Deuda | Qué pasa |
|---|---|
| Pruebas del backend sin ejecutar | La batería necesita Docker y en esta máquina el 5432 lo ocupa un PostgreSQL nativo. Se compila y se pasan las pruebas del frontend; la batería del backend queda pendiente de una máquina con Docker. |
| `mapa-territorial.ts` demasiado grande | Concentra estado del mapa, del panel y de la lista. Funciona y está cubierto por pruebas, pero pide separarse en piezas. |
| `TRAMOS_DE_CALOR` en el cliente | Los cortes del mapa de calor se calculan en el frontend. Su sitio es el servidor, que es quien conoce el conjunto completo. |
| Hover azul en `.tarjeta-interactiva` | `DISENO.md` §4 pide hover gris `--ink-50`. La clase compartida usa azul. Es anterior a este trabajo y toca a varias pantallas a la vez, así que no se cambia de paso. |
| Error 500 sin resolver | Referencia `d3d643b1-334f-4794-b250-22eb157581e8`, sin reproducir todavía. |

---

## 8 · Proyectos reales en formato MGA

Recibidos el 12-ago-2026 tres proyectos reales (Queso Costeño, Ecommerce
hortofrutícola, Cambio climático). Los tres son **MGA** —el formulario oficial del
DNP para inversión pública—, así que la estructura es fija y lo que se modele vale
para todos los que vengan.

El análisis completo, campo a campo, está en **`ANALISIS_PROYECTOS_REALES_MGA.md`**.
Lo que hay que decidir antes de tocar código:

| # | Decisión | Recomendación |
|---|---|---|
| 1 | Un proyecto ocurre en **varios municipios** (27 en Queso Costeño), no en uno | Tabla `project_locations`. Bloquea mapa, filtro de Zona y toda estadística territorial |
| 2 | Un proyecto sale de **varias entidades** (3 universidades + 8 gobernaciones) | Tabla `project_entities` con rol |
| 3 | **Presupuesto**: hoy no existe ningún campo | 4 columnas (monto, moneda, fuente, meses). El desglose se queda en el PDF |
| 4 | **Hasta dónde copiar MGA** | Solo lo que la plataforma vaya a buscar, filtrar, mapear o agregar. La evaluación financiera (VPN, TIR, flujos, depreciación) **no** entra como dato estructurado |
| 5 | Adjuntos: **Excel no se admite** y un `.xls` se etiqueta como Word | Extender el detector por directorio interno (OLE2) y por carpeta (OOXML) |
| 6 | Límite de **20 MB** por adjunto | Insuficiente para un MGA con anexos; fijar techo nuevo |
| 7 | Empaquetar el proyecto en **RAR** | RAR no se puede generar desde Java (formato propietario). **ZIP**, generado al vuelo, y sin sustituir a los archivos sueltos: se perdería la visibilidad por archivo y la extracción de texto para la IA |
| 8 | Renombrar **«Categorías»** | La sección está vacía hoy (`SeccionPendiente`), así que no rompe nada. «Control» choca con «Panel de control», que está tres renglones más arriba. Recomendado: **«Banco»** |

---

## 9 · Validación en dos pasos

**Decidido el 11-ago-2026.** Se estructuró la validación del proyecto en dos pasos secuenciales:

1. **Parámetros generales:** Evaluación de la calidad del proyecto como tal.
2. **Contribución a los ODS:** Se evalúa únicamente si el proyecto general fue aprobado.

**Por qué:**
No tiene sentido evaluar la contribución a los ODS de un proyecto que puede no pasar el filtro general. El modelo asume un flujo lineal (stepper) similar al de los repositorios institucionales (como DSpace). Si el paso 1 se rechaza, validar los ODS habría sido trabajo tirado.
El bloqueo del paso 2 y el avance lo dicta el backend, evitando dependencias en el cliente. Validar a medias es válido y queda registrado, permitiendo que la misma persona u otra retome directamente en el paso 2.

**Qué falta:**
Del lado del frontend la navegación visual y los bloqueos ya están implementados. Falta confirmar y empalmar la protección estricta (409 Conflict) en los endpoints de backend correspondientes.
