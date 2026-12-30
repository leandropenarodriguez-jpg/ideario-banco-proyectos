# Glosario técnico de Ideario

Los nombres de las cosas que vamos construyendo. **No es documentación del
proyecto** —eso está en `ESTADO_DEL_PROYECTO.md` y en `DISENO.md`—: es una lista
de vocabulario, para poder pedir las cosas por su nombre y para reconocerlas
cuando aparezcan en la documentación de cualquier librería.

Cada entrada dice cuatro cosas: **cómo se llama**, **qué es** en una frase,
**dónde está** en Ideario con su ruta, y **un ejemplo**.

Se va ampliando conforme construimos. Está ordenado por áreas, no por fecha.

---

## 1 · Filtros y búsqueda

### Búsqueda por facetas · *faceted search*

**Qué es.** Filtrar un catálogo por varios criterios independientes que se
combinan entre sí. Cada criterio es una «faceta». Lo contrario es un filtro único
donde elegir una cosa borra la anterior.

**Dónde.** `frontend/src/app/features/admin/proyectos/proyectos-admin.ts` — las
cuatro facetas son zona, entidad, categoría y periodo.

**Ejemplo.** Elegir «Magdalena» y además «Medio Ambiente» y además «2026»
devuelve los que cumplen las tres. No es «lo último que pulsé».

---

### Búsqueda primero · *search-first filtering*

**Qué es.** Poner el buscador **antes** que los filtros, y no entre ellos. Quien
ya sabe lo que busca escribe; quien no lo sabe, explora con los filtros. Son dos
maneras distintas de llegar y la primera es más rápida.

**Dónde.** `proyectos-admin.html` — el buscador ocupa su propio renglón, encima
de las cuatro fichas.

**Ejemplo.** Escribir «Ciénaga» en vez de abrir zona → Caribe → Magdalena →
Ciénaga.

---

### Ficha de filtro · *filter chip* o *filter trigger*

**Qué es.** El botón que enseña un filtro y su valor actual, y que al pulsarlo
abre el panel para cambiarlo. Sustituye al `<select>` del navegador cuando el
contenido no cabe en una lista plana de textos.

**Dónde.** `frontend/src/app/shared/ui/filtro-desplegable/`.

**Ejemplo.** La ficha «Zona / Región Caribe» con la flecha a la derecha.

---

### Indicador de despliegue · *disclosure indicator*

**Qué es.** La flechita que dice que algo se abre, y que gira cuando está
abierto. No es decoración: es lo que distingue un botón que despliega de un botón
que ejecuta.

**Dónde.** `filtro-desplegable.scss`, clase `.ficha__giro`.

**Ejemplo.** El chevron que pasa de apuntar abajo a apuntar arriba.

---

### Panel flotante · *popover*

**Qué es.** Una capa que se abre **encima** del contenido, anclada al control que
la abrió, y que se cierra al pulsar fuera o con Escape. No es un modal: el modal
bloquea el resto de la pantalla y este no.

**Dónde.** `filtro-desplegable.html`, clase `.panel`.

**Por qué flota y no empuja.** Si empujara el contenido hacia abajo, abrir un
filtro movería el catálogo entero y se perdería de vista justo lo que se está
filtrando.

---

### Filtros en cascada · *cascading* o *hierarchical filters*

**Qué es.** Filtros encadenados donde cada nivel acota al siguiente: región →
departamento → municipio. Se puede parar en cualquier nivel.

**Dónde.** `frontend/src/app/shared/ui/arbol-de-filtro/`.

**Ejemplo.** «Todo el Magdalena» es una respuesta tan válida como «Santa Marta».

---

### Soltar volviendo a pulsar · *toggle-off* o *deselect on re-click*

**Qué es.** La opción ya elegida se suelta pulsándola otra vez. Es el gesto que
espera cualquiera: quitar algo donde se puso.

**Dónde.** `arbol-de-filtro.ts`, `elegir` y `elegirCoincidencia`.

**Detalle que importa.** Soltar **no mueve el árbol**: no pliega ni abre ninguna
rama. Quitar un recorte no es navegar, y plegar la rama que está debajo del
cursor deja al usuario mirando otro sitio del que estaba señalando.

**Lo que lo acompaña.** Ver *affordance de la acción inversa*, aquí abajo. Un
gesto oculto no sirve de nada.

---

### Affordance de la acción inversa · *reverse-action affordance*

**Qué es.** La señal que dice que un control ya activado se puede desactivar.
Aquí, sobre la opción elegida el visto (✓) pasa a ser una equis (×).

