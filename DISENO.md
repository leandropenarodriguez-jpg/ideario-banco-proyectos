# Diseño de Ideario

Reglas de interfaz del proyecto. **Se leen antes de construir cualquier
pantalla y se aplican tal cual.** No son sugerencias ni un punto de partida
para reinterpretar: el sistema ya está definido y probado en pantallas reales.

---

## 0. Antes de escribir una línea de interfaz

**Invoca `frontend-design` y `ui-ux-pro-max`. Las dos, siempre.** No es
opcional, ni siquiera para una pantalla «sencilla», ni para una corrección de
un bug de interfaz. No es «una u otra según el caso»: se invocan las dos y se
toma **la mejor decisión de cada una para este proyecto**, no lo que cada una
diga por defecto. Cuando discrepen, se elige de forma explícita y se escribe
por qué.

El listón es **por encima de un frontend designer senior**, no a su altura.

Cuando el problema sea de jerarquía visual, color o legibilidad, invoca además
`perception-and-hierarchy-principles`; cuando sea de retroalimentación, errores
o prevención, `interaction-and-control-principles`.

La paleta de estados de este sistema salió precisamente de esas skills, no de
una corazonada.

#### Se invocan con la herramienta `Skill`, y no se dan por ausentes

**Están siempre disponibles.** Si un catálogo de skills no las lista, es que se
está mirando el catálogo equivocado: `frontend-design` y `ui-ux-pro-max` son
skills de *plugin* y se invocan por su nombre con la herramienta `Skill`
—`frontend-design:frontend-design`, `ui-ux-pro-max:ui-ux-pro-max`—, no aparecen
en el listado de skills de la cuenta de claude.ai.

Pasó el 14-ago-2026: se construyó el paso del punto en el mapa entero sin ellas
porque se comprobó su existencia con la herramienta que no era y se declaró que
no estaban. **Declarar una skill ausente sin haber intentado invocarla no vale.**
Si de verdad fallara al invocarla, se dice con el error exacto y se aplica este
documento a mano; lo que no se hace es saltárselas por una comprobación mal
hecha.

De `frontend-design` se toma el criterio de redacción y de restricción —«gasta
la audacia en un solo sitio», «quita un accesorio antes de salir»—, **no** su
consejo de proponer estética nueva: el sistema está congelado y la propia skill
dice que cuando el encargo fija la dirección visual, manda el encargo. De
`ui-ux-pro-max` se usa la consulta por dominio (`--domain ux`) contra su base de
reglas; **no** se corre `--design-system`, que propondría paleta y tipografía
nuevas.

### Las leyes del diseño de interfaz se aplican en toda la plataforma

**Encargo permanente del cliente (13-ago-2026).** No es un criterio para las
pantallas nuevas: es para **todas**, las hechas y las que falten. Las
heurísticas de Nielsen, la ley de Hick, la de Fitts, la visibilidad del estado
del sistema, el reconocer en vez de recordar, la prevención de errores, la
consistencia, el control del usuario, la carga cognitiva, Gestalt —proximidad,
similitud, figura-fondo, cierre—. **Todas.** No se eligen las cómodas.

Está pendiente **una pasada grande de refactor** que las repase pantalla por
pantalla. Hasta que llegue, rigen dos reglas:

1. Todo lo que se toque desde hoy sale ya conforme. No se añade deuda nueva.
2. Cuando una ley choque con algo aprobado, **se avisa antes de tocarlo** y se
   escribe aquí el cambio de criterio, como se hizo con la insignia de estado
   en §5. La orden del cliente manda sobre este documento; lo que no vale es
   cambiarlo en silencio.

Cada ley que se aplique se escribe en forma de criterio reutilizable —igual que
el resto de este documento—, para que la pasada grande no tenga que redescubrir
lo ya decidido.

### Las decisiones se escriben como criterio, no como parche

El sistema se va a rediseñar entero. Una decisión atada a los píxeles de la
versión actual —«subir este botón cuatro píxeles»— se pierde en el rediseño y
hay que volver a discutirla. Una decisión expresada como criterio —«el objetivo
táctil mínimo es 44 px y se aplica al área, nunca al icono»— **sobrevive al
rediseño y se reaplica al aspecto nuevo**.

Por eso toda corrección de diseño, todo arreglo de un bug de interfaz y todo
criterio de interacción se documenta aquí en forma reutilizable. Lo que ya está
aprobado no se rehace: se traduce.

Esto vale para **todo el que toque el frontend**, incluido el trabajo que se
haga en otro chat o en otra máquina.

## 1. Qué significa «que no parezca hecho por una IA»

Es el requisito que más ha costado y el que más se revisa. No se cumple
añadiendo adornos: se cumple **quitando** los tics del código generado sin
criterio.

La referencia **es el sistema tal como está construido hoy** — la pantalla de
acceso, el panel del administrador y la taxonomía. Ábrelas antes de diseñar
nada nuevo. Cualquier pantalla nueva debe parecer hecha por la misma mano.

Señales que delatan una interfaz genérica, y que aquí están prohibidas:

- Barra o filete de color a la izquierda del elemento seleccionado.
- Rellenos grandes de color, tarjetas saturadas, gradientes.
- Píldoras y radios grandes; versalitas en cada rótulo.
- Iconos de tres librerías distintas conviviendo.
- Estado inventado: contadores, puntos de «hay novedades» o insignias que
  ningún dato alimenta.
- Emojis como iconografía.

## 2. Fundamentos

Los tokens viven en `frontend/src/styles/_tokens.scss`. **Usa las variables,
nunca valores literales.**

**Tipografía.** Hanken Grotesk para toda la interfaz (400/500/600/700), incluidos
códigos, cifras y fechas. La jerarquía de los datos se resuelve con tamaño,
peso, fondo tenue y números tabulares, no con una familia monoespaciada. Escala
12/13/14/16/18/24 px; cifra protagonista 26 px peso 600.