**Dónde.** `arbol-de-filtro.scss`, `.opcion__marca-icono--quitar`.

**Detalle que importa.** Los dos iconos están apilados en el mismo hueco y solo
cambia la opacidad. Intercambiarlos quitando y poniendo elementos haría saltar el
renglón un píxel al pasar el ratón.

**Y con teclado.** La regla lleva `:focus-visible` además de `:hover`: quien
recorre la lista con las flechas nunca pasa el ratón por encima y se quedaría sin
enterarse de que puede soltar.

---

### Estado de pulsado · *`aria-pressed`*

**Qué es.** El atributo que dice a un lector de pantalla cuál de las opciones está
puesta. Sin él, la selección solo existía en el color y en un icono decorativo.

**Dónde.** `arbol-de-filtro.html`, en las tres clases de opción.

**Detalle que importa.** «Todo» lo lleva —es verdad que está puesto cuando no hay
recorte— pero **no** lleva la equis: no es un recorte que se pueda soltar, es la
ausencia de recorte, y ofrecer quitarlo sería ofrecer nada.

---

### Buscador dentro del filtro · *type-ahead* o *quick filter*

**Qué es.** Un campo pequeño dentro del panel desplegado que recorta la lista
mientras se escribe. Aparece solo cuando la lista es lo bastante grande como para
merecerlo.

**Dónde.** `arbol-de-filtro.html`, clase `.buscador-interno`. El umbral está en
`NODOS_PARA_MERECER_BUSCADOR`.

**Ejemplo.** Con 197 municipios el buscador aparece; con 6 categorías no, porque
la lista se lee de un vistazo y el campo sería ruido.

---

### El padre en el segundo renglón · *ancestor path* o *breadcrumb en resultados*

**Qué es.** Cuando el buscador aplana un árbol, cada resultado enseña debajo de
quién cuelga. Sin eso, dos elementos con el mismo nombre son el mismo renglón
repetido.

**Dónde.** `arbol-de-filtro.scss`, clase `.opcion__procedencia`.

**Ejemplo.** Buscando «Ciénaga» salen dos: una con «Región Caribe · Magdalena» y
otra con «Región Caribe · Atlántico».

---

### Espera antes de consultar · *debounce*

**Qué es.** Esperar a que la persona deje de teclear antes de lanzar la petición.
Sin ello, escribir «Santa Marta» son once peticiones de las que diez llegan tarde
y traen resultados que ya no valen.

**Dónde.** `proyectos-admin.ts`, constante `ESPERA_DEL_BUSCADOR` (250 ms).

**Vecino que conviene no confundir.** *Throttle* deja pasar una cada X
milisegundos; *debounce* espera al silencio. Para un buscador se quiere lo
segundo.

---

### Estado vacío con salida · *empty state with recovery*

**Qué es.** Cuando no hay resultados, decir qué hacer, no solo que no hay nada.
«0 resultados» es un callejón sin salida.

**Dónde.** `arbol-de-filtro.html`, bloque `@empty`, y el `app-estado-vacio` del
catálogo.

**Ejemplo.** «Nada que se llame «xyz». Prueba con menos letras o sin la tilde.»

---

### Componente controlado · *controlled component*

**Qué es.** Un componente que **no guarda** el valor que enseña: lo recibe por
entrada y avisa por salida cuando hay que cambiarlo. Quien manda es el padre.

**Dónde.** `filtro-desplegable.ts` (`abierto` entra, `alternar` sale) y
`arbol-de-filtro.ts` (`rutaElegida` entra, `elegida` sale).

**Para qué sirve aquí.** Es lo que garantiza que **solo haya un panel abierto a
la vez**: si cada ficha guardara su propio estado, dos paneles solapados taparían
el catálogo y no habría forma de impedirlo desde fuera.

---

### Proyección de contenido · *content projection* (`<ng-content>`)

**Qué es.** Que un componente ponga el marco y quien lo usa ponga el contenido.
Es lo que permite que el filtro de zona, el de entidad y el de periodo sean el
mismo control con cosas distintas dentro.

**Dónde.** `filtro-desplegable.html`, la etiqueta `<ng-content />`.

**Cómo se llama en otros sitios.** *Slots* en Vue y en Web Components,
*children* en React.

---

## 2 · Datos y consultas

### Normalización de texto · *text normalization* / *accent folding*

**Qué es.** Reducir el texto a una forma canónica antes de compararlo:
minúsculas y sin tildes. Es lo que hace que «cienaga» encuentre «Ciénaga».