**Superficie.** Papel `#fff` sobre fondo `#f6f8fb`. Borde fino
`1px #e4e9f1` y sombra ambiental en dos capas: una corta que dibuja el canto y
una larga y difusa que separa del fondo.

**Radios: 4 microetiquetas · 6 controles · 10 tarjetas · 14 modales.** Crecen
con la superficie y no de forma uniforme, y esto no es un detalle: subirlos
todos por igual convierte en píldora cualquier elemento pequeño —8 px sobre una
etiqueta de 20 px de alto ya es un estadio—, que es exactamente el tic que el
cliente rechazó. Los controles no se tocan; lo que se ablanda es la superficie
grande, que es donde se lee como moderno en vez de como redondeado. Nada por
encima de 14, y nunca `border-radius` a la mitad de la altura salvo en círculos
de verdad (avatares, puntos de estado).

**Color.** Azul de marca `--azul-600` `#1063f0`. Tinta azulada para texto y
neutros. La regla que gobierna todo: **poca masa de color**. Mismos matices,
pero en superficies finas y elementos delineados.

**Excepción acordada el 29-jul: el chip de icono de un indicador va relleno**,
con el nivel `-100` de su matiz —el más claro de la rampa— y el icono en `-700`.
Se intentó primero delineado, oscureciendo el trazo hasta que se leyera, y a 1 px
sobre una caja de 36 seguía siendo indistinguible: un borde fino no puede
sostener un elemento que tiene al lado una cifra de 26 px. El `-100` no es masa
de color, es un velo, y el contraste dentro del chip es alto. **Solo aplica al
chip del indicador**; el resto de chips e insignias del sistema siguen
delineados.

**Espaciado** 4/8. Sidebar 256 px, cabecera 64 px, contenido máx. 1280 px.
Transiciones 120/200 ms.

**Escala: natural en la cara pública, al 80 % con sesión (`--zoom-app`).** El
sistema se compone en su tamaño natural —la escala 12/13/14/16/18/24, los radios,
el espaciado 4/8— y se reduce **una sola vez, en la raíz**. No se rebaja token
por token: así la proporción entre texto, control y espacio es exactamente la
diseñada, y cambiar la escala es cambiar un número, no revisar cien valores.

**La reducción es del puesto de trabajo, no de la portada.** Con sesión hay
muchas filas, muchas cifras y un usuario que pasa horas ahí: la densidad se paga
sola. Sin sesión —acceso, portada, y cualquier pantalla anónima— manda la primera
impresión, y esa tipografía está compuesta para leerse de lejos; encogerla un
20 % la deja pequeña justo donde no puede estarlo. Por eso `--zoom-app` vale **1**
por defecto y **0.8** solo bajo `:root[data-escala='compacta']`.

**Quien enciende la marca es `Shell`**, el armazón del área autenticada, al
montarse; y la retira al destruirse. Ninguna pantalla lo hace por su cuenta y no
hay lista de rutas que mantener: la frontera es el propio componente que ya
significa «hay sesión», así que una pantalla pública nueva nace a tamaño natural
sin que nadie se acuerde de nada.

Se usa `zoom` y no `transform: scale()` **porque `zoom` reflowa**: el contenido
se reparte en el ancho que gana en vez de quedar encogido con bandas muertas
alrededor. A cambio hay una trampa que se paga una vez y se documenta aquí:
**`vh` y `vw` se resuelven contra la ventana real y solo después se les aplica
el zoom**, así que un `100vh` a secas ocupa el 80 % de la pantalla y deja una
franja muerta abajo —fue exactamente lo que se vio en el sidebar del panel—.

La regla que lo resuelve, y que hay que aplicar en toda pantalla nueva:

- Cuando la unidad de viewport **mide la ventana** —alto del sidebar, ancho
  máximo de un modal, hueco que le queda a una tabla— se usan
  `var(--alto-ventana)` y `var(--ancho-ventana)`, que ya dividen por el zoom.
  Y `var(--alto-ventana-dinamico)` donde hoy se escribiría `dvh`: una vista que
  se acota a la pantalla y se desplaza por dentro. **No queda ni una `vh`, `vw`
  o `dvh` suelta en el frontend**; si aparece una nueva, es un descuido.
- Cuando `vw` es una **escala fluida** dentro de un `clamp()` tipográfico se
  deja tal cual: ahí encoger con el resto es justamente lo que se busca.
- Las consultas de medio (`@media`) evalúan la ventana real, no la escalada. No
  se tocan: a un mismo tamaño de ventana la pantalla elige la misma rama que
  antes y solo gana sitio dentro de ella.

**Lo que se mide contra un dedo no escala con la página.** `--area-tactil` son
44 px porque es lo que mide una yema, y una yema no se encoge con el zoom. Por
eso es **la excepción de la escala global**: el token se divide por `--zoom-app`
—`calc(44px / var(--zoom-app))`, 55 px de página que en pantalla miden los 44 de
siempre— en vez de encogerse a 35 px reales con el resto. Comprobado midiendo en
`/acceso`: los controles dan 44 px reales.

Es el criterio, no el número: **lo que se mide contra el diseño escala; lo que se
mide contra una persona, no.** Si algún día entra un mínimo de tamaño de letra
por lectura, se compensa igual y en el token.

## 3. Paleta de datos

Para barras, puntos y segmentos **nunca** se usan los semánticos de interfaz.
Se usan los tokens `--dato-*`, que son solo **cuatro matices** en dos familias:

| Familia | Tokens                                 | Significado             |
| ------- | -------------------------------------- | ----------------------- |
| Neutro  | `--dato-inactivo`, `--dato-cerrado`    | fuera del flujo         |
| Frío    | `--dato-flujo-1/2`, `--dato-exito-1/2` | el proyecto avanza      |
| Cálido  | `--dato-atencion`, `--dato-falla`      | requiere acción o falló |