**Dónde.** `backend/.../db/migration/V20__busqueda_normalizada_de_proyectos.sql`
(función `ideario_normaliza`) y `backend/.../shared/text/TextoNormalizado.java`.

**Detalle que importa.** Está escrita dos veces —en SQL y en Java— porque el
término lo normaliza el cliente y la columna la normaliza la base. Hay una prueba
que compara las dos contra la base real: si divergieran, el buscador no daría
error, simplemente dejaría de encontrar cosas.

---

### Índice de expresión · *expression index*

**Qué es.** Un índice sobre el **resultado de una función**, no sobre la columna.
Un índice sobre `title` no sirve de nada si la consulta compara
`ideario_normaliza(title)`: para el planificador son dos cosas distintas.

**Dónde.** `V20`, `idx_projects_titulo_normalizado`.

**Requisito.** La función tiene que ser `IMMUTABLE` —dar siempre lo mismo para la
misma entrada—. Por eso no se usa `unaccent`, que no lo es.

---

### Bloqueo optimista · *optimistic locking* / *optimistic concurrency control*

**Qué es.** En vez de bloquear la fila mientras alguien la edita, se deja escribir
a todos y se comprueba **al guardar** que nadie la haya tocado antes. Quien
guarda manda la marca de versión que leyó; si no coincide con la que hay, se
rechaza.

**Dónde.** `ProyectoService.actualizarFicha`, campo `actualizadoEl`. La marca de
versión es la propia `updated_at`.

**Por qué aquí y no un bloqueo de fila.** El autor tiene la ficha abierta minutos
u horas. Bloquear la fila todo ese rato dejaría el proyecto inaccesible; los
choques reales son raros, así que sale más barato detectarlos que impedirlos.

**Detalle que importa.** La marca la elige el **servidor**, no el cliente: si el
cliente pudiera inventarse la versión, la comprobación no valdría nada.

---

### Bloqueo pesimista por clave de dominio · *pessimistic locking*

**Qué es.** Tomar un cerrojo exclusivo antes de leer un cupo que se va a
consumir. Las peticiones del mismo autor se serializan: la segunda cuenta
después de que la primera confirme o deshaga su cambio, no sobre la misma
fotografía antigua.

**Dónde.** `UserRoleRepository.bloquearPermisoDeEnvioVigenteExclusivo` bloquea
la fila de la cuenta y su asignación de rol; `ProyectoService.crearBorrador` y
`enviar` cuentan y mutan dentro de esa misma transacción.

**Por qué la clave es la cuenta.** Los dos proyectos concurrentes son filas
distintas y bloquear uno no protege el cupo común. La unidad de exclusión es el
autor cuyo límite comparten.

---

### Cupo por subconjunto de estados · *state-scoped quota*

**Qué es.** Un límite cuenta únicamente las filas que representan el recurso
que protege. No todo proyecto del autor consume lo mismo.

**Dónde.** `MAXIMO_DE_BORRADORES=30` cuenta `BORRADOR`; RN-012 conserva
`MAXIMO_DE_PROPUESTAS_PENDIENTES=3` para `ENVIADO` y `EN_REVISION`.

**Lo que evita.** Reutilizar un contador habría hecho que enviar liberara o
consumiera el límite equivocado y mezclara trabajo privado con carga operativa
de revisión.

---

### Comprobación abierta por defecto · *fail-open validation*

**Qué es.** El **antipatrón** contrario a «cerrado por defecto»: una comprobación
que solo actúa si el cliente aporta el dato, de modo que **omitirlo la salta
entera**. No falla, no avisa: deja pasar.

**Dónde estuvo.** `ProyectoService.actualizarFicha`. La condición era
`if (actualizadoEl != null && !actualizadoEl.equals(...))`. Ese `!= null` era el
agujero: sin mandar la versión no había control de concurrencia.

**El arreglo.** `if (!proyecto.getUpdatedAt().equals(actualizadoEl))`. Ausente ya
no es «no comprobar», es «no has leído nada» y se rechaza.

**Lo que enseña.** No se veía en pantalla porque el cliente de Angular siempre
manda el dato. Un agujero así solo aparece leyendo la condición, no usando la
aplicación — y la prueba que existía cubría mandar una versión **vieja**, nunca
**no mandarla**. La regla: una comprobación de seguridad se prueba también por su
caso ausente.

---

### Ranking por escalones · *tiered relevance ranking*

**Qué es.** Ordenar los resultados por **cuál de los campos casó**, no por fecha.
Los campos se declaran de más decisivo a menos y el orden de la lista *es* la
prioridad.