Regla legible sin leyenda: **frío = fluye · cálido = acción o fallo · gris =
fuera de juego**. Los estados son _ordinales_, no categorías sueltas: por eso
no se reparten por el círculo cromático. Repartirlos es exactamente lo que
produce la «paleta arcoíris» de librería.

Las categorías usan una rampa monocroma azul (`--dato-cat-1..6`) ordenada por
volumen, para que ninguna categoría se confunda con un estado.

**Los tokens `--dato-*` no se usan nunca como color de texto.** Están calculados
para leerse como _masa_ —un punto, un segmento de barra, un borde— y sobre papel
no llegan al contraste que exige un texto: `--dato-atencion` da ~2:1, muy por
debajo del 4,5:1 de la AA. Cuando una cifra o una etiqueta tiene que decir lo
mismo que la marca de color, se escribe con el semántico oscuro que le
corresponde —`--ambar-700`, `--rojo-700`, `--verde-700`— y el token de dato se
queda en el punto o en el filete. Comprobado el 29-jul: en todo el frontend solo
aparecen como `border-color`, y así debe seguir.

## 4. Selección y hover

**Aplica a toda fila, tarjeta o elemento seleccionable del sistema.**

- **Hover:** fondo `--ink-50`. Gris, sutil.
- **Selección:** fondo `--azul-100` **plano**. Sin borde, sin sombra, **sin
  barra lateral**.
- **Navegación de superficie completa:** cuando toda la tarjeta o fila abre el
  destino, no lleva flecha terminal ni el texto «Abrir». El cursor, el foco y
  el hover ya comunican la interacción. Los botones tampoco llevan una flecha
  decorativa junto a su etiqueta: su forma ya comunica la acción. Las flechas
  se reservan para enlaces textuales independientes, retroceso, expansión o
  navegación jerárquica, donde sí expresan dirección o profundidad.

Gris para apuntar y azul para seleccionar **a propósito**: si ambos fueran
azules, el usuario no distinguiría «estoy señalando esto» de «esto está
elegido».

### Navegación jerárquica en columnas

Cuando hay columnas encadenadas, un solo estado de selección no basta: cuatro
columnas encendidas por igual no dicen dónde está parado el usuario. Se usan
**dos grados**, y la diferencia lleva información:

- **Ruta** (niveles ya recorridos): fondo `--ink-100`, texto normal.
- **Actual** (donde trabaja): fondo `--azul-100`, nombre en `--azul-800`.

## 4.b Filtros de una pantalla de catálogo

**Aplica a cualquier pantalla que enseñe una colección filtrable.** El componente
compartido es `shared/ui/filtro-desplegable` para la ficha y el panel, y
`shared/ui/arbol-de-filtro` para el contenido cuando hay jerarquía. No se
construyen filtros nuevos a mano.

**El orden lo decide cuánto divide cada filtro, no el gusto.** Primero el
buscador, en su propio renglón: quien ya sabe lo que busca no debería tener que
filtrar. Después los recortes estructurales —los que parten el catálogo en
bloques, como el territorio o la entidad—, luego los temáticos, y al final los
temporales, que afinan un resultado que ya se tiene.

**Nada de `<select>` nativo cuando el contenido no es una lista plana de textos.**
Su apariencia la pone el sistema operativo y no admite jerarquía, ni buscador
interno, ni explicar por qué una opción está apagada.

**Solo un panel abierto a la vez.** El estado de apertura lo guarda la pantalla,
no cada ficha: es la única forma de garantizarlo. El panel **flota** sobre el
contenido y no lo empuja; si empujara, abrir un filtro movería la colección
entera y se perdería de vista justo lo que se está filtrando. Cierra con Escape y
con un clic fuera. El último de la fila crece hacia dentro (`lado="fin"`).

**La ficha lleva rótulo y valor en dos renglones**, no separados por dos puntos.
Así el ancho no depende de lo largo que sea el valor elegido y la fila no se
recompone cada vez que se cambia un filtro. Como el nombre accesible saldría
pegado, se dicta con `aria-label` en forma de frase: «Zona: Región Caribe».

**Una ficha con valor se tiñe muy poco** (`--azul-50`, borde `--azul-300`). Es un
estado que puede estar puesto en los cuatro filtros a la vez, y cuatro bloques de
color saturado en fila pesarían más que la colección que están filtrando.

**En una jerarquía se puede elegir cualquier nivel**, no solo la hoja: «todo el
Magdalena» es una pregunta tan legítima como «Santa Marta». Elegir un nivel lo
abre —es un gesto, no dos— y quitar el recorte tiene su propia fila arriba,
separada por un filete, porque no es un nivel más.

**El buscador dentro del panel aparece solo cuando la jerarquía lo merece.** Con
seis opciones es ruido; con doscientas hace falta. Al escribir, el árbol se
aplana y cada resultado enseña de quién cuelga en un segundo renglón: dos
elementos homónimos de ramas distintas son, si no, el mismo renglón repetido.

**Todos los filtros se suman.** Ninguno sustituye a otro y el buscador tampoco:
recorta como los demás y además ordena por relevancia.

## 5. Listas

- **Sin filetes entre filas.** Se probaron y se descartaron: convierten un
  navegador en una tabla y compiten con el bloque de selección. La separación
  la hacen el ritmo y el relleno.
- Filas densas (~9 px de relleno vertical), sin radio ni borde propio; el
  relleno de color ocupa el ancho completo.
- Un filete solo se justifica cuando el contenido **es** tabular: cabecera,
  columnas alineadas, datos comparables.

### Un contenedor con desplazamiento necesita sitio para el relieve