**Dónde.** `backend/.../shared/search/RelevanciaDeBusqueda.java` (la maquinaria)
y `CatalogoRepository.ESCALERA_DEL_CATALOGO` (la escalera concreta).

**Ejemplo.** Buscar «Santa Marta» devuelve primero el proyecto que la lleva en el
título, después el que se aplica allí, y al final el que la menciona en el
resumen.

---

### Escape de comodines · *wildcard escaping*

**Qué es.** Tratar `%` y `_` como letras cuando vienen de lo que escribió la
persona. En SQL son comodines: `%` significa «cualquier cosa».

**Dónde.** `RelevanciaDeBusqueda.escapado()`.

**Qué pasa sin ello.** Buscar «100%» devolvería el catálogo entero.

---

### Cruce por la izquierda · *LEFT JOIN*

**Qué es.** Traer las filas de la tabla principal **aunque no tengan pareja** en
la que se cruza. Con un cruce interno (`INNER JOIN`) desaparecerían.

**Dónde.** `CatalogoRepository.ORIGEN`.

**Por qué aquí.** Un proyecto sin categoría, sin ubicación o sin grupo tiene que
seguir apareciendo: lo incompleto es justo lo que un administrador necesita
encontrar.

---

### El problema N+1 · *N+1 queries*

**Qué es.** Hacer una consulta para la lista y luego una por cada elemento para
completarlo. Con 60 proyectos son 61 viajes a la base.

**Dónde se evita.** `CatalogoRepository`: una sola consulta con todos los cruces.

---

## 3 · Composición visual

### Escala tipográfica · *type scale*

**Qué es.** Un juego cerrado de tamaños de letra en vez de números sueltos. Las
proporciones entre ellos son lo que hace que una pantalla se lea ordenada.

**Dónde.** `frontend/src/styles/_tokens.scss`: 12 · 13 · 14 · 16 · 18 · 24 · 26.

**Ejemplo de uso.** La tarjeta del catálogo bajó su título **un solo paso** —de
18 a 16— y no dos: a 14 pesaría lo mismo que el nombre del autor y la tarjeta se
quedaría sin jerarquía.

---

### Ajuste óptico · *optical sizing*

**Qué es.** Que el interletraje y el interlineado cambien con el tamaño. Un
titular grande necesita las letras más juntas; el mismo apretón en un tamaño
pequeño lo hace parecer borroso.

**Dónde.** `tarjeta-proyecto.scss`, `.proyecto-reciente--compacta`: a 18 px
`letter-spacing: -0.015em`; a 16 px, `-0.01em`.

---

### Recorte por líneas · *line clamp*

**Qué es.** Cortar un texto a un número fijo de renglones y terminarlo en puntos
suspensivos.

**Dónde.** `.proyecto-reciente__titulo`, `-webkit-line-clamp`.

**Cómo se decidió el número.** Midiendo el catálogo real: a dos líneas se
cortaban 3 de 39 títulos, todos por encima de 75 caracteres. Con tres, ninguno.

---

### Separación de la rejilla · *gutter* (`gap`)

**Qué es.** El hueco entre las celdas de una rejilla. En CSS Grid se pone con
`gap`, no con márgenes.

**Dónde.** `proyectos-admin.scss`, `.catalogo__rejilla`.

**Diferencia con el relleno.** El *padding* es el aire **dentro** de la tarjeta;
el *gutter* es el aire **entre** tarjetas. Son dos problemas distintos.

---

### `minmax(0, 1fr)` — la trampa del contenido mínimo

**Qué es.** El tamaño mínimo de una columna de rejilla es, por omisión, el ancho
de su contenido. Un título largo sin cortar ensancha la columna y desborda la
rejilla en lugar de partirse. `minmax(0, 1fr)` le dice que puede encogerse hasta
cero.

**Dónde.** `.catalogo__rejilla`.

---

### Salida del contenedor · *breakout* con margen negativo

**Qué es.** Hacer que una sección concreta se salga del ancho máximo del armazón
sin tocar el armazón, usando márgenes negativos calculados desde sus propios
tokens.

**Dónde.** `proyectos-admin.scss`, variables `--ancho-disponible` y `--desborde`.

**Cuándo se justifica.** El tope de 1280 px existe para que un texto largo no se
lea de pared a pared. Aquí no hay texto largo sino una rejilla de fichas, y
encajonada dejaría trescientos píxeles muertos a cada lado.

---

### Objetivo táctil · *touch target*

**Qué es.** El área mínima que tiene que tener algo que se pulsa: 44 px de lado.
Se aplica al área que recibe el toque, no al icono, que sigue midiendo lo que
medía.

**Dónde.** Token `--area-tactil`.

---

### Insignia de estado · *status badge* o *status chip*

**Qué es.** El recuadro pequeño que dice en qué estado va algo: relleno claro,
canto de un píxel y tinta oscura del mismo matiz. Se distingue de la *ficha de
filtro* en que **no se pulsa**: la insignia informa, la ficha filtra. Por eso no
tiene estado de foco ni objetivo táctil de 44 px.

**Dónde.** `estado-badge.scss`.

---

### Escala ordinal · *ordinal scale* (frente a paleta categórica)

**Qué es.** Cuando los valores forman una **secuencia** —borrador, enviado, en
revisión…— el color tiene que ordenarse igual que ellos: familias de matiz y,
dentro de cada familia, profundidad. Repartirlos por el círculo cromático es lo
que produce la «paleta arcoíris» de librería, donde hay que mirar la leyenda
para saber si un color está antes o después de otro.

**Dónde.** `_tokens.scss`, bloque «Paleta de DATOS».

---

### Color derivado · *`color-mix()`*

**Qué es.** Calcular un tono a partir de otro que ya está en el sistema
—`color-mix(in srgb, var(--teal-600) 50%, var(--paper))`— en vez de elegir un
hex nuevo a ojo. Sirve cuando falta un escalón de la rampa: el valor queda atado
a su origen, así que el día que cambie el token cambian con él todos los
derivados.

**Dónde.** `estado-badge.scss`, cantos de los estados que no tienen paso
`-200`.

---

### Receta en variables · *custom properties como interfaz de un componente*

**Qué es.** Cada estado declara solo tres variables —`--relleno`, `--canto`,
`--tinta`— y una única regla las consume. La forma se escribe una vez y lo
único que varía es el matiz. Escribiendo `background` y `border` dentro de cada
variante, ocho veces, basta con distraerse una para que una salga sin canto y
nadie lo note hasta verlo en pantalla.

**Dónde.** `estado-badge.scss`.

---

### Razón de contraste · *contrast ratio* (WCAG AA)

**Qué es.** La relación de luminancia entre el texto y su fondo. A tamaño de
cuerpo hace falta **4,5:1**; a tamaño grande, 3:1. Aquí es condición de entrada
para cualquier pareja tinta/relleno de la escala de estados, no una revisión
posterior.

**Dónde.** Tabla de la §5 de `DISENO.md`.

---

## 4 · Accesibilidad

### Nombre accesible · *accessible name*

**Qué es.** El texto que anuncia un lector de pantalla al llegar a un control.
Por omisión sale de su contenido, y a veces eso no es una frase.

**Dónde.** `filtro-desplegable.html`, `aria-label`.

**Ejemplo.** La ficha tiene el rótulo y el valor en dos renglones sueltos, así
que sin `aria-label` se oiría «ZonaTodo el territorio». Con él, «Zona: Todo el
territorio».

---

### `aria-expanded` y `aria-controls`

**Qué es.** Dos atributos que dicen, respectivamente, si un control está
desplegado y qué elemento despliega.

**Dónde.** `filtro-desplegable.html`.

**Por qué hacen falta.** Un lector de pantalla no ve la flecha girada: sin
`aria-expanded` no hay forma de saber que el panel está abierto.

---

### Texto solo para lectores · *visually hidden*

**Qué es.** Texto que está en el documento pero no se ve. Sirve para dar nombre a
un botón que solo lleva un icono.

**Dónde.** Clase `.visually-hidden` en `frontend/src/styles/_base.scss`.

**Ojo.** No es lo mismo que `display: none`, que lo esconde también del lector.

---

## 5 · Fallos con nombre

Cosas que salieron mal y tienen nombre propio. Se guardan porque el nombre es lo
que permite reconocerlas la próxima vez.

### Clave compuesta · *composite key* (identificadores que chocan)

**El fallo.** Cada nivel de la taxonomía tiene su propia secuencia en la base, así
que la universidad 3, la facultad 3 y el grupo 3 existen a la vez. Usando el
identificador como clave del árbol, elegir la Universidad del Magdalena marcaba
también como elegida a la Facultad de Ingeniería y abría su rama sola.

**El arreglo.** La clave es la **rama entera** (`3/3/7`), no el identificador.

**Dónde.** `arbol-de-filtro.ts`, función `claveDe`.

**Lo que enseña.** Los datos de prueba estaban numerados sin repetir, así que el
fallo no podía salir ahí. Se vio en pantalla con los datos reales. Ahora hay una
prueba con los números repetidos a propósito.