**Aplica a cualquier lista o rejilla que se desplace por dentro.** Un contenedor
con `overflow` recorta en su **borde de relleno**, no en el de su contenido. Una
tarjeta que al pasar el cursor se levanta 2 px, proyecta `--shadow-2` y saca un
anillo de foco 4 px por fuera necesita ese sitio: sin él, la primera fila pierde
su canto contra el borde de arriba y **parece cortada**, que es exactamente lo
que el cliente reportó el 18-ago en el catálogo de proyectos.

El aire vertical del lienzo (`--sp-2`) **no es separación estética: es el sitio
del relieve**, y se dimensiona por lo que sobresale —el levantamiento, la sombra
y el anillo de foco—, nunca a ojo. Vale también para el foco: un anillo recortado
deja a quien navega con teclado sin saber dónde está.

Lo que **no** se arregla con relleno es el corte de la última fila visible: eso es
el desplazamiento haciendo su trabajo. Si esa fila se corta **muy por encima del
final de la ventana**, el fallo no es del recorte sino del alto del contenedor
—casi siempre una unidad de viewport sin dividir por la escala (§2)—.

**Pero el corte no puede ser a cuchillo.** Una fila seccionada en seco parece un
fallo de maquetación; desvanecida, se lee como una lista que sigue. **Esconderla
del todo sería peor**: el catálogo aparentaría terminar en la fila de arriba
cuando quedan proyectos debajo, y el usuario no tendría motivo para desplazarse.
Se hace con `mask-image` y una sola transición a transparente en el canto de
abajo; no es un adorno de color, es la única señal de que hay más.

Dos condiciones para que el desvanecido sea honesto:

- **Mide lo mismo que el relleno inferior del contenido.** Así, al llegar al
  final del recorrido, cae entero sobre ese hueco y no apaga ni un píxel de la
  última tarjeta. Si los dos valores se separan, el final de la lista se ve
  atenuado sin motivo, que es mentir en la otra dirección.
- **Se apaga donde no hay desplazamiento.** En la vista apilada, donde el lienzo
  devuelve el desplazamiento a la página, el desvanecido se retira: ahí la lista
  termina de verdad y difuminar su final sería inventar una continuación.

### La estampa de la izquierda: un solo hueco para todas las listas

Cuando una fila de proyecto lleva una marca visual a la izquierda, es
`MiniaturaProyecto` —`shared/ui/miniatura-proyecto`— y **ninguna pantalla se
dibuja la suya**. Enseña la imagen del proyecto cuando el servidor la manda y un
hueco neutro con el icono del sistema cuando no la hay. Es el mismo error que
costó el punto invisible de la insignia: dos listas que resuelven lo mismo por su
cuenta divergen, y la que se olvide se queda sin la imagen el día que exista.

**El hueco es gris, no un color de la categoría.** Aquí un recuadro con matiz
significa **estado** (§5), y una categoría teñida al lado de una insignia se
leería como un estado más. Las categorías ya tienen su rampa monocroma y vive en
los datos —barras, segmentos—, no en las filas (§3). Superficie `--ink-50`, canto
`--ink-200`, glifo `--ink-400` a poco menos de la mitad de la caja, radio
`--radius-1`: es un hueco, no una tarjeta pequeña.

**Sin imagen, la estampa no habla.** Va `aria-hidden`: no dice nada que el título
no diga ya, y anunciarla obligaría a oír «imagen de proyecto» en cada fila. Con
imagen, el texto alternativo es la descripción de quien la subió, nunca una
redacción de la pantalla.

**Una estampa sustituye a la anterior, no se suma.** En la bandeja de validación
del panel el hueco de la izquierda lo ocupaba el avatar del autor; ahora lo ocupa
el proyecto, y el autor sigue escrito en la línea de debajo. Dos marcas seguidas
en una fila de 62 px no jerarquizan: compiten.

### Estados de proyecto

`EstadoBadge` es **el único sitio donde se pinta un estado**. Ninguna pantalla se
dibuja el suyo. La que lo hizo acabó con un punto invisible: la clase estaba en
el HTML de la tarjeta compartida y su color vivía en el SCSS del panel, así que
en el catálogo el punto existía y no se veía. Cuando aparece en historiales o
listas no se añade otra viñeta delante; el punto del propio estado ya cumple esa
función.

Se presenta como un **recuadro con relleno, canto de un píxel y tinta**, con el
punto ordinal dentro y el rótulo **siempre escrito**.

> **Cambio de criterio (13-ago-2026).** Antes esta regla decía justo lo
> contrario: punto y texto sueltos, «sin borde, fondo, radio ni relleno de
> contenedor». Se cambia **por orden expresa del cliente**, con motivo: en una
> rejilla de tarjetas el estado pesaba exactamente lo mismo que la fecha y la
> categoría —doce píxeles, seiscientos de grosor— y es el dato por el que se
> decide qué hacer con un proyecto. El recuadro le da sitio propio sin subirle
> tamaño ni peso.

No es una píldora: el radio es `--radius-1` (6 px) sobre 24 px de alto. Los
extremos redondeados siguen prohibidos (§1), y el relleno es un tinte, no una
mancha: la masa de color no sube.

**La escala no reparte colores por el círculo cromático.** Los estados son
ordinales —una secuencia, no categorías sueltas—, así que salen de la rampa de
`_tokens.scss`: frío = el proyecto avanza, cálido = requiere acción o falló,
neutro = fuera del flujo. Dos estados de la misma familia comparten matiz y se
separan por profundidad; el punto lleva el tono ordinal exacto y es lo que
distingue los dos pasos de cada pareja.