---

### Tipo de columna que no es el que parece

**El fallo.** `projects.keywords` no es un texto: es un arreglo de textos
(`text[]`). La consulta le aplicaba una función de texto y la base respondía
`function ideario_normaliza(text[]) does not exist`.

**El arreglo.** `array_to_string(proyecto.keywords, ' ')` antes de comparar.

**Lo que enseña.** El escalón de las palabras clave es el penúltimo de la
escalera: los de arriba respondían bien y solo reventaba al llegar abajo. Lo
encontró la prueba, no la lectura del código.

---

### Estilo que se queda en la casa de al lado · *scoped styles*

**El fallo.** La tarjeta de proyecto salió del panel a componente compartido y se
llevó su HTML, pero el color de su punto de estado se quedó en el SCSS del
panel. Angular encapsula los estilos por componente, así que en el catálogo la
regla `.dot-publicado` no llegaba a alcanzarlo: el punto existía en el DOM, con
su clase puesta, y en pantalla no se veía nada.

**El arreglo.** El estado se pinta en un único componente, `EstadoBadge`, y las
pantallas lo usan.

**Lo que enseña.** Mudar el marcado a un componente compartido no muda sus
estilos, y el fallo **no da error**: ni de compilación, ni en consola, ni en las
pruebas. Solo se ve mirando la pantalla. Al mover marcado, la pregunta es de
dónde le venía el color.

---

## 6 · Seguridad y autorización

### Ámbito obligatorio por propietario · *mandatory owner scoping*

**Qué es.** El dueño forma parte del tipo y de la consulta; no es un filtro que
un llamador pueda omitir. Una lectura privada sin propietario no se puede
construir.

**Dónde.** `FiltroDeProyectosPropios` exige `autorId` y
`CatalogoRepository.condicionesDelAutor` empieza siempre por
`proyecto.owner_id = ?`, tanto para la página como para el total.

**Amenaza que cierra.** Un `autorId` opcional que caiga a nulo convierte por
accidente una bandeja privada en el banco entero, sin error que lo delate.

---

### Intersección con lista permitida · *allowlist intersection*

**Qué es.** El cliente puede reducir un conjunto autorizado, nunca ampliarlo.
Se calcula `solicitado ∩ permitido`; si no hay elementos comunes, la consulta
devuelve cero filas.

**Dónde.** `BandejaDelAutor.estadosEfectivos` y el `AND 1 = 0` de
`CatalogoRepository.condicionesDelAutor`.

**Detalle seguro.** Las bandejas enumeran sus estados explícitamente y no por
complemento. Un estado futuro no se expone hasta clasificarlo conscientemente.

---

### Revalidación contra la fuente de autoridad · *authorization revalidation*

**Qué es.** El JWT identifica la sesión, pero el permiso se vuelve a consultar
en la fila vigente. Un rol o una suspensión que cambió después de emitir el
token surte efecto en la siguiente operación.

**Dónde.** `CuentaService.bloquearPermisoDeAutorVigente` y
`bloquearPermisoDeEnvioVigenteExclusivo`; `ProyectoService` distingue sesión no
vigente (401) de cuenta vigente sin permiso de autor (403).

---

### Minimización de datos · *data minimization*

**Qué es.** Una respuesta solo incluye lo necesario para ese consumidor. No se
reutiliza por comodidad un DTO más amplio que revele identidad o claves sin uso.

**Dónde.** `ProyectoPropioResponse` omite nombre y rol del propio autor, y los
identificadores internos de categoría, grupo y municipio que la bandeja no
consume.

---

### Control segmentado · *segmented control*

**Qué es.** Dos o más opciones excluyentes, todas rotuladas y visibles a la vez,
con una pastilla que se desliza a la elegida. No es un interruptor: en un
interruptor un lado significa «apagado», y aquí los dos lados son destinos.

**Dónde.** `panel-autor.scss` y `proyectos-admin.scss`, clase `.vista-cambio`.

**Ejemplo.** «Mis proyectos ↔ Borradores» en la bandeja del autor, y «Privada ↔
Pública» en el catálogo de gestión.

**Cuándo NO usarlo.** Con más de cuatro opciones, o cuando los rótulos no caben
sin abreviarse: entonces es una lista desplegable.

---

### Componente elevado a compartido · *component extraction*

**Qué es.** Sacar una pieza de la pantalla donde nació a `shared/ui` cuando una
segunda pantalla necesita **la misma**, en vez de copiarla. Lo que se comparte
es el marcado, el estado y la lógica; lo propio de cada pantalla entra por
entradas o proyectado.

**Dónde.** `shared/ui/barra-de-filtros/` — salió de `/admin/proyectos` cuando la
bandeja del autor pidió los mismos filtros.

**Lo que enseña.** La señal para extraer no es «se parecen»: es que **una
corrección tendría que hacerse dos veces**. Dos copias no divergen el día que se
copian, divergen a los quince días.

---

### Hueco de proyección para lo propio de cada pantalla · *slot*

**Qué es.** El componente compartido deja un `<ng-content />` al final para que
cada pantalla meta su control particular. La barra de filtros no sabe si le van
a poner un conmutador de caras o uno de bandejas, y no tiene por qué.

**Dónde.** `barra-de-filtros.html`, al cierre de `.fichas`.

**Alternativa que se descartó.** Una entrada booleana por cada control posible
(`conConmutadorDeCaras`, `conConmutadorDeBandejas`…). Cada pantalla nueva
obligaría a tocar el componente compartido, que es justo lo contrario de
compartirlo.

---

*Ampliación anterior: 13 de agosto de 2026 — control segmentado, extracción a
componente compartido y hueco de proyección. Antes, el mismo día: ámbito
obligatorio por propietario, intersección con lista permitida, revalidación de
autorización, bloqueo pesimista y cupos por estado; e insignias de estado con
recuadro, escala ordinal y color derivado.*

---

### Marcador de reanudación · *resume point / bookmark*

**Qué es.** Un dato que recuerda **dónde se quedó** el usuario dentro de un flujo
de varios pasos, para devolverlo ahí la próxima vez. No dice cuánto lleva hecho:
dice por dónde iba.

**Dónde.** `projects.draft_step` y el enum `PasoDeBorrador`.

**La distinción que hay que sostener.** Marcador ≠ progreso. Un progreso se
calcula midiendo lo que está relleno; un marcador se guarda tal cual. Confundirlos
lleva a pintar una barra al 80 % sobre una ficha vacía, que es estado inventado.
Por eso en la tarjeta va como número —«Paso 3 de 5»— y no como barra.

**Y marcador ≠ estado.** No concede ni niega nada: quién puede editar lo sigue
decidiendo la máquina de estados. Un borrador marcado en el último paso no está
más cerca de enviarse que uno marcado en el primero.

---

### Clave estable frente a posición ordinal · *stable key vs ordinal*

**Qué es.** Persistir la **clave** de un valor de enumeración (`'ubicacion'`) y no
su número de orden (`3`).

**Dónde.** `PasoDeBorrador.valorPersistido()`, columna `VARCHAR(20)` con `CHECK`.

**Lo que evita.** Insertar un paso nuevo en tercer lugar. Con números, todos los
«4» de la tabla pasan a significar otra cosa a la vez y no hay forma de saber
cuáles se escribieron antes del cambio. Con clave, insertar un paso no toca ni una
fila, y **quitarlo obliga** a decidir en su migración a dónde va cada fila
afectada — que es exactamente la decisión que no debe tomarse por accidente.

---

### Conversor estricto al entrar y tolerante al salir · *strict inbound, lenient outbound*

**Qué es.** El mismo valor se valida distinto según de dónde venga: lo que llega
del cliente se rechaza si no existe (400); lo que sale de la base se degrada a un
valor por defecto.

**Dónde.** `PasoDeBorrador.desdeValorPersistido` frente a `desdeValorGuardado`.

**El criterio.** No es laxitud, es la comparación de los dos peores casos. Ante un
valor ilegible en base, tolerar deja al autor empezando por el principio; no
tolerar le impide abrir su borrador nunca más. **Y no vale para todo**:
`ProjectStatus` revienta ante un valor desconocido y debe hacerlo, porque ahí el
valor decide quién puede tocar el proyecto y adivinarlo sería un fallo de
seguridad. La asimetría se permite justo cuando el dato no concede permisos.

---

### Un solo camino de escritura por fila · *single writer*

**Qué es.** Dos datos que viven en la misma fila se guardan por la misma llamada,
aunque conceptualmente sean cosas distintas.

**Dónde.** El paso del borrador viaja dentro del `PUT /proyectos/{id}` que ya
guardaba la ficha, no por un endpoint suyo.

**Lo que evita.** Dos caminos serían dos comprobaciones de versión sobre el mismo
registro: navegar por el formulario mientras se autoguarda acabaría o pisando el
contenido o rechazando el guardado por un conflicto **que provocó el propio
usuario** sin tocar nada. Con un camino, contenido y marcador entran en la misma
transacción y no pueden discrepar.