| Estado | Familia | Relleno | Canto | Tinta | AA |
| --- | --- | --- | --- | --- | --- |
| Borrador | en tus manos | `--ambar-100` | 32 % de `--ambar-600` | `--ambar-700` | 4,99:1 |
| Enviado | frío 1 | `--azul-50` | `--azul-200` | `--azul-700` | 6,43:1 |
| En revisión | frío 2 | `--azul-100` | `--azul-300` | `--azul-800` | 7,54:1 |
| Devuelto | en tus manos | `--violeta-100` | 32 % de `--violeta-600` | `--violeta-700` | 6,38:1 |
| Aprobado | éxito 1 | `--verde-100` | 28 % de `--verde-600` | `--verde-700` | 5,21:1 |
| Publicado | éxito 2 | 13 % de `--teal-600` | 50 % de `--teal-600` | `--teal-700` | 4,97:1 |
| Rechazado | cerrado | `--rojo-100` | 30 % de `--rojo-600` | `--rojo-700` | 5,87:1 |
| Archivado | cerrado | `--ink-50` | `--ink-200` | `--ink-500` | 5,10:1 |

> **Segundo cambio de criterio (13-ago-2026), también por orden del cliente.**
> Borrador pasa de neutro a **ámbar** y Devuelto de ámbar a **violeta**. El
> motivo aguanta: la escala se había pensado desde la cola del administrador,
> donde un borrador no es asunto de nadie todavía; vista desde quien escribe, es
> justo lo que espera acción suya, igual que un devuelto. Ámbar y violeta son
> ahora «está en tus manos». Violeta ya estaba en los tokens y lo tenía sin usar
> la escala, así que **no entra ningún color nuevo**.
>
> **Dentro de la insignia, el punto va del matiz de su relleno.** Su trabajo ahí
> es separar los dos pasos de una familia —enviado de en revisión, aprobado de
> publicado—; borrador y devuelto se han quedado solos en la suya, así que un
> punto de otro color no distingue nada y sí contradice al relleno. Se probó con
> el punto en el ámbar de la rampa y **en pantalla parecía un fallo**. La rampa
> `--dato-*` sigue mandando donde el punto es lo único que hay —la barra de
> estados del panel, el mapa—, que es donde la lectura ordinal importa.

Los porcentajes son `color-mix(in srgb, <tono> N%, var(--paper))`: el sistema no
tiene un paso `-200`/`-300` para esos matices y **no se inventan colores
nuevos** — se derivan del mismo `-600` que generó su tinte.

### Donde no se pinta estado: la bandeja de borradores

**En `/autor/panel` con la bandeja de Borradores puesta, la insignia no
aparece.** No es que se oculte: es que ahí no hay estado que decir. Todas las
fichas son borradores, así que la insignia repetía el rótulo de la pantalla en
cada tarjeta y no distinguía ninguna de ninguna; y sugería una cola y una espera
que no existen, porque un borrador no ha salido de las manos de su autor.

En su sitio va lo único que separa un borrador de otro, que es con lo que se
decide cuál se retoma:

| Sitio de la tarjeta | En Mis proyectos | En Borradores |
| --- | --- | --- |
| Arriba a la derecha | `Recibido 3 ago 2026` | `Guardado hace 2 h` |
| Pie | insignia de estado | `Paso 3 de 5` |

**Recuadro de contorno, no relleno.** Misma geometría que la insignia —mismo
alto, mismo `--radius-1`, misma esquina— para que conmutar de bandeja no mueva
nada; sin masa de color. La forma es deliberada: en este sistema un recuadro
**relleno** significa estado del proyecto, y rellenar este en gris lo dejaría a
un paso de leerse como «Archivado», que es justo el estado que un borrador no
tiene. Contorno = posición; relleno = estado.

Medido en pantalla sobre los tokens y la fuente reales: tinta `--ink-700` sobre
`--paper`, **9,90:1**; y el recuadro mide **24,2 px de alto, exactamente lo mismo
que la insignia**, así que la rejilla no se mueve al cambiar de bandeja.

**Es un número, no una barra.** El paso dice **dónde se quedó el autor**, no
cuánto lleva relleno: nadie ha medido la ficha. Una barra al 80 % sobre un
borrador vacío sería estado inventado, y §0 lo prohíbe. Por lo mismo no se
rellenan las marcas anteriores: eso volvería a leerse como progreso.

El número y el total **los manda el servidor** (`paso.numero`, `paso.total`). La
pantalla no los cuenta: si los contara, el día que el formulario gane un paso la
bandeja diría «Paso 6 de 5» sin que nada fallara.

Tres criterios que sobreviven al rediseño:

- **El color nunca va solo.** El rótulo se escribe siempre. Quien no distinga
  el verde del ámbar, o mire la pantalla en gris, lee el estado igual.
- **Toda pareja tinta/relleno pasa AA a 12 px** (4,5:1). Es condición para
  entrar en la escala, no una comprobación posterior.
- **La misma insignia sirve a las dos audiencias.** El componente es único, así
  que un cambio pensado para el autor cambia también lo que ve el
  administrador. Es aceptable porque el estado significa lo mismo para los dos;
  el día que no lo signifique, la respuesta es un segundo componente, no un
  color condicionado a quién mira.
- **Publicado es el único que se sale del tinte del sistema.** Es el final del
  camino y el único con exposición pública (RN-006), y `--verde-100` y
  `--teal-100` se diferencian en dos unidades: las dos insignias que más
  aparecen juntas en el catálogo salían del mismo color. Comprobado en
  pantalla, no deducido.

## 6. Mayúsculas y códigos

- **Nada de `text-transform: uppercase`** en rótulos ni encabezados. La
  mayúscula sostenida hace que la pantalla grite; el peso y el color ya
  jerarquizan.
- Los nombres propios en capitalización normal.
- **Los códigos académicos conservan su mayúscula** —`UNIMAGDALENA`,
  `ING-401`— porque son claves literales y en minúscula serían otra cosa. Salen
  de la prosa y se presentan como etiqueta con fondo tenue.