---

### Objeto parámetro · *parameter object*

**Qué es.** Agrupar en un registro los argumentos que viajan juntos, en vez de
alargar la firma.

**Dónde.** `EdicionDeFicha` — ficha, grupo, versión leída, consentimiento y paso.

**La señal para hacerlo.** No es «son muchos»: es que había dos `Long` y un
`boolean` adyacentes, así que **invertir dos al llamar compilaba sin una queja**.
La identidad —quién guarda y qué proyecto— se queda fuera a propósito: no es carga
útil del cliente sino la autorización de la llamada, y mezclarlas es la manera de
acabar confiando en un identificador que mandó el navegador.

---

### Reexportación de tipo como fuente única · *single source of truth*

**Qué es.** Un módulo declara el tipo y otro lo reexporta con su nombre local, en
vez de volver a escribir la lista.

**Dónde.** `ClavePaso = PasoDeBorrador` en `pasos.ts`, con la lista declarada en
`modelos.ts`, que es el contrato del servidor.

**Lo que evita.** Dos listas de los mismos valores acaban discrepando, y el fallo
no aparece al compilar sino al guardar: el formulario tendría un paso que la API
no reconoce y respondería 400 sobre algo que existe en pantalla.

---

*Ampliación anterior: 13 de agosto de 2026 — marcador de reanudación, clave estable,
conversor asimétrico, un solo camino de escritura, objeto parámetro y
reexportación de tipo.*

---

### Invariante de agregación · *aggregation invariant*

**Qué es.** Que la suma de lo que enseña un mapa **no cambie al acercarse**.
Repartir más fino redistribuye la cifra entre más gotas; no la crea ni la
destruye.

**Dónde.** `ConsultaTerritorialSql.PRESENCIAS`, consumida por los tres niveles:
departamentos, hexágonos y municipios.

**Cómo se consigue.** Contando **presencias** —pares proyecto-municipio— en vez
de proyectos distintos. Cada par cae en exactamente un municipio, un hexágono y
un departamento, así que la partición es limpia a los tres niveles.

**Lo que se rompía antes.** Cada nivel hacía `COUNT(DISTINCT proyecto.id)` sobre
su propia agrupación. Un proyecto aplicado en cuatro municipios del Cesar
contaba **una vez** en el departamento y **cuatro** al bajar a municipios: 10 al
alejar, 16 al acercar. Ninguna cifra mentía —eran magnitudes distintas— pero el
mapa las pintaba con la misma gota, así que la cantidad parecía inventarse sola.

**La prueba que lo fija.** `lasTresEscalasSumanLoMismoAunqueUnProyectoEsteEnVariosMunicipios`:
un proyecto en cuatro municipios, y las tres escalas tienen que dar 4. Si alguien
vuelve a poner `DISTINCT proyecto.id` en el departamento, dará 1 y caerá.

---

### Dos magnitudes, dos rótulos · *count vs. presence*

**Qué es.** «9 proyectos» y «33 ubicaciones» son las dos ciertas y responden a
preguntas distintas: cuántos hay, y en cuántos sitios están.

**Dónde.** `CoberturaMapa.ubicables` frente a `CoberturaMapa.ubicaciones`.

**Por qué se enseñan las dos.** Porque las gotas suman la segunda. Sin ella, el
usuario cuenta chinchetas, no le da la cifra de la cabecera y concluye —con toda
la razón— que el mapa se está inventando cosas. El segundo número solo aparece
cuando difiere del primero: si cada proyecto está en un único sitio no distingue
nada y sería ruido.

---

### El bloque de texto se come el espacio final · *text block trailing strip*

**Qué es.** Java **elimina el blanco al final de cada línea** de un bloque de
texto. Un `"""…ORDER BY """` no termina en espacio: termina en `Y`.

**Dónde.** `MapaTerritorialRepository.hexagonos`, al concatenar el conteo en el
`ORDER BY`. Salió `ORDER BYCOUNT(DISTINCT …)` y el endpoint respondió 500.

**Cómo se evita.** Los separadores van **fuera** del bloque, en una cadena
normal: `+ "ORDER BY " + PRESENCIAS + " DESC, indice "`. El mismo fichero ya
avisaba de esta trampa dos líneas más arriba, y aun así se cayó en ella.

---

*Última ampliación: 15 de agosto de 2026 — invariante de agregación, dos
magnitudes con dos rótulos y la trampa del bloque de texto.*