- **El identificador técnico de proyecto `PRY-AAAA-NNNN` no se muestra.** Las
  rutas y contratos internos lo conservan, pero la interfaz presenta solamente
  el año con la tipografía de datos vigente y números tabulares. La extracción
  vive en una abstracción compartida; ninguna pantalla interpreta el código por
  su cuenta.
- El año no flota delante del título ni se mezcla con el estado. Cuando la
  autoría está presente se compone siempre como **«Autor — año»** mediante
  `ProyectoAutoria`; en una cabecera de proyecto la línea superior queda
  reservada exclusivamente para `EstadoBadge`. Si una vista no dispone del
  autor, no inventa una firma ni muestra un año suelto. Las fechas de eventos
  —recibido, publicado, decidido— conservan su fecha completa porque no son la
  identidad del proyecto.
- El texto acompañante va en palabras completas y **concordadas**:
  «3 facultades · 1 proyecto», nunca «3 fac. · 1 proy.» ni «1 grupos».

## 7. Iconos

El sistema usa un **componente propio `Icono`** con trazos SVG en línea, grosor
1.7 y terminales redondeados. Su peso óptico toma como referencia la claridad
de Fluent/OneDrive sin reproducir sus recursos. **No** hay librería de iconos
instalada y no se instala ninguna sin acordarlo: mezclar familias se nota de
inmediato. Si falta un icono, se añade su trazo al componente.

## 8. Estados de carga, vacío y error

Los tres están resueltos en el panel del administrador. **Replícalos, no
inventes otros.**

- **Cargando:** esqueleto con la estructura real de la pantalla, no un girador
  centrado.
- **Vacío:** explica qué falta y ofrece la acción que lo resuelve. Nunca «no
  hay datos» a secas.
- **Error:** dice qué pasó en español comprensible y ofrece reintentar. Nunca
  un código HTTP ni una traza.

Componentes reutilizables en `shared/ui`: `Icono`, `Skeleton`, `EstadoVacio`,
`EstadoError`, `Avatar`, `EstadoBadge`, `KpiCard`. Úsalos antes de duplicar.

Los avisos operativos breves —falló una descarga, una dependencia está
demorando, una acción terminó— componen siempre la clase global
`.aviso-sistema` y una sola variante semántica: `--informacion`, `--atencion`,
`--error` o `--exito`. La pantalla decide dónde vive el aviso; la clase global
decide su forma, contraste y acción. Esto no incluye validaciones de campo,
diálogos de confirmación, estados completos de carga/vacío/error ni las
notificaciones personales de la campana, que tienen ciclos de vida distintos.

### El botón de un diálogo se ve pequeño y se pulsa entero

Un pie de diálogo no es una barra de acciones de pantalla. En un diálogo de
456 px, dos botones de 44 px de alto pesan más que lo que se está contando: la
decisión parece más grave de lo que es, y el pie tira del ojo antes que el
texto. Por eso existe **`.btn-dialogo`**: el recuadro baja a **34 px** y la
letra a 13, que es la proporción que le corresponde a un pie.

**Lo que se encoge es lo que se ve, no lo que se acierta.** La zona que recibe
el toque la devuelve un pseudoelemento de `--area-tactil` centrado sobre el
botón, que no ocupa sitio en la maqueta. Crece **solo en vertical**: los botones
de un pie van uno al lado del otro, y crecer a lo ancho solaparía dos zonas de
toque, que es exactamente el error que el tamaño mínimo pretende evitar.

Se calcula centrando una franja de la altura táctil, no restando el alto del
botón: ese alto real trae decimales del interlineado, y la resta dejaba la zona
descentrada —cuatro píxeles por arriba y uno por abajo, medido en pantalla—.

Vale igual para la equis de cerrar de una cabecera de diálogo: recuadro de
30 px, cuadro táctil completo por debajo.

Es el criterio, no el número: **un control puede verse tan pequeño como pida la
composición, siempre que la zona que recibe el dedo siga midiendo lo que mide un
dedo.** Lo que no se puede es encogerlo de verdad.

### Una lista dentro de un diálogo se separa con canto y aire, no con filetes

Las [listas](#5-listas) de una pantalla van sin filetes entre filas porque el
espacio y el hover bastan. Dentro de un diálogo no basta: el ancho es corto, los
títulos ocupan dos líneas y dos de ellos seguidos se leen como **un solo bloque
de texto** en el que no se ve dónde acaba uno.

Ahí cada elemento va en su propia tarjeta: canto de un píxel, radio
`--radius-2` —el de superficie, porque lo que se separa son objetos, no
controles— y `--sp-2` de aire entre una y otra. Pegadas vuelven a leerse como
una tabla; el aire es la mitad del trabajo.

Y si la fila lleva a otro sitio, **lo dice una flecha**, no solo el fondo al
pasar por encima: en una pantalla táctil ese fondo no aparece nunca.

## 9. Acciones destructivas o difíciles de deshacer

- Confirmación explícita que diga **qué va a pasar** y **cuánto alcanza**
  («se desactivarán 12 asignaturas y 4 grupos»).
- Lo que puede sorprender va destacado, no escondido.
- **Nunca se ofrece «eliminar»**: en este sistema no existe el borrado físico.
  Se desactiva o se archiva.
- **Y desactivar no puede *parecerse* a eliminar.** Si al apagar un elemento la
  fila desaparece de la lista, la pantalla afirma lo contrario de lo que dice el
  aviso, y quien lo hizo cree que ha borrado algo. **Una acción que cambia el
  estado de un elemento no lo saca de la vista donde se ejecutó**: se queda en
  su sitio, marcado con su estado nuevo y con la acción inversa a un clic. Si la
  vista tenía un filtro que lo escondería, el filtro se abre solo —lo que el
  usuario apaga a propósito no se le esconde—. Vale para catálogos, taxonomía,
  cuentas y cualquier lista con activos e inactivos.
- **El aviso nombra el elemento y su estado nuevo**, no la operación interna:
  «"Cultura y patrimonio" quedó inactiva. Sigue en esta lista y puedes volver a
  activarla cuando quieras», nunca «Desactivar categoría: cambio guardado
  correctamente». Y la confirmación dice lo mismo **antes** de pulsar: el miedo
  no es perder la clasificación, es no saber si se puede volver atrás.
- Una acción irreversible para el usuario (enviar un proyecto) debe advertir
  qué implica antes de ejecutarse.

### Consulta y validación son oficios distintos

Una ficha abierta desde un catálogo de consulta muestra el proyecto y sus
antecedentes, pero no las ayudas ni controles con los que se toma una decisión.
La alineación ODS, el análisis por IA y las decisiones pertenecen al recorrido
de Validación.

Cuando decidir exige leer la ficha completa y contrastarla con dos capas de
apoyo —ODS e IA— se usa una **página completa**, no un modal. La fila de la cola
lleva directamente a esa página; no se interpone una vista resumida que obligue
a abrir el mismo proyecto dos veces.

Un componente público incrustado en un área autenticada conserva el contexto de
navegación. Puede reutilizar la misma información y presentación, pero sus
enlaces abren una ruta del área autenticada y «Volver» regresa a la pantalla que
lo contiene. Nunca expulsa al usuario al recorrido anónimo como efecto lateral
de consultar una ficha.

### El mapa enseña datos, no paisaje

**Se retiró el relieve 3D (18-ago-2026).** Una capa del mapa tiene que responder
a la pregunta del mapa —cuántos proyectos hay y dónde—, y el sombreado del
terreno no responde a ninguna: ningún filtro, leyenda ni conteo se refiere a la
altura del suelo. A cambio costaba un servicio de terceros con su propia espera y
sus dos mensajes de fallo, y ocupaba **uno de los tres modos excluyentes**, al
lado de dos que sí pintan datos.

El criterio que queda, y que vale para la capa siguiente que se proponga: **una
capa del mapa se gana el sitio si un filtro la mueve o una leyenda la explica.**
Si al ponerla y quitarla las cifras son las mismas, es paisaje. Y una capa que
depende de un proveedor ajeno se paga además en esperas y en estados de error que
el usuario tiene que entender.

### Mapas con dos escalas de lectura

Cuando una vista territorial cambia de agregado regional a elementos puntuales,
las dos representaciones comparten **un único corte de zoom**. La capa agregada
termina exactamente donde empieza la detallada: nunca hay un tramo con ambas
encendidas —se tapan— ni con ninguna —parece que se perdieron los datos—.

En el mapa territorial, el zoom inicial muestra un pin por departamento y las
ubicaciones municipales toman el relevo al acercarse. Las dos escalas reutilizan
el mismo pin sólido, con círculo central claro y conteo dentro; no reaparecen
puntos ni círculos al cambiar de escala. El pin se ancla por la punta, porque la
punta declara la coordenada; centrarlo desplazaría visualmente el dato fuera del
territorio que cuenta. Los pines persisten sobre calor, relieve y lectura
departamental, y sus conteos se recalculan con los filtros. Una ubicación sin
proyectos no pinta un cero: la ausencia del pin ya expresa que no hay dato.

#### El mapa es el territorio, no los proyectos

**Un mapa sin datos sigue siendo un mapa.** La cartografía, los controles y la
leyenda no dependen de que haya proyectos: lo que queda vacío es la **capa de
gotas**, y eso se dice **dentro** del mapa, nunca sustituyéndolo por un estado
vacío. Quitar el mapa entero borra también el territorio, que sí existe, y deja
al usuario sin saber siquiera qué zona estaba mirando.

Y el vacío tiene **dos redacciones distintas**, porque son dos situaciones
distintas: con filtros puestos, «ningún proyecto con estos filtros» y la acción
de quitarlos; **sin filtros**, que el banco todavía no tiene proyectos ubicables
y cómo llegan a tenerlos. Ofrecer «Quitar filtros» a quien no ha puesto ninguno
lo manda a buscar una causa que no existe.

Es la regla general del §8 aplicada aquí: un vacío explica **qué falta** y ofrece
**la acción que lo resuelve**; si no hay ninguna acción que lo resuelva, no se
inventa una.

#### La cifra de una gota no cambia al acercarse

**Regla: lo que suman las gotas es el mismo número en todas las escalas.**
Acercarse reparte esa suma entre más gotas; no la aumenta. Si al hacer zoom
aparecen más proyectos de los que había, el mapa está mintiendo aunque cada
cifra suelta sea correcta.

Para que se cumpla, **las tres escalas cuentan presencias** —pares
proyecto-municipio— y no proyectos distintos. Un proyecto aplicado en cuatro
municipios del Cesar son cuatro presencias y sale en los cuatro sitios, porque
en los cuatro se hace. Cada presencia cae en exactamente un municipio, un
hexágono y un departamento, así que la partición es limpia a cualquier
resolución.

> **De dónde sale la regla (15-ago-2026).** Cada escala hacía su propio
> `COUNT(DISTINCT proyecto.id)`. El Cesar decía **10** alejado y sus municipios
> sumaban **16** al acercar; medido en el mapa público, la banda de hexágonos
> sumaba **16** y la municipal **33**. Ninguna cifra estaba mal: eran magnitudes
> distintas pintadas con la misma gota. Comprobado después del cambio, las
> cuatro escalas dan **33**, y al acercarse solo cambia en cuántas celdas se
> reparte: 9 → 19 → 28 → 28.

**La cabecera dice las dos cosas**: «Ubicables» —cuántos proyectos hay— y
«Ubicaciones» —en cuántos sitios están—. El segundo número **solo aparece cuando
difiere del primero**: si cada proyecto está en un único sitio, repetirlo no
distingue nada. Sin él, quien cuenta chinchetas no llega nunca a la cifra de al
lado y concluye, con razón, que el mapa se inventa proyectos.

**Y la gota agrupada escribe la misma magnitud que la suelta.** Una fuente que
agrupe tiene que declarar cómo se suma lo agrupado (`clusterProperties`); sin
eso lo único que sabe contar es cuántos puntos juntó, que es otra cosa. La
iconografía compartida es la que lo declara, para que ningún mapa pueda
configurarlo de otra manera.

### Mapa de captura: cuando el usuario coloca el punto

Un mapa que **consulta** y un mapa que **declara** no son la misma pantalla, y
no se resuelven con el mismo mapa lleno de capas.

- El mapa de captura va **limpio**: la misma base cartográfica y la misma
  configuración que el de consulta, sin agregación, sin calor y sin elementos de
  otros. Lo que no se puede elegir no se pinta; cualquier marca ajena sólo da
  algo en lo que pinchar por error.
- **Tres caminos al mismo dato, ninguno como «modo aparte»**: pulsar el mapa,
  arrastrar la marca ya puesta y escribir la coordenada. El teclado es además la
  vía accesible: un mapa que sólo se pulsa deja fuera a quien no usa ratón.
- **El campo de coordenada acepta lo que la gente pega de verdad**: coma
  decimal, y el par entero en un solo campo. Se reparte solo. Obligar a partirlo
  a mano es la vía más corta a que el punto acabe en otro sitio.
- **Se avisa de lo improbable y se rechaza sólo lo imposible.** Un punto lejos
  de la cabecera del municipio se señala con la distancia —puede ser correcto—;
  un punto fuera del país se rechaza con su motivo. La misma comprobación existe
  en el servidor, que es quien decide.
- **La rueda no acerca el mapa** cuando vive dentro de una página con
  desplazamiento: se acerca con botones, doble pulsación o teclado. Atrapar el
  desplazamiento de la página es la forma más rápida de perder al usuario.
- La vista **encuadra lo que ya se sabe**: el punto si existe, si no la cabecera
  del municipio, si no el país. Sobre una cabecera no se acerca tanto como sobre
  un punto exacto: el sitio real puede estar lejos y un encuadre apretado
  esconde justo lo que hay que buscar.
- Colocar un punto **no mueve la cámara**. El usuario ya está mirando el sitio;
  moverla entonces le da un tirón bajo el cursor.

## 10. Reglas técnicas de la interfaz

- Angular standalone, `ChangeDetectionStrategy.OnPush`, señales y `computed`.
- Servicios en `core/data/`, tipos en `core/models/modelos.ts`.
- Formularios reactivos con validación tipada.
- **El rol de la sesión decide qué se dibuja, jamás qué se permite.** Quien
  autoriza es el backend. Ocultar no es proteger.
- Nada de `innerHTML` con contenido que venga del servidor.
- Los errores del backend ya llegan en español y con la lista de campos: úsala
  en vez de redactar mensajes propios.
- Responsivo de verdad: en pantalla estrecha se replantea la navegación, no se
  añade desplazamiento horizontal.
- Teclado completo en menús y modales: foco atrapado, cierre con Escape, foco
  devuelto al origen.
- Respeta `prefers-reduced-motion`.

### Catálogos extensos y datos sensibles

- Un catálogo largo no ocupa altura ilimitada. Se ofrece búsqueda y un visor de
  altura acotada con desplazamiento, manteniendo accesible el catálogo completo
  por nombre y teclado. La altura reduce densidad visual; nunca se recortan los
  datos enviados al servidor.
- Una contraseña puede revelarse de forma temporal mediante un control con
  icono propio, nombre accesible y estado `aria-pressed`. La acción mide al
  menos `--area-tactil`, no altera el valor ni el autocompletado del campo y
  vuelve a ocultarse al recargar la pantalla.

---

## Cómo verificar antes de dar algo por terminado

1. `npm run build` sin errores ni advertencias nuevas.
2. Levanta el backend con `local,demo` y **usa la pantalla en el navegador**
   con datos reales. Compilar no es haber probado.
3. Recorre el flujo completo, no solo el camino feliz: sin conexión, con la
   lista vacía, con textos largos, en ventana estrecha.
4. Comprueba que los conteos que muestras cuadran con los datos.

---

### Identidad Editorial Caribe — criterio adoptado el 29 de diciembre de 2026

- **Paleta territorial:** lienzo de caliza cálida (`--bg: #f6f4ef`, `--arena-50: #faf8f3`) con tarjetas en papel blanco (`--paper: #ffffff`) y bordes neutros cálidos (`#e4e0d7`); marca en índigo marino profundo (`--azul-600: #0f548c`, contraste > 7,5:1 con blanco) y acento editorial terracota contenido (`--terracota-600`/`--terracota-700`) reservado a detalles de marca, rótulos de sección y pasos editoriales. Se conserva `--ink-900: #0d1b2e` y toda la rampa ordinal `--dato-*` con cumplimiento WCAG AA.
- **Pareja tipográfica:** `Newsreader` (`--font-display`, autoalojada) para titulares editoriales de la cara pública y la firma de `app-marca`; `Hanken Grotesk` (`--font-ui`) en todos los controles, tablas, formularios, cifras tabulares y el puesto de trabajo autenticado.
- **Emblema propio (`app-marca` y `favicon.svg`):** faro editorial sobre horizonte marino coronado por chispa terracota, sustituyendo la `i` genérica anterior.
- **Navegación pública responsiva (`CabeceraPublica`):** estado activo por ruta real (`routerLinkActive`) y panel móvil desplegable con área táctil `>= --area-tactil` y cierre con `Escape` en lugar de ocultar los enlaces sin alternativa.
- **Sin controles muertos ni acciones duplicadas:** la ayuda de contraseña olvidada en `/acceso` despliega orientación explícita y el marco del mapa en portada evita duplicar el botón interno «Abrir mapa territorial».

