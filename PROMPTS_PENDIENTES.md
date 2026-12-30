# Prompts pendientes

Cada bloque se pasa entero a un chat. **Antes de empezar**, quien lo reciba lee
`AGENTS.md`, `DISENO.md`, `ESTADO_DEL_PROYECTO.md` y `CONTINUIDAD.md`, y hace
`git pull origin main`. Al cerrar: actualiza el estado, commit **sin
`Co-Authored-By` ni referencias al asistente**, y push.

Para toda interfaz: **invoca `frontend-design` y `ui-ux-pro-max`, las dos**,
antes de escribir una línea. Añade `perception-and-hierarchy-principles` cuando
el problema sea de jerarquía o color, e `interaction-and-control-principles`
cuando sea de errores o retroalimentación.

**Todo bloque de esta lista se entrega bajo el estándar único de `AGENTS.md`
§0**, esté escrito en el bloque o no: backend senior con SOLID y ciberseguridad
de primer orden, frontend senior con todas las leyes del diseño de interfaz. Y
**no se asegura, se audita**: el bloque no se cierra con «hecho», se cierra con
el comando corrido, su salida leída, el número real de pruebas y la pantalla
mirada. Quien entrega dice también lo que no comprobó.

**Al cerrar, anota en `TESTING_PENDIENTE.md` lo que no pudiste comprobar.** No
basta con decirlo en el estado: esa lista es la que se somete a los agentes en
la fase de testing, y se escribe desde ahora.

---

## Fase nueva: monetización y motores (M1–M11)

**Abierta el 15-ago-2026.** Suscripciones, créditos por proyecto, motores de IA
de pago, cola de prioridad de validación y asignación exclusiva de revisiones.

**Sus prompts NO están en este documento todavía.** Se escriben **fase por
fase**, conforme se avanza, y no de golpe: el plan completo, el catálogo de
planes, el reparto entre Jesús y Ana Karina y el protocolo de blindaje de la
pasarela están en **`MONETIZACION_Y_MOTORES.md`**, con el encargo original
transcrito literalmente en su anexo A.

Quien vaya a escribir uno de esos prompts **lee ese documento entero primero**,
anexo incluido. El nivel de detalle de ahí es el nivel de exigencia, no un
resumen de intenciones.

---

# 1.F frontend · Interfaz del nivel superior — ANA KARINA

> **Reasignado el 9-ago.** El bloque era de Jesús; pasa a Ana Karina porque el
> backend ya está cerrado y lo que queda es interfaz.
>
> **Estado real de este bloque, actualizado en el código el 13-ago** —no te fíes de
> los encabezados, algunos apartados llevaban meses descritos como pendientes y
> ya estaban hechos:
>
> | Apartado | Estado |
> |---|---|
> | Paso 0 · `nivelSuperior` en la sesión | **Hecho** |
> | 1 · Autorrevisión en el backend | **Hecho el 9-ago**, ver abajo |
> | 2 · Selector de vista | **Hecho** — vive en la cabecera y solo lo ve nivel superior |
> | 3 · Gestión de cuentas | **Hecho** — `/admin/cuentas` existe |
> | 4 · Reversión de decisiones | **Hecho** — Validación consume `/reversion` y conserva motivo y actor |
> | 5 · Confirmación de autorrevisión | **Hecho** — consecuencia neutral antes de decidir |
> | 6 · Vista de auditoría | **Hecho** — `/admin/auditoria/autorrevisiones` bajo guarda de nivel superior |
> | 7 · Acceso del propietario a proponer | **Hecho** — el selector habilita las pantallas de autor sin cambiar permisos del servidor |

## Paso 0 — contrato de sesión ✔ hecho

`UsuarioResponse` ya expone `nivelSuperior`, y `SesionService.esNivelSuperior()`
lo lee. `GET /api/v1/cuentas` y `nivelSuperiorGuard` también existen. **No
rehagas nada de esto.**

Recuerda por qué está ahí: **esa marca decide qué se dibuja y jamás qué se
permite.** Quien autoriza es el backend, que la comprueba contra la fila de la
cuenta en cada operación.

## 1 · Autorrevisión en el backend ✔ hecho el 9-ago

Regla decidida el 28-jul contra ISO 27001 A.5.3. **No la reinterpretes ni la
reabras**; el razonamiento completo está en `CONTINUIDAD.md`.

| Quién | Propone | Decide sobre un proyecto del que es autor |
|---|---|---|
| Estudiante y profesor | Sí | No es su función |
| Administrador corriente | **No** — 403 | **No** — 403, y el intento va al registro |
| Nivel superior | Sí | **Sí**, y queda **marcado** |

**Lo que tienes disponible desde el frontend** (migración `V14`, 19 pruebas en
`AutorrevisionApiTest`):

- `POST /api/v1/proyectos` acepta al nivel superior. A un administrador
  corriente le responde **403**, no 401 ni 404.
- `GET /api/v1/proyectos/{id}/historial` — cada paso trae ahora
  **`autorrevision: boolean`** junto al `automatica` que ya conocías. Añade el
  campo a `PasoHistorial` en `core/models/modelos.ts`.
- `GET /api/v1/auditoria/autorrevisiones?limite=50` — lista de todo el sistema,
  **solo nivel superior** (403 al resto). Cada fila:
  `{ proyectoId, codigo, titulo, decision, revisor, automatica, fecha }`.
  El `limite` se recorta a 100 en el servidor.
- Aviso `autoaprobacion_registrada` a los demás propietarios en cuanto ocurre.
  El tipo y su etiqueta **ya están** en `modelos.ts` y en `campana.ts`.

**Lo único que el backend no puede hacer y por eso es tuyo:** la confirmación
antes de decidir. El servidor no puede exigirla sin inventarse un parámetro que
cualquier cliente rellenaría siempre. Él garantiza que quede registrado; que
además avise antes es cosa de la interfaz. Ver apartado 5.

<details>
<summary>Nota histórica de Ana Karina (29-jul), ya resuelta</summary>

> **Nota de Ana Karina (29-jul).** El bloque 2.C dejó preparado el aviso
> `AUTOAPROBACION_REGISTRADA`: el tipo está en el enum y en el CHECK de
> `user_notifications`, y `CuentaService.idsDeNivelSuperior()` ya devuelve los
> destinatarios. **Solo falta emitirlo**, y es una línea justo donde marques la
> autoaprobación:
>
> ```java
> notificacionesDelUsuario.avisarSobreProyecto(
>         cuentaService.idsDeNivelSuperior(), TipoNotificacion.AUTOAPROBACION_REGISTRADA, proyectoId);
> ```
>
> Su hermano `DECISION_REVERSIBLE` ya se emite desde `ValidacionService`, con
> cuatro pruebas en `GeneracionDeNotificacionesTest` que te sirven de plantilla.
> Ojo a una decisión que tomé allí y conviene mantener: **a quien decide no se le
> avisa de su propia acción**. En la autoaprobación eso significa que el nivel
> superior que se autoaprueba no se notifica a sí mismo, pero **los otros
> propietarios sí** — que es justamente el control que la regla persigue.

Se siguió tal cual: el aviso se emite y quien decide no se avisa a sí mismo.
Dos matices que se resolvieron al construirlo y conviene conocer:

- La marca va en `project_reviews` **y** en `project_status_history`. El
  historial se lee de la segunda, y una marca que hay que ir a cruzar con otra
  tabla acaba no mirándose.
- **Retirar** una publicación propia se marca pero no avisa: quita visibilidad
  en vez de darla, y no hay nada que vigilar en que alguien se esconda a sí
  mismo. Publicar sí avisa — es la autorrevisión de más peso.

</details>

## 2 · Selector de vista

En la cabecera, **junto a la campana**. Permite al nivel superior ver el
sistema como administrador, estudiante o profesor. Al cambiar, cambia la
navegación lateral y el área accesible.

No añadas un ítem al sidebar: ya tiene nueve y un décimo que solo ven tres
personas lo desequilibra.

- La vista activa se ve siempre, sin ambigüedad. Estar simulando y no saberlo
  es peor que no poder simular.
- Es **solo presentación**: el backend sigue autorizando por la identidad real.
  Un nivel superior en vista de estudiante conserva sus permisos reales, y eso
  debe quedar claro en la interfaz para que nadie crea que está probando
  restricciones que no se aplican.
- Solo aparece para nivel superior.

## 3 · Gestión de cuentas — `/admin/cuentas` ✔ hecho

La pantalla existe con su `nivelSuperiorGuard`. Se conserva lo de abajo como
criterio de revisión: si algo de esta lista no se cumple, arréglalo; no la
reconstruyas.

- Lista con nombre, correo, rol, estado y suspensión. Patrón de listas de
  `DISENO.md §5`: sin filetes, hover gris, selección azul plana.
- **Los profesores pendientes mandan la jerarquía**: son lo que exige acción,
  no algo que haya que buscar con un filtro.
- Cambiar rol y suspender, con confirmación que diga qué implica. Los dos
  grados de suspensión —total y solo de envío— se explican; no se deja que el
  usuario los adivine.
- Las cuentas de nivel superior salen marcadas y **sus acciones deshabilitadas
  con el motivo visible**, no ocultas. Ocultarlas parece un fallo; explicarlo
  enseña la regla.
- Nunca ofrezcas «eliminar».

## 4 · Reversión de decisiones

Dentro del detalle de proyecto y del modal de revisión, que ya existen. Sin
pantalla nueva.

- Solo aparece si el usuario es de nivel superior y el proyecto está aprobado o
  rechazado.
- Exige motivo escrito; el botón no se habilita sin él.
- Antes de confirmar dice **de quién** era la decisión y a qué estado volverá.
- En el historial, **una reversión no puede parecer una decisión normal**. El
  backend ya lo distingue con `reverted_decision_by` y `reversion_reason`;
  muéstralo. Si en la línea de tiempo se ve igual que una aprobación, el
  trabajo no está hecho.

## 5 · Confirmación de autorrevisión

Cuando un nivel superior vaya a decidir sobre un proyecto del que es autor, la
interfaz lo dice **antes** de ejecutarlo: «vas a aprobar un proyecto del que
eres autor; quedará registrado como autorrevisión y se avisará a los demás
propietarios». No es para disuadir —está permitido— sino para que nunca ocurra
por descuido.

Cómo sabes que es suyo: comparas el autor del proyecto con el usuario de la
sesión. No inventes un endpoint para preguntarlo; el detalle del proyecto ya
trae el autor.

Dos cosas que **no** debes hacer:

- **No ocultes el botón** cuando el proyecto sea suyo. Está permitido; ocultarlo
  parece un fallo y además contradice al backend, que sí lo acepta.
- **No lo pintes como un error.** No es un aviso de peligro ni un rojo: es una
  consecuencia que se declara. Un tono de alarma para algo permitido enseña a
  ignorar las alarmas.

Y en el historial, una autorrevisión se distingue a simple vista de una revisión
hecha por otra persona — el campo `autorrevision` ya viene en cada paso.

## 6 · Vista de auditoría de autorrevisiones — apartado nuevo

Pantalla nueva bajo `/admin`, con `nivelSuperiorGuard`. Consume
`GET /api/v1/auditoria/autorrevisiones`.

- Es una lista de **hechos**, no una bandeja de trabajo: no hay nada que
  aprobar ni resolver aquí. Que no parezca que exige acción.
- Cada fila lleva a su proyecto. Encontrar una autorrevisión y no poder abrirla
  deja el trabajo a medias.
- **Vacía es el estado normal y bueno.** El vacío no puede parecer un error de
  carga ni una pantalla rota: di que no se ha registrado ninguna.
- Patrón de listas de `DISENO.md §5`: sin filetes, hover gris, selección azul
  plana.

Dónde colgarla: **no** un décimo ítem en el sidebar. Va dentro del área de
auditoría que ya existe, o como pestaña de cuentas. Decide tú mirando lo que hay
montado, pero razona la elección en el commit.

## 7 · El propietario propone — apartado nuevo

El nivel superior ya puede crear proyectos en el backend, pero **no tiene por
dónde**: entra a `/admin/panel` y las pantallas de autor cuelgan de `/autor`.

- Dale acceso a `/autor/panel` y `/autor/proyectos/nuevo`. Va con el selector de
  vista del apartado 2: es su caso de uso natural, no dos cosas distintas.
- Un administrador **corriente** no debe ver esa entrada. Si la fuerza por URL,
  el backend le responde 403 — y ese 403 tiene que verse como un mensaje que se
  entiende, no como un fallo genérico.
- Sus proyectos aparecen en la bandeja como los de cualquiera. **No los separes
  ni los destaques**: la regla es que se revisen igual, y darles un lugar aparte
  sugeriría lo contrario.

## Verificación

Con el backend en `local,demo` y las credenciales de `CONTINUIDAD.md §1`:

1. Entra como propietario. Crea un proyecto, envíalo, apruébalo tú mismo:
   **tiene que salir la confirmación**, y después la marca en el historial.
2. Con el otro propietario, comprueba que le llegó el aviso a la campana y que
   la autorrevisión aparece en la vista de auditoría.
3. Crea un administrador **sin** marca —el sembrador no tiene ninguno— y
   comprueba que no ve auditoría, ni selector, ni entrada a proponer, y que
   forzando `/admin/auditoria/...` por URL el guard lo desvía.
4. Entra como estudiante: nada de esto existe para él, y su historial no debe
   mostrar marcas de autorrevisión donde no las hay.
5. Aprueba un profesor pendiente y verifica que después puede entrar.
6. Prueba en ventana estrecha.

---

# 1.G · Repositorio público y exportación — ANA KARINA

## 1 · Repositorio público (RF-022, RF-023, RN-006, RN-010)

| Método | Ruta | Acceso |
|---|---|---|
| `GET` | `/api/v1/publico/proyectos` | **anónimo** |
| `GET` | `/api/v1/publico/proyectos/{codigo}` | **anónimo** |
| `GET` | `/api/v1/publico/adjuntos/{id}/contenido` | **anónimo**, solo públicos |

Añádelas a la lista blanca de `SecurityConfig` **una por una**. Nada de
`/publico/**` con comodín: una ruta futura mal ubicada quedaría abierta.

- Solo estado `publicado`, filtrado **en la consulta**, nunca en memoria.
- Solo con consentimiento aceptado. Doble comprobación.
- Del autor: **nombre y tipo**. Nunca correo, ni identificador interno, ni
  estado de cuenta.
- Adjuntos: solo `is_public` y no eliminados, siempre con
  `Content-Disposition: attachment`.
- El identificador público es el **código**, no el `id` interno: expone menos y
  no permite deducir el volumen del sistema.

**Crea una proyección de solo lectura específica.** No reutilices el DTO del
administrador «quitando campos»: el día que alguien añada uno al DTO compartido
lo publicará sin darse cuenta.

Filtros: categoría, tipo, año, departamento, municipio, facultad, universidad.
Ojo: `category_id` y `project_type_id` **son nullable**, así que un proyecto sin
categoría no puede desaparecer en silencio de los resultados. Paginado con tope
de 50. Ordenación validada contra **lista cerrada** — un campo de orden sin
validar es inyección en el `ORDER BY`. Rate limit por IP.

## 2 · Exportación CSV (RF-025)

`GET /api/v1/proyectos/exportacion` — solo administrador, mismos filtros.

- **Inyección de fórmulas**: un título que empiece por `=`, `+`, `-` o `@` se
  ejecuta al abrir en Excel. Antepone un apóstrofo. Es vulnerabilidad, no
  formato.
- **Codificación**: UTF-8 **con BOM** y separador `;`. Sin BOM, Excel en español
  corrompe las tildes.
- **Memoria**: streaming paginado. Con 10.000 proyectos, construirlo en una
  cadena tumba el servidor.

Registra quién exportó y con qué filtros: es un volcado de datos personales.

## 3 · Aprobación de cuentas de profesor

`POST /api/v1/cuentas/{id}/aprobacion` — administrador.
`UserEntity.aprobarCuenta` y `rechazarCuenta` ya existen y ya impiden resolver
dos veces. Úsalos. Hoy una cuenta pendiente solo se aprueba tocando la base a
mano.

## 4 · Frontend del repositorio

`/repositorio`, **fuera del shell autenticado**, con encabezado propio ligero y
enlace a acceder. Es la cara pública: debe verse tan cuidada como el panel.
Aplica `DISENO.md` completo.

## Verificación

Un anónimo no ve borradores ni aprobados sin publicar — compruébalo con `curl`.
Un adjunto privado da 404 en la ruta pública. El CSV con un título que empieza
por `=` sale escapado y abre bien en Excel con tildes. Ninguna respuesta
pública contiene correos. Aprobar un profesor le permite entrar; antes, no.

---

# 1.H · Buscador universal y filtros — JESÚS

## 1 · Búsqueda — backend

`GET /api/v1/busqueda?q=...` autenticado, más variante pública acotada.

**Indexa todo y devuelve resultados tipados**: proyectos, universidades,
facultades, asignaturas, grupos, autores y municipios, cada uno diciendo de qué
tipo es. Agrupado por tipo, con conteo y máximo por grupo para que uno no ahogue
a los demás.

**Texto completo de PostgreSQL**, no `LIKE '%...%'`: un comodín inicial no usa
índice. Columna `tsvector` generada con índice GIN, configuración en **español**
y `unaccent` —nadie escribe tildes en un buscador—. Ranking por relevancia. Las
consultas pasan por `plainto_tsquery` o `websearch_to_tsquery`, **jamás**
concatenadas. Investiga en la documentación de PostgreSQL 16 cómo combinar
columna generada, `unaccent` y GIN: algunas formas no son inmutables y no se
pueden indexar.

**La búsqueda nunca revela lo que el usuario no puede ver.** Un autor solo
encuentra lo suyo más lo publicado; el anónimo solo lo publicado; el
administrador todo. El filtro va **dentro de la consulta**: filtrar en memoria
es una fuga de información con paginación.

`GET /api/v1/busqueda/sugerencias` — respuesta mínima, límite bajo, rate limit:
se llama a cada tecla.

## 2 · Filtros dinámicos del panel

`/dashboard/resumen` acepta universidad, facultad, asignatura, grupo, categoría,
tipo, año, departamento, municipio y rango de fechas. **Todas las cifras se
recalculan**; mismo contrato de respuesta. Devuelve además cuántos resultados
daría cada valor de filtro: uno que lleva a cero debe verse antes de pulsarlo.

Es la consulta más solicitada del sistema. Índices compuestos donde haga falta y
`EXPLAIN` sobre datos realistas. Si tarda más de 200 ms con 10.000 proyectos, no
está lista. **Mídelo.**

## 3 · Buscador de la cabecera

El campo ya existe. Conéctalo con el diseño acordado en `DISENO.md`: **nombre en
negrita** arriba y debajo, más pequeño, **su padre en la taxonomía** —asignatura
muestra su facultad, grupo su asignatura—. Ese segundo renglón es lo que
desambigua cuando hay veinte «Grupo 2».

- Retardo suficiente para no disparar una petición por tecla, y **cancelación de
  la anterior**: si no, llega una respuesta vieja después de una nueva y el
  resultado parpadea al valor equivocado.
- Icono y etiqueta por tipo.
- **Teclado completo**: flechas, Enter, Escape. `Ctrl+K` ya está anunciado en la
  interfaz; haz que funcione.
- El texto del usuario se resalta **sin `innerHTML`**.

## 4 · Filtros del panel

Bajo el flujo de proyectos. Cascada de la taxonomía con los dos grados de
selección de `DISENO.md §4` —ruta en gris, actual en azul—. Filtros activos como
fichas retirables. Al cambiar, el panel se actualiza **sin saltos de
maquetación**: reserva el espacio en vez de colapsar. Los filtros van en la URL:
un panel filtrado debe poder compartirse y sobrevivir a una recarga.

---

# 2.A · Motor de análisis por IA — ANA KARINA

**Investiga en la web** los métodos vigentes de análisis documental con modelos
de lenguaje: troceado con solapamiento, síntesis jerárquica, salida estructurada
forzada por esquema y mitigación de invención. Trae solo métodos con respaldo y
di cuál elegiste y por qué.

## El método

Se extrae texto de los adjuntos, se trocea, se analiza cada bloque y se
sintetiza una valoración conjunta. **El insumo es la ficha estructurada más el
texto**, no solo el documento: la ficha manda, el documento complementa
(Planeación §7.4).

Las seis dimensiones de la rúbrica (Planeación §8.2): claridad del
planteamiento; coherencia entre problema, objetivos y metodología; rigor
metodológico; viabilidad; impacto y pertinencia regional; completitud.

**La regla que no se negocia: el análisis no inventa.** Si una sección falta, la
salida dice que falta; no la imagina. Un análisis que inventa es peor que no
tenerlo, porque el ingeniero confía en él.

## Extracción, y es contenido hostil

Límite de tamaño, de páginas y de tiempo por documento. Un comprimido puede ser
una **bomba de descompresión**: valida la relación entre comprimido y
descomprimido, el número de entradas y la profundidad, y rechaza rutas con `..`
o absolutas. Los PDF traen contenido activo: procesa sin resolver nada externo.
La extracción corre aislada del hilo de la petición. Cachea el texto: reanalizar
no debe reprocesar.

## Salida y proveedor

Salida **estructurada con esquema estricto**, por dimensión: valoración,
hallazgos, recomendaciones accionables y confianza, **citando de dónde salió
cada observación**. Sin trazabilidad no es auditable. Se guarda en
`project_analyses.result_json`, que ya es JSONB. Si el modelo devuelve algo que
no encaja, se reintenta con límite y luego se marca como fallido: **nunca** se
guarda una salida a medias como válida.

Define un **puerto** `MotorDeAnalisis` con su adaptador, como se hizo con
`AlmacenamientoObjetos`. Configuración tipada, sin credenciales en el
repositorio, adaptador de pruebas determinista para que la suite corra sin
llamar a nadie ni gastar dinero. Registra unidades, duración, modelo y versión
del prompt. Reintentos con espera creciente y cortafuegos si el proveedor falla
sostenidamente. **El texto del proyecto es dato del usuario: no lo registres
completo en los logs.**

## Los tres modos

- **Automático**: decide y encola la notificación. La decisión queda marcada
  como automática en `project_status_history` y `project_reviews` — una decisión
  automática y una humana **nunca** deben ser indistinguibles en la auditoría.
- **Semiautomático**: entrega el análisis **completo** y el ingeniero **edita
  sobre el resultado** antes de decidir. Se descartó detenerlo a mitad. La
  edición **se guarda junto al original**, no lo sobrescribe: es la única forma
  de medir si el modelo mejora.
- **Manual**: IA desactivada.

Configuración global, anulable por facultad. El análisis es lento: **asíncrono**,
lanzamiento con 202 y estado consultable.

## Verificación

La suite corre **sin** llamar a ningún proveedor. Una salida que no cumple el
esquema no se guarda. Un documento sin una sección produce «ausente», no
contenido inventado. Una bomba de descompresión se rechaza sin agotar memoria.
En semiautomático el original queda recuperable. Una decisión automática se
distingue de una humana. Sin clave configurada, el sistema arranca y reporta el
análisis deshabilitado.

---

# 2.B · Revisión asistida, SMTP y papelera — JESÚS

## 1 · Panel de revisión asistida

Amplía el modal de revisión. Es donde el ingeniero convive con la IA, y el
diseño decide si confía en ella o la ignora.

- Las seis dimensiones, legibles como documento, no como volcado.
- **Cada observación enlaza a su origen** —campo de la ficha o fragmento—. Sin
  eso el ingeniero no puede verificar y acaba aceptando a ciegas o descartando
  todo.
- El nivel de confianza se comunica: una valoración dudosa no puede verse igual
  que una firme.
- Lo que la IA marca como **ausente** se distingue de lo que valora mal. No son
  lo mismo.
- En semiautomático, edición en línea con lo editado **marcado como intervenido
  por humano**, el original visible y reversible.
- Estados: en curso con progreso real, completado, fallido con motivo y
  reintento, deshabilitado si no hay proveedor. Un análisis tarda un minuto: la
  espera debe ser informativa, no un girador anónimo.

Configuración del modo en `/admin/configuracion/analisis`, con explicación
honesta de qué implica cada uno —sobre todo el automático, que decide sin
intervención y envía correos—. Cambiarlo exige reautenticación.

## 2 · Correo SMTP

Puerto `ServicioDeCorreo` con adaptador real y de pruebas. Configuración
tipada, sin credenciales en el repositorio.

- Las notificaciones se **encolan** en `notifications`, no se envían dentro de
  la transacción de la decisión: si el correo falla, la decisión no puede
  deshacerse por eso.
- Un despachador procesa con reintentos y espera creciente, guardando estado,
  intentos, último error y próximo intento. **Extiende la tabla**: hoy no tiene
  esas columnas y no soporta el reintento que describe UC-03.
- Plantillas: aprobado, rechazado, devuelto con observaciones, publicado, cuenta
  de profesor aprobada. En español claro; un autor rechazado debe entender **por
  qué** y qué hacer.
- Sin credenciales, el sistema arranca, encola y reporta el envío como no
  disponible.
- Nunca registres el cuerpo ni las direcciones completas en los logs. Cuidado
  con la inyección de cabeceras: los datos del usuario no se interpolan crudos
  en asunto ni destinatario.

## 3 · Papelera temporal

Un proyecto rechazado no desaparece: pasa a papelera con retención de **10 días**,
configurable. Endpoints de administrador para listar, restaurar y purgar.
Restaurar devuelve al estado anterior y lo registra como cualquier transición.
Al vencer pasa a `archivado`: **nunca se borra físicamente** (RN-007). Proceso
programado con registro de lo que hizo. El autor ve el tiempo restante.

Pantalla `/admin/papelera` ordenada por lo que está más cerca de vencer.

---

# 2.C · Notificaciones dentro del sistema — ANA KARINA

La campana de la cabecera no tiene nada detrás. **Cada rol recibe las suyas y
solo las suyas.**

| Rol | Qué recibe |
|---|---|
| Autor | cambios de estado de sus proyectos, observaciones nuevas, aviso de plazo |
| Administrador | proyectos que entran a la bandeja, lo que lleva esperando demasiado |
| Nivel superior | además, decisiones susceptibles de reversión y cuentas pendientes |

- Tabla propia con destinatario, tipo, referencia, leída y fecha.
- `GET /api/v1/notificaciones` paginado — **solo las del usuario autenticado**,
  filtrado en la consulta. Una notificación ajena es una fuga: responde 404.
- Marcar como leída, individual y en bloque.
- Se generan como **efecto de las transiciones que ya existen**, dentro de la
  misma transacción que el cambio de estado. Si la transición se deshace, la
  notificación no debe quedar huérfana.
- No dupliques con el correo: son canales distintos del mismo hecho.

En el frontend, la campana muestra el conteo real —**nada de estado inventado**:
si no hay dato, no se pinta el punto— y un panel con las notificaciones,
agrupadas y con enlace al proyecto.

---

# 3 · Mapa territorial 3D — JESÚS

**Investiga en la web antes de decidir la tecnología.** Compara al menos
MapLibre GL JS con terreno 3D, CesiumJS y deck.gl: peso, calidad del relieve,
licencia, coste de las teselas y encaje con Angular. **Justifica con datos.**

Restricción que manda: la fuente de teselas y elevación va **configurada, no
incrustada**. Debe funcionar en local con una fuente gratuita y permitir cambiar
a un proveedor de pago cambiando configuración. Cableado, no conectado.

**El terreno.** Caribe colombiano con relieve real y exageración ajustada para
que la Sierra Nevada se lea sin caricaturizar lo plano. Movimiento de cámara
suave.

**Los marcadores.** Cada proyecto publicado en su municipio, **palpitando** como
una notificación pendiente —perceptible pero no molesto: nadie trabaja con la
pantalla latiendo—. Color por estado con los tokens `--dato-*`, para que la
barra del panel y el mapa hablen el mismo idioma. **Agrupados** cuando varios
caen en el mismo municipio, separándose al acercar; sin eso Santa Marta será una
mancha. **Respeta `prefers-reduced-motion`**: si el usuario pidió menos
movimiento, el marcador se distingue sin latir.

**El panel de detalle.** Fotografía de la zona arriba, y debajo los datos en
scroll: título, código, autor, grupo académico, categoría, estado, fechas,
resumen, objetivos, impacto, ubicación y adjuntos públicos. **Cada dato con su
icono**, como la ficha de un local en un buscador de mapas pero con nuestra
estética: trazo 1.5, bordes finos, poca masa de color. En pantalla estrecha, hoja
inferior deslizable, no un modal que tape el mapa.

**Backend.** `GET /api/v1/mapa/proyectos` devuelve solo lo necesario para
pintar: identificador, código, título corto, estado, coordenadas y categoría. El
detalle se pide aparte. Agregación por municipio con `GROUP BY`, nunca en el
cliente. Filtrado por permisos dentro de la consulta: el anónimo solo ve
publicados.

**Rendimiento**, que es donde esto se cae. Carga **diferida**: el mapa no entra
en el paquete inicial —mídelo antes y después—. Con 500 marcadores debe seguir
fluido; mídelo con datos reales, no con diez puntos. **Libera el contexto al
destruir el componente**: un mapa 3D que no se destruye bien filtra memoria de
la tarjeta gráfica y degrada la sesión entera. Navega al mapa y sal diez veces
comprobando la memoria.

---

# 4 · Landing 3D — última, y aún por decidir

No se planifica hasta cerrar todo lo anterior. Acordado: el diseño, estructura,
cabecera, pie, botones y textos los hace Claude; la parte 3D —imagen, modelado,
animación— se encarga aparte y se integra. Fondo animado suave, scroll acotado,
espacio reservado para el logotipo, paleta blanca y azul del sistema.

---

# 5 · Panel de proyectos — reparto del 11-ago-2026

El encargo completo, con el porqué de cada decisión, está en
`DECISIONES_PENDIENTES.md`: el bloque 1 es la pantalla, el 2 explica por qué la
columna del análisis entra vacía a propósito, y el 4 por qué la región es una
tabla. **Léelos antes que este archivo**; aquí solo está el reparto.

| Frente | Quién | Estado |
|---|---|---|
| Frontend de la pantalla | **Ana Karina** | Cerrado |
| Backend del catálogo | **Jesús** | El catálogo está cerrado; ver 5.B |

> **Roles intercambiados el 11-ago, por la noche.** Al principio del bloque iban al
> revés. Lo que ya está construido no cambia de manos: el backend del catálogo se
> entrega hecho y lo que queda de backend pasa a Jesús.

## 5.A frontend · La pantalla — ANA KARINA

Trabajas en `C:\banco_proyectos`. Antes de escribir una línea: `git pull origin
main` y lee `AGENTS.md`, `DISENO.md`, `DECISIONES_PENDIENTES.md` y
`ESTADO_DEL_PROYECTO.md`.

**Invoca las dos skills de diseño, `frontend-design` y `ui-ux-pro-max`, antes de
maquetar.** No es opcional y no es una de las dos: son ambas, siempre.

### Qué construyes

La pantalla `/admin/proyectos`, hoy un marcador de posición: la ruta carga
`SeccionPendiente` en `app.routes.ts` y hay que sustituirla por el componente
nuevo. Es una pantalla de primer nivel para administradores y nivel superior.

Disposición, dos tercios y un tercio:

    ┌──────────────────────────────────────────────────────────────┐
    │  buscador — ya existe en la barra superior, no lo dupliques   │
    ├──────────────────────────────────────────────────────────────┤
    │  filtros en una fila: categoría · año · fecha de carga · zona │
    ├────────────────────────────────────┬─────────────────────────┤
    │  catálogo de tarjetas en rejilla   │  ficha vertical del     │
    │  con desplazamiento PROPIO         │  proyecto elegido       │
    │  ~4 columnas visibles              │  (análisis, ver abajo)  │
    │  ~2/3 del ancho                    │  ~1/3 del ancho         │
    └────────────────────────────────────┴─────────────────────────┘

El catálogo se desplaza por dentro, no la página entera: los filtros y la ficha
de la derecha tienen que seguir a la vista mientras se recorre el catálogo.

### La tarjeta

Reutiliza la del panel de control tal cual: `.proyecto-reciente.tarjeta-interactiva`
en `features/admin/panel/panel-admin.html` y su SCSS. Esa tarjeta es ya el patrón
de todo el sistema y **no se rediseña por pantalla**. Si necesitas que viva en dos
sitios, extrae el componente compartido; no la copies, o las dos versiones
divergirán.

Ojo con la superficie pulsable: la tarjeta entera abre el proyecto, sin flecha
terminal (regla de `DISENO.md`). Aquí además tiene que **seleccionar** para
alimentar la columna derecha, así que decide y documenta qué hace la pulsación y
qué abre el detalle; que no queden dos acciones compitiendo en la misma
superficie.

### Los filtros

Cuatro. No añadas un quinto «porque cabe».

| Filtro | Parámetro de la API |
|---|---|
| Categoría | `categoriaId` (usa `CatalogosService`) |
| Año | `ano` |
| Fecha de carga | `cargadoDesde`, instante ISO |
| Zona | `regionId` / `departamentoId` / `municipioId` |

`cargadoDesde` es un instante que calcula el navegador a partir del rango elegido
(«últimos 30 días», etc.). Se resuelve en el cliente a propósito: el servidor no
puede saber en qué huso está quien mira.

**La zona es un acordeón de tres niveles**: región → departamento → municipio.
Las seis regiones se enseñan todas; solo el Caribe está habilitada y las otras
cinco salen visibles y **deshabilitadas**, con el atributo `disabled` de verdad,
no solo grises. Al elegir región se despliegan sus departamentos, y al elegir
departamento sus municipios. El nivel más fino manda.

Datos ya listos: `core/data/territorio.service.ts`, método `regiones()`. Devuelve
el árbol entero de una vez y lo guarda, así que abrir una rama no va a la red.

    GET /api/v1/geo/territorio
    { regiones: [ { id, nombre, clave, habilitada,
                    departamentos: [ { id, nombre, codigoDane,
                                       municipios: [ { id, nombre, codigoDane } ] } ] } ] }

Una región cerrada llega con `habilitada: false` y sin departamentos.

### El catálogo

    GET /api/v1/proyectos?categoriaId&ano&cargadoDesde&regionId&departamentoId
        &municipioId&estado&texto&page&size

Devuelve una página de `ProyectoDeCatalogoResponse`, con los nombres ya
resueltos. Los campos coinciden a propósito con los del resumen del panel de
control, para que la tarjeta se reutilice sin traducir nada:

    { content: [ { id, codigo, titulo, ano, categoria,
                   ubicacion: { departamento, municipio },
                   estado,
                   autor: { id, nombre, tipoAutor },
                   creadoEl, recibidoEl } ],
      page: { size, number, totalElements, totalPages } }

`ano`, `categoria`, `ubicacion` y `autor.nombre` pueden llegar **nulos** en un
proyecto a medio llenar, y es correcto: el catálogo tiene que enseñar también lo
incompleto, que es lo que un administrador más necesita encontrar. Trata el hueco
como un estado de la tarjeta, **no lo rellenes con un valor inventado ni lo
deduzcas de otro campo**.

### La columna derecha

Es el resumen del análisis estadístico por IA de cada proyecto. **Ese análisis no
existe todavía**, ni en backend ni en base de datos, así que la columna entra
maquetada y rotulada como en construcción. Nada de métricas de ejemplo, ni de
rellenarla con fechas del flujo o metadatos: eso ya está en el resto del sistema
y no es lo que se quiere medir, que es el impacto del proyecto.

Textos, para que no se inventen dos versiones:

- Sin proyecto elegido: «Elige un proyecto del catálogo para ver su análisis.»
- Con proyecto elegido: cabecera con **nombre del proyecto y año**, y debajo el
  aviso: «El análisis estadístico de este proyecto está en construcción. Aquí irá
  lo más importante de sus métricas de impacto, de lectura rápida. Es la versión
  corta del tablero completo.»

Que la maqueta tenga la forma que tendrá: cabecera de ficha, y el espacio del
resumen reservado y reconocible. La demostración debe enseñar dónde va, no fingir
que ya está.

### Reglas de la casa

- Sistema de diseño **congelado**: tokens de `_tokens.scss`, componente `Icono`
  propio, **sin librerías visuales externas**. Hover gris `--ink-50`, selección
  azul `--azul-100` plano, sin degradados, sin píldoras, `--area-tactil: 44px`.
- Angular 21: standalone, signals, `computed`, `OnPush`, `@if` / `@for`.
- Suelo de calidad: responsive hasta móvil —en pantalla estrecha la columna del
  análisis va debajo o en hoja, no en una franja inútil—, foco de teclado visible
  y `prefers-reduced-motion` respetado.
- Verifica ejecutando: `npm test` y `npx ng build --configuration production`.
- Commits en español, imperativo, **sin `Co-Authored-By` ni referencia a ningún
  asistente**. **Nunca `git add -A`**: hay trabajo en paralelo sin terminar en el
  árbol; añade archivo por archivo.
- No hagas push salvo que te lo pidan.

## 5.B backend · El catálogo — JESÚS

Ya hecho y subido (`ac11b6b`): tabla `regions` con las seis regiones y solo el
Caribe habilitada, `departments.region_id`, el árbol `GET /api/v1/geo/territorio`,
y los filtros `ano`, `cargadoDesde`, `regionId`, `departamentoId` y `municipioId`
en `GET /api/v1/proyectos`, agrupados en `FiltroDeCatalogo`.

Hecho también, y ya no bloquea la tarjeta: el listado devuelve
`ProyectoDeCatalogoResponse` con categoría, autor, ubicación y año resueltos en
una sola consulta con cruces, al modo de la bandeja de validación. `V18` se aplicó
contra PostgreSQL de verdad y las pruebas del árbol y de los tres niveles de zona
están en verde.

Lo que falta, en orden:

1. **La clase del análisis por IA** persistida por proyecto, y su vista resumida,
   que es lo que llenará la columna derecha del panel. Es la pieza grande y está
   descrita en el bloque 2 de `DECISIONES_PENDIENTES.md`.
2. **Gestión de regiones**: habilitar y deshabilitar las que ya están sembradas.
   El modelo ya lo soporta; falta la pantalla y su endpoint.
3. Ordenar el catálogo por más de un criterio, si la pantalla lo pide: hoy sale
   siempre de la carga más reciente a la más antigua.

---

# 6 · Validación en dos pasos — reparto del 11-ago-2026

**El fallo que lo origina.** `revision.html` enlaza a `/admin/proyectos/:id` para
abrir un proyecto y validarlo. Esa ruta pertenece a la sección Proyectos —lleva
`kicker: 'Gestión', titulo: 'Detalle del proyecto'`—, así que al validar la pestaña
salta de sitio. Con el panel de proyectos en construcción, además, dos pantallas se
pelean por la misma ruta.

**Lo que se decidió**, con el criterio de cómo lo resuelven los repositorios
institucionales y los sistemas de aprobación por niveles:

| Decisión | Por qué |
|---|---|
| **Paso 1: parámetros generales. Paso 2: ODS.** | No tiene sentido evaluar la contribución a los ODS de un proyecto que puede no pasar el filtro general. |
| **El proyecto no queda validado hasta que pasen los dos pasos, y ese estado se deriva.** | Es el modelo de DSpace: el flujo es una cadena de pasos y el ítem se archiva solo al completar el último. Si el estado fuera una columna que alguien marca, tarde o temprano diría «validado» con un paso sin hacer. |
| **Cada paso guarda su propio registro**: revisor, fecha, decisión y si se apoyó en la IA. | Trazabilidad auditable, y es lo que alimentará el apartado de registro que viene después. |
| **El paso 2 se bloquea hasta aprobar el 1; hacia atrás nunca se bloquea.** | Un stepper lineal es el patrón indicado cuando el orden importa. Aquí importa: si el paso 1 se rechaza, validar los ODS habría sido trabajo tirado. El paso 1 aprobado debe poder revisarse en solo lectura. |
| **El orden lo impone el servidor, no la pantalla.** | La pantalla deshabilita el botón; el backend responde 409 a aprobar los ODS sin el paso general aprobado. Un bloqueo que solo vive en el cliente no es un bloqueo. |
| **Validar a medias es válido y queda registrado.** | Quien retome entra directo al paso 2. Era la intuición de Ana Karina y coincide con el patrón. |
| **El modelo no asume que la misma persona haga los dos pasos.** | En estos sistemas cada paso puede tener su revisor. No se expone todavía, pero no se cierra. |

Referencias consultadas el 11-ago-2026: flujo configurable de DSpace
(`wiki.lyrasis.org`, versiones 7.x y 9.x), patrones de stepper lineal y de cadenas
de aprobación multipaso.

## CERRADO 6.A frontend · El flujo de dos pasos — ANA KARINA

Además del panel de proyectos (bloque 5.A), dos cosas:

**Sacar la validación de la pestaña de Proyectos.** La validación ocurre dentro de
su propia sección: ruta bajo `/admin/validacion/...`, con el kicker y el título de
Validación, y la barra lateral marcada en Validación mientras se valida.

**El flujo de dos pasos.**

    ┌───────────────────────────────────────────────────────────┐
    │  ① Parámetros generales  ──▶  ② Contribución a los ODS     │
    │     (en curso)                  (bloqueado)                │
    ├───────────────────────────────────────────────────────────┤
    │   contenido del paso actual                                │
    └───────────────────────────────────────────────────────────┘

- Al abrir se entra **siempre en el paso 1**.
- Los dos pasos se ven arriba desde el principio: hay que saber que existe un paso
  2 antes de terminar el 1.
- El paso 2 va con `disabled` de verdad y un texto que diga **por qué** está
  bloqueado, no solo en gris. Actual, completado y bloqueado se distinguen sin
  depender solo del color.
- Cada paso conserva la lógica de validación que ya existe —asistida por IA o
  manual, según elija quien valida—. No se inventa una nueva.
- La pantalla nunca declara el proyecto validado: ese estado lo calcula el backend.
- Stepper navegable con teclado, foco visible, y `prefers-reduced-motion`
  respetado en la transición entre pasos.

**Dependencia:** el bloqueo del paso 2 se gobierna con el estado del paso 1 que
expone el backend. Si el backend va por detrás, maquetar contra el contrato y leer
ese dato, en vez de esperar.

## 6.B backend · El estado derivado — JESÚS

1. Leer `project_reviews` y `project_sdg_validation_events` /
   `project_sdg_validation_results` y confirmar qué guarda cada una: revisor, fecha,
   decisión y si fue asistida por IA. Las dos mitades ya existen separadas.
2. **El estado global del proyecto se calcula a partir de los dos pasos**, nunca se
   pone a mano.
3. **El orden se impone en el servidor**: aprobar los ODS sin el paso general
   aprobado responde 409.
4. **Rechazar el paso 1 devuelve el proyecto al autor** y cierra el paso 2.
5. Cada paso deja su registro independiente, sin asumir un único revisor.

Pendiente aparte, ya descrito en el bloque 5.B: la clase del análisis por IA y la
gestión de regiones.

**Dos guardianes que muerden al tocar el esquema:** uno enumera todas las tablas
—una tabla nueva hay que declararla ahí— y otro exige que **toda clave foránea
borre con RESTRICT**. Los dos aparecieron la noche del 11-ago.

---

# 7 · Marcadores del mapa territorial — JESÚS

> **Cerrado el 12-ago.** Las dos preguntas que llevaba abiertas ya están
> respondidas y escritas abajo como decisiones: el contador **sustituye** a los
> puntos con el mapa alejado, y la ficha pública **sí** declara los ODS, solo los
> validados. No hay nada que consultar antes de empezar.
>
> **Reparto acordado el 13-ago: de este bloque te quedan el 3, el 4 y el 5.**
> El acceso de estudiantes y profesores está hecho (`4bbab5a`), y el contador y
> la gota los cerraste tú el 13-ago. Lo que sigue de esas dos —la **agregación
> hexagonal progresiva**, con celdas que se subdividen al acercar y una sola gota
> por celda— va en un encargo aparte, sobre las capas del mapa y el backend.
>
> El reparto está hecho así para que **ningún frente escriba en el archivo del
> otro**: tus tres apartados son el panel lateral, el componente de ficha pública
> y el repositorio; ninguno toca las capas del mapa. Dos manos sobre esas capas ya
> dejaron `main` sin compilar una vez.

| Apartado | Estado |
|---|---|
| Acceso de estudiantes y profesores | **Hecho**, `4bbab5a` |
| 1 · Contador por departamento al abrir | **Hecho y verificado**, 13-ago |
| 2 · Marcador en gota invertida | **Hecho y verificado**, 13-ago |
| 3 · Ficha de la derecha reducida | **Hecha**, 14-ago |
| 4 · Lista bajo el mapa, atada al filtrado | **Hecha**, 14-ago — con la ficha compartida, ya no copiada |
| 5 · ODS en la ficha pública | **Hecho**, 14-ago — solo contribución validada |

Trabajas en `C:\banco_proyectos`. `git pull origin main` y lee `AGENTS.md`,
`DISENO.md` y `DECISIONES_PENDIENTES.md` antes de tocar nada.

**Invoca las dos skills de diseño, `frontend-design` y `ui-ux-pro-max`.** Ambas,
siempre. Sistema de diseño congelado: tokens de `_tokens.scss`, componente
`Icono` propio, sin librerías visuales externas.

## Lo que ya está hecho, no lo rehagas

El mapa está abierto a estudiantes y profesores desde el commit `4bbab5a`: entra
en su panel bajo Difusión, en `/autor/mapa`, con el mismo componente que usa el
administrador. Es de consulta y no hubo que retirar nada, porque hoy el mapa no
tiene ninguna acción que modifique. Cuando el administrador tenga cambios sobre
él —sin decidir todavía— habrá que decidir a la vez qué se ofrece a cada rol.

**Sin comprobar, y conviene que sea lo primero que mires:** que el backend
autorice a un autor en los endpoints del mapa. La configuración es pública, pero
`/mapa/proyectos` y los indicadores exigen sesión y filtran por alcance
territorial. Si con una cuenta de estudiante sale el estado de error, es un 403 y
es backend, no interfaz.

## 1 · El contador debe salir al abrir, sin acercar

Hoy el número de proyectos solo aparece al acercarse, porque los puntos se
**agrupan** y el número pertenece al grupo: sin grupo no hay número. Al zoom
inicial —el Caribe entero— no hay grupos formados y el mapa se ve mudo.

Hace falta un conteo **por departamento** dibujado desde el primer momento sobre
su centroide, y que el agrupamiento tome el relevo al bajar de nivel. Los cortes
de zoom y las capas están en `features/mapa/capas-mapa.ts` y
`features/mapa/mapa-territorial.ts`.

**Decidido el 12-ago:** el contador por departamento va **en lugar de** los
puntos de cada proyecto mientras el mapa está alejado, no además de ellos. Al
bajar de nivel se cambian los papeles: desaparece el conteo del departamento y
aparecen los proyectos.

Es un relevo, no dos capas encendidas a la vez. Ochocientos puntos amontonados
sobre el Caribe entero no dicen nada —son una mancha— y sumarles el número encima
solo tapa el territorio. Cuida que el corte de zoom sea **uno solo** para las dos
capas: si cada una tuviera el suyo, habría un tramo con las dos o con ninguna.

## 2 · El marcador, en forma de gota invertida

El número va dentro de un marcador con la punta hacia abajo —una ojiva gótica al
revés—, no en el círculo actual. Es la capa de símbolo: un icono con la punta
abajo y el número encima.

Cuidado con el anclaje: un marcador con punta señala **el punto exacto**, así que
su ancla va en la punta y no en el centro, o el conteo quedará desplazado
respecto al territorio que cuenta.

## Cómo se verifica esto, que no es como el resto

**En este mapa los fallos no salen por consola.** El worker de MapLibre pidiendo
una ruta que devolvía 404 dejó la portada sin cartografía y ni la pantalla ni la
consola dijeron nada; solo se vio preguntándole al mapa si sus fuentes llegaron a
teselar. Por eso existe el arnés:

    node scripts/capturas-mapa.mjs

Corre un Chromium de verdad, consulta las capas con `queryRenderedFeatures` y
deja capturas e informe. **Da por bueno el trabajo solo con sus capturas
delante**, no con la compilación en verde: aquí compilar no prueba nada.

Además: `npm test` y `npx ng build --configuration production`.

Commits en español, imperativo, **sin `Co-Authored-By` ni referencia a ningún
asistente**. **Nunca `git add -A`**: hay trabajo en paralelo en el árbol.

## 3 · La ficha del proyecto en el mapa dice demasiado

Al elegir un proyecto de la lista, la columna derecha despliega la ficha entera
—estado, autoría, el resumen completo, categoría…— dentro de una columna
estrecha y con desplazamiento propio. Ahí sobra información: esa columna es para
**reconocer** el proyecto elegido, no para leerlo.

Déjala en lo mínimo que identifica: título, autoría con año, ubicación y estado.
El resumen largo no cabe en esa anchura sin convertirse en un muro.

## 4 · Debajo, las fichas como en el repositorio público

Bajo el mapa va una lista con **la misma ficha que usa el repositorio público**
—la fila con el documento a la izquierda, la ubicación, las etiquetas, el título,
el arranque del resumen y la autoría con el año—. Es la pieza que ya existe y que
la gente reconoce; no se rediseña otra para esta pantalla.

**La lista obedece al filtrado del mapa**, y esto no es un detalle: enseña lo
mismo que el mapa está enseñando en ese momento. Al entrar en un departamento,
la lista queda recortada a ese departamento; al filtrar por estado, categoría o
ODS, la lista se recorta igual. Si fuera una lista suelta, el mapa diría cinco
proyectos y debajo aparecerían cuarenta, y nadie sabría cuál de las dos miente.

Sale de la misma consulta que alimenta los marcadores, no de una petición aparte
con sus propios filtros: dos consultas con dos recortes acaban discrepando en
cuanto alguien toque uno de los dos.

Si hay que extraerla para reutilizarla, extráela como componente compartido en
vez de copiarla: dos copias de una ficha divergen a las dos semanas.

## 5 · Los ODS en la ficha pública, si se decide que sí

**Decidido el 12-ago: sí, y solo la contribución validada.** La ficha del
repositorio público declara a qué ODS contribuye el proyecto, de forma **global**
—en el repositorio entero, no solo bajo el mapa—. El dato ya existe: el panel del
mapa lo enseña como «Contribución ODS validada», con el número y el color de cada
objetivo.

Dos avisos si se aprueba:

- Enseña **solo la contribución validada**, nunca la declarada sin validar. Una
  cosa es lo que el autor dice y otra lo que la revisión confirmó, y en la cara
  pública mezclarlas sería publicar como cierto algo que aún no lo es.
- Los ODS tienen color oficial por objetivo y ya está resuelto en el sistema.
  Reutilízalo; no inventes una paleta nueva para esta ficha.

---

# 8 · Borradores explícitos y Configuraciones — CODEX

> ## ⚠ Leer esto antes que el resto del bloque — al 13-ago, tarde
>
> **Buena parte de este encargo ya está hecha y el resto cambió de sitio.** No lo
> ejecutes tal cual: duplicarías pantallas que existen.
>
> | Lo que pedía el bloque | Cómo está ahora |
> | --- | --- |
> | Límite de borradores por cuenta y `GET /mios/cupo` | **Hecho** (bloque 9.A) |
> | Bandeja de borradores **en Configuraciones** | **Descartado.** Vive en `/autor/panel`, tras el conmutador deslizante «Mis proyectos ⇄ Borradores» (bloque 9.B). Ponerla también en Configuraciones sería la duplicación que el propio bloque advertía |
> | «Paso N de 5» y «guardado hace…» en la bandeja | **Hecho** (bloque 9.C): el paso se guarda en `projects.draft_step` y el borrador se reabre donde se dejó |
>
> **Lo que sigue vivo de este bloque:** el botón explícito «Guardar como
> borrador» en el paso 5 y la tuerca de Configuraciones —que ya no lleva
> bandeja: le quedan las preferencias de la cuenta, que están por definir—.

> **Antes de escribir nada, invoca las dos skills: `frontend-design` y
> `ui-ux-pro-max`.** Las dos, y se toma **lo mejor de cada una**, no lo que cada
> una diga por defecto. Cuando discrepen se elige de forma explícita y se
> escribe por qué. Si combinarlas rompe la armonía —una decisión buena que no
> pega con la anterior—, **se usa una sola y punto**: un resultado coherente vale
> más que dos aciertos sueltos que no casan.
>
> `ui-ux-pro-max` vive en `C:\Users\jesus\.codex\skills\ui-ux-pro-max`. Su
> buscador se invoca así:
>
> ```
> python "C:/Users/jesus/.codex/skills/ui-ux-pro-max/scripts/search.py" "<consulta>" --domain ux
> ```
>
> Lee además `DISENO.md` **entero** —§0 incluye el encargo permanente de aplicar
> todas las leyes del diseño de interfaz— y `AGENTS.md` §11.

## Estado real, comprobado en el código el 13-ago

No te fíes del encargo: la mitad ya está hecha.

| Cosa | Estado |
| --- | --- |
| El borrador se guarda **en el servidor**, ligado a la cuenta | **Ya está.** `POST /api/v1/proyectos` (`ProyectoController:74`) crea el borrador en cuanto se elige grupo en el paso 1 |
| Autoguardado | **Ya está.** `guardarAhora()` con `RETARDO_AUTOGUARDADO_MS = 1200`, más copia local y resolución de conflicto si cambió en otra sesión |
| Leyenda honesta del guardado | **Ya está.** `leyendaGuardado()` nunca dice «guardado» si no lo está |
| Lista de los proyectos propios con su estado | **Ya está.** `/autor/panel` «Mis proyectos», con `app-estado-badge` |
| Botón explícito «Guardar como borrador» | **Falta** |
| Límite de borradores por cuenta | **Falta** |
| Configuraciones (tuerca junto a la campana) | **Falta.** El icono `configuracion` ya existe en el catálogo; no dibujes uno nuevo |

**No rehagas el guardado.** Lo que falta es la **salida explícita**, no el
mecanismo.

## 1 · Backend — límite de borradores por cuenta

- `MAXIMO_DE_BORRADORES = 30`, constante con nombre, al lado de
  `MAXIMO_DE_PROPUESTAS_PENDIENTES = 3` en `ProyectoService`.
- **Son dos límites distintos y no se mezclan.** El de 3 (RN-012) cuenta
  `ProjectStatus.pendientesDeDecision()` y se queda como está. El nuevo cuenta
  **solo `BORRADOR`**. Redactar es gratis; ocupar la cola del administrador, no.
- Se comprueba **en el servicio**, dentro de `crearBorrador`, no en el
  controlador y desde luego no en la interfaz. Cerrado por defecto.
- El conteo es del **autor autenticado** (`UsuarioAutenticado.idActual()`).
  Nunca de un identificador que venga del cliente: eso es un IDOR.
- `countByOwnerIdAndStatus`, no traer las filas para contarlas.
- Al pasarse, `BusinessRuleViolationException` con un mensaje que **diga la
  salida** —archiva los que no vayas a seguir, o termina y envía alguno—, igual
  que hace el de RN-012. Un tope sin salida indicada acaba en soporte.
- Endpoint del cupo: `GET /api/v1/proyectos/mios/cupo` → `{ borradores, maximo }`.
  Sin esto la interfaz no puede enseñar en qué punto está, y la visibilidad del
  estado del sistema es una de las leyes que hay que aplicar.
- Pruebas, con Testcontainers como el resto: llegar al tope y comprobar que el
  31 **no crea fila**; que archivar o enviar uno libera cupo; que el tope de un
  autor no afecta a otro; y que el de 3 sigue funcionando igual.

## 2 · Frontend — «Guardar como borrador» en el paso 5

En `formulario-proyecto.html`, junto a «Enviar a revisión» (línea ~605).

- **Secundario, blanco**: `btn btn-secondary`. Un solo botón primario por
  pantalla, y el primario es enviar. Si los dos pesan igual, el autor no sabe
  cuál es el camino principal.
- Llama a `guardarAhora()`, que ya existe y devuelve `boolean`. **No inventes
  otro guardado.**
- Honestidad: solo confirma si devolvió `true`. Si falló, manda el aviso de
  error que ya existe.
- Deshabilitado mientras no haya `proyectoId()`, igual que el de enviar.
- **El botón tiene que hacer algo que el autoguardado no haga**, o es
  decoración. Recomendación: guarda **y vuelve a «Mis proyectos»** —es el cierre
  explícito de la sesión de trabajo—. Antes mira qué hace hoy «Volver al panel»
  en la cabecera para no dejar dos botones que hacen lo mismo con otro nombre.
- **No quites la leyenda de autoguardado.** El botón es una salida explícita,
  no su sustituto: quien no se fía del autoguardado necesita el botón, y quien
  se fía necesita la leyenda.

## 3 · Configuraciones — la tuerca

Ruta nueva `/autor/configuracion`, con la tuerca en la cabecera **junto a la
campana** (`shell.html`, ~línea 85), `<app-icono nombre="configuracion" />`.

Estructura: panel vertical a la izquierda con las secciones, tarjetas a la
derecha. Es un armazón que va a crecer, así que la navegación tiene que
aguantar ocho secciones sin rehacerse.

> **Objeción que hay que resolver ANTES de construir.** Una «bandeja de
> borradores» en Configuraciones **duplica «Mis proyectos»**, que ya lista los
> proyectos del autor con su estado. Dos listas de lo mismo divergen, y la
> segunda, que nadie mantiene, acaba mintiendo.
>
> Reparto propuesto, que no duplica nada:
>
> - **La bandeja vive en «Mis proyectos»**, como filtro por estado —la insignia
>   de estado ya está ahí, el filtro es el paso natural—.
> - **Configuraciones se queda con lo que Mis proyectos no puede dar**: el
>   **cupo** («7 de 30 borradores»), que es estado del sistema, y la **limpieza
>   en lote** de los antiguos, que es mantenimiento de cuenta.
> - La tarjeta de Configuraciones **enlaza** a la vista filtrada. No
>   reimplementa la lista.
>
> Si Jesús decide que la bandeja va entera en Configuraciones, se hace — pero
> que sea una decisión tomada, no un descuido.

Reglas que no se saltan:

- **Nada de estado inventado** (`DISENO.md` §1): una sección sin datos no lleva
  contador ni punto de novedades.
- Secciones que sí van a caber más adelante y que **no se construyen ahora**:
  perfil, notificaciones, sesiones abiertas, privacidad y consentimiento,
  accesibilidad (reducir movimiento), idioma. Deja el armazón preparado para
  ellas; no pintes secciones vacías «para que se vea».
- El sistema de diseño está **congelado**: tokens, radios (`--radius-1` en
  controles, nada de píldoras), tipografía y «poca masa de color» se aplican tal
  cual. Esto no es una oportunidad para rediseñar.

## Verificación — no se cierra sin esto

1. `ng build` **sin una sola advertencia nueva**.
2. `ng test --watch=false` en verde, con pruebas nuevas para lo que añadas.
3. Batería del backend completa, con Docker y JDK 21.
4. **Abrir las tres pantallas en el navegador con datos reales.** Compilar no es
   haber probado: el punto de color de las insignias de estado estuvo roto
   semanas sin que fallara ni una prueba.
5. Comprobar el tope de verdad: crear 30 borradores y ver qué pasa con el 31.

Al cerrar: actualiza `ESTADO_DEL_PROYECTO.md` con lo hecho y la deuda que dejes,
apunta en `GLOSARIO-TECNICO.md` el nombre técnico de cada patrón nuevo, commit
en español **sin `Co-Authored-By` ni referencias al asistente**, y push.

---

# 10 · Dónde se aplica el proyecto: lista de lugares y punto en el mapa ✔ hecho el 14-ago

> **HECHO.** El paso `punto` existe en el formulario (paso 4 de 6), con el mapa
> limpio, la chincheta arrastrable y la coordenada escrita o pegada de un tirón.
> `MunicipioResponse` ya expone `latitud`/`longitud`, que era el prerrequisito
> anotado aquí. El detalle está en `ESTADO_DEL_PROYECTO.md`, bloque 11.
>
> **Lo que sigue abierto** y no lo cubre este apartado: la lista lateral del
> mapa territorial sigue leyendo `projects.municipality_id` mientras las gotas
> leen `project_locations`. Dos fuentes para la misma pregunta en la misma
> pantalla. Ver `AGENTS.md` §8.



> **Antes de escribir nada, invoca las dos skills: `frontend-design` y
> `ui-ux-pro-max`.** Las dos, y se toma lo mejor de cada una; cuando discrepen se
> elige explícitamente y se escribe por qué. Lee `DISENO.md` entero y
> `AGENTS.md` §11. El sistema de diseño está **congelado**.

## Lo que ya está hecho, no lo rehagas

La API **ya acepta y devuelve las ubicaciones con su punto**. Cerrado el 14-ago,
con `UbicacionesDeProyectoApiTest` (10 pruebas en verde):

- `PUT /api/v1/proyectos/{id}` recibe `ubicaciones`, y `GET` las devuelve.
- Cada una lleva `municipioId`, `centroPoblado`, `resguardo`,
  `poblacionAfectada`, `poblacionObjetivo` y, opcional, `latitud`/`longitud`.
- **Omitir la clave no borra**; la lista vacía sí. Reemplazo en bloque, sin
  identificador por ubicación.
- Media coordenada → 400. Municipio inexistente → 422 nombrándolo. Municipio
  repetido → se guarda una vez.
- Sin punto, la lectura territorial usa el centroide del municipio (`V27`, vista
  `territorial_project_location_read` con `COALESCE`).

El mapa ya pinta cada ubicación en su punto y agrupa las que comparten
coordenada en una gota con su conteo. **No toques la agregación ni
`IconografiaMapa`.**

## El problema

El formulario captura **un** municipio con un `<select>` (paso 3 · Ubicación).
No hay interfaz de ubicaciones múltiples y no hay forma de situar un punto, así
que hoy **lo único que puede ubicar un proyecto es el sembrador de
demostración**. La API está abierta y no la usa nadie.

## Prerrequisito, medido y real

`MunicipioResponse` **no expone coordenadas, y es deliberado** — su comentario
dice «quien las necesita es el mapa territorial, que tiene su propia
proyección». Para centrar un mini-mapa en el municipio elegido hay que abrirlo.

Ese motivo ya no se sostiene: ahora el formulario también las necesita. Ábrelo,
**actualiza el comentario diciendo por qué cambió** y no lo dejes contradiciendo
al código. Son datos DANE oficiales, sin nada personal, y el endpoint ya es
público para el registro.

## Qué construyes

1. **Lista de lugares en el paso 3.** Añadir y quitar ubicaciones, cada una con
   su municipio y sus dos marcas de población. El municipio de la ficha
   (`municipioId`) sigue existiendo y es el principal; decide y **escribe** cómo
   se relaciona con la lista en vez de dejar dos verdades.
2. **Selector de punto por ubicación.** Mini-mapa que abre centrado en el
   municipio elegido, con la gota aprobada de `IconografiaMapa`. Se coloca
   pulsando o arrastrando. Debe poder **quitarse**: sin punto es un estado
   válido y frecuente, no un formulario a medio llenar.
3. **Di qué significa el punto.** «Sin punto, el proyecto se sitúa en el centro
   del municipio» tiene que estar en pantalla. Un autor que no lo sepa creerá
   que dejarlo vacío pierde el dato.

## Reglas cerradas

- **Solo coordenadas que alguien declara.** Nada de geocodificar el texto del
  centro poblado por detrás ni de aproximar. Si no hay punto, no hay punto.
- El mini-mapa **no** puede engordar el paquete inicial: MapLibre sigue diferido.
  El formulario ya es un chunk aparte; compruébalo en el build.
- Área táctil mínima **44 px** en los controles del mini-mapa, con el patrón que
  ya resolvió el mapa territorial (`--area-tactil-mapa` en `:host` y posiciones
  derivadas con `calc`).
- Teclado completo: colocar el punto no puede ser solo un gesto de ratón.
  Respeta `prefers-reduced-motion`.
- RN-004: con el proyecto fuera de las manos del autor, el paso entero va en
  solo lectura, punto incluido.

## Verificación — no se cierra sin esto

1. `ng build --configuration production` **sin una sola advertencia**, y el
   paquete inicial sin crecer.
2. `ng test --watch=false` en verde, con pruebas nuevas para: añadir y quitar
   lugares, colocar y quitar el punto, y el paso en solo lectura.
3. Batería del backend completa con Docker y JDK 21.
4. **Abrir el formulario en el navegador con sesión real**, guardar un proyecto
   con dos ubicaciones —una con punto y otra sin él— y **verlo en `/mapa`**:
   una gota en el punto declarado y otra en el centroide. Compilar no es haber
   probado.

Al cerrar: actualiza `ESTADO_DEL_PROYECTO.md` con lo hecho y la deuda que dejes,
commit en español **sin `Co-Authored-By` ni referencias al asistente**, y push.

---

# M0 backend · Auditar el motor de análisis que ya existe — JESÚS ✔ hecho el 15-ago

> **Cerrado.** Resultado en `AUDITORIA_MOTOR_ANALISIS.md`, commit `b8155e5`,
> 711 pruebas en verde. Lo que salió cambió el contrato de M1: ver su §0.

> **Antes de nada:** `git pull origin main` y lee `AGENTS.md`,
> `MONETIZACION_Y_MOTORES.md` y **`MOTOR_DE_ANALISIS.md` entero**. Este bloque
> sale de la investigación de ese último documento; sin leerlo no se puede
> hacer.

**Esto no es un bloque de construir. Es de leer y medir.** El módulo
`backend/src/main/java/com/ideario/banco/analysis/` está bien planteado —puerto,
adaptador, cortafuegos, rúbrica, verificador de citas— pero **se escribió antes
de la investigación** y se va a extender en M4, M5, M6 y M10. Antes de apoyar
nada encima hay que saber qué aguanta.

**No rehagas el módulo.** Si algo está mal, se anota; solo se arregla lo que
sea barato y aislado. Un rediseño aquí bloquearía cuatro fases.

## Las seis preguntas, con su respuesta medida

Para cada una: **la respuesta, el fichero y la línea, y si hay que arreglarlo**.
Nada de «parece que sí».

1. **¿`EvaluadorDeRubrica` hace una llamada por dimensión, o las evalúa
   juntas?** Juntas producen **efecto halo**: si la primera dimensión sale bien,
   las demás suben. Es la diferencia entre una nota y una impresión. Si están
   juntas, **no lo cambies aquí**: mídelo y déjalo escrito para M6.

2. **¿`VerificadorDeCitas` verifica a nivel de fragmento?** El fallo más común
   de 2026 es una respuesta que parece fundamentada y cuyas citas **no sostienen
   la frase**. ¿Comprueba que el fragmento citado exista en el documento y que
   respalde la afirmación, o solo que haya una cita con formato válido?

3. **¿Hay techo de tokens en la puerta de salida al proveedor?** Mira
   `AdaptadorHttpDelMotor`. Tiene que haber máximo de entrada **y** de salida en
   la llamada saliente, no en quien llama. Si está en el llamador, cada sitio
   nuevo que use el motor puede olvidarlo.

4. **¿El `Cortafuegos` cubre gasto, o solo fallos?** Hoy protege de un proveedor
   caído. Cuando cada llamada sea dinero, un bucle que gasta también tiene que
   abrirlo.

5. **¿Se registra el coste por llamada?** Modelo, tokens de entrada y salida,
   coste, latencia. **Sin esto no se puede poner precio a un crédito con
   fundamento**, y M1 lo necesita.

6. **`EstadoDelAnalisis` no tiene fases.** Confírmalo y **enumera las fases
   reales** que hoy recorre un análisis leyendo `EjecutorDelAnalisis` y
   `AnalizadorDeProyecto`: extracción, troceado, evaluación por dimensión,
   síntesis, verificación… Esa lista es la que M5 convertirá en el porcentaje.
   **No la inventes: sácala del código.**

## Dos preguntas más, que salieron de la investigación

7. **¿Qué modelo se usa, y se usaría el mismo para reescribir y para puntuar?**
   Si en M6 el motor reescribe el proyecto y luego lo evalúa, **se pone buena
   nota a sí mismo** (autopreferencia medida). Deja escrito si el diseño actual
   lo permitiría.

8. **¿El análisis se ejecuta dentro de la petición HTTP o encolado?** Un
   análisis que tarda minutos dentro de la petición agota el pool de hilos con
   veinte usuarios a la vez.

## Qué entregas

- **`AUDITORIA_MOTOR_ANALISIS.md`** en la raíz del repositorio, con las ocho
  respuestas, cada una con fichero y línea, y un veredicto por punto:
  **cumple** / **hay que arreglarlo en la fase X** / **arreglado aquí**.
- **Solo los arreglos baratos y aislados.** Si tocar algo obliga a cambiar más
  de un fichero de servicio, no se toca: se anota para su fase.
- **Lo que quede pendiente va a `TESTING_PENDIENTE.md`.**
- La suite en verde con el número real, y `ESTADO_DEL_PROYECTO.md` actualizado.

**Lo que NO hay que hacer aquí:** añadir capacidades, tocar la rúbrica, meter
fases, ni conectar nada de planes ni créditos. Eso es M4 en adelante.

---

# M1 backend · Derecho de uso — JESÚS ✔ hecho el 15-ago

> **Cerrado.** Commit `b828375`, 735 pruebas en verde. Lo que salió está en
> `ESTADO_DEL_PROYECTO.md` y en `MONETIZACION_Y_MOTORES.md` §1.bis.

> **Versión 2**, reescrita el 15-ago con lo que salió de la auditoría M0.
>
> **Antes de nada:** `git pull origin main` y lee, en este orden:
> 1. **`AUDITORIA_MOTOR_ANALISIS.md`** ← nuevo, es de donde salen los cambios
> 2. `AGENTS.md`, en especial §0 y la cláusula de §4 «donde hay dinero el listón sube»
> 3. `MONETIZACION_Y_MOTORES.md` **entero, anexo A incluido**
> 4. `MOTOR_DE_ANALISIS.md` §5

**Esto es el cimiento de todo lo que viene.** Ninguna otra fase se puede cerrar
sin esto, porque todas preguntan lo mismo: *¿esta cuenta o este proyecto puede
hacer esto?*

**La pasarela es simulada. La lógica es real.** No se construye una maqueta: se
construye el sistema definitivo con un adaptador de pago falso detrás de un
puerto, para que en M11 se cambie el adaptador y nada más.

## 0 · Qué cambió respecto a la primera versión de este prompt

M0 dijo que lo que saliera de la auditoría podía cambiar este contrato. Cambió
tres cosas, y la tercera es la importante:

**1. Ya hay dato de coste fiable.** `project_analyses.input_units` guardaba el
número de bloques de texto y `output_units` el de dimensiones (siempre 6). Está
arreglado. Ahora se puede poner precio a un crédito sobre unidades de verdad.
Dos avisos que salen de la misma auditoría: el coste se guarda **por análisis**,
no por llamada; y un proveedor que no devuelva `usage` registra **cero en
silencio**. Eso se decide en M6, pero no tarifes como si el dato fuera siempre
bueno.

**2. El análisis ya está encolado y no se toca.** Corre fuera del hilo de la
petición, en su propio bean, registrado `afterCommit`. No lo rehagas, no lo
muevas y no le metas nada de planes dentro.

**3. Los créditos no compran una ejecución: compran un derecho sobre el
proyecto.** Este es el cambio de verdad, y sale de un fallo que encontró la
auditoría.

La auditoría descubrió que si la JVM se cae con un análisis en vuelo, la fila
queda en `en_proceso` para siempre y ese proyecto no se puede volver a analizar
nunca. Eso ya es malo. Pero si el crédito se gastara **por ejecución**, además
el usuario habría pagado por nada y no podría reintentar. **Un fallo de
disponibilidad se convertiría en un fallo de dinero.**

Así que: los créditos compran una entrada en `project_entitlements` —una
capacidad habilitada para ese proyecto— y ejecutar consume esa habilitación, no
saldo. Un reintento tras un fallo **nuestro** no vuelve a cobrar.

Esto no es generosidad: es que cobrar por intento hace que nuestra caída sea su
factura, y eso no se puede defender ante un autor.

A cambio hay que acotar el abuso, porque si no, una habilitación permite
relanzar mil veces y quemar nuestro presupuesto de proveedor. El cortafuegos que
frenaría eso **no existe** todavía —la auditoría lo confirmó: hoy solo cuenta
fallos, no dinero, y llega en M6—. Así que el tope va aquí, en la habilitación.

## 1 · El principio que no se negocia

**Quien concede es el servidor, en cada petición.** El cliente pregunta qué
puede hacer y pinta en consecuencia, pero **si el endpoint no comprueba el
derecho, la función está abierta** por mucho que la interfaz esconda el botón.

Y **cerrado por defecto**: una capacidad que no consta explícitamente concedida
está denegada. Una capacidad desconocida está denegada. Nunca al revés.

## 2 · Modelo de datos (migración `V29`)

Nombres en inglés como el resto del esquema. Todo con `CHECK` donde haya un
conjunto cerrado, y comentario de columna donde el nombre no baste.

**`capabilities`** — el catálogo de lo que se puede abrir.
- `lookup_key` **único**: `analisis_ods`, `visor_reestructuracion`,
  `cadena_de_valor`… Es **la misma clave** que usará el motor de análisis. Ese
  es el único punto de contacto entre los dos motores.
- `nivel` 0–3, `necesita_modelo` booleano, `activa` booleano.
- **Se guarda la clave, no un número**: insertar una capacidad no puede
  reescribir el significado de las demás.
- **Siembra las claves de las 19 capacidades** de `MOTOR_DE_ANALISIS.md` aunque
  ninguna esté implementada. Que la clave exista antes que el código es lo que
  permite que M4 y M6 la reclamen sin migrar otra vez.

**`plans`** — `clave` única (`free`, `plus`, `premium`), nombre, `activo`, y
**`compromiso_respuesta`** (intervalo). Ese campo **no lo usa M1**: lo usará el
motor de atención en M8 para ordenar la cola por fecha límite. Se crea ahora
para no migrar dos veces. Valores de partida: premium 24 h, plus 72 h, free 15
días.

**`plan_capabilities`** — qué abre cada plan. Clave primaria compuesta.

**`account_subscriptions`** — plan por cuenta, con `estado`
(`activa`/`vencida`/`cancelada`), `vigente_desde`, `vigente_hasta`. **Una sola
activa por cuenta**: índice único parcial `WHERE estado = 'activa'`.

**`project_entitlements`** — lo que los créditos compraron **para un proyecto
concreto**. Único por `(project_id, capability_id)`. Además de `project_id`,
`capability_id`, `concedido_el` y de qué movimiento del libro salió, lleva el
tope de uso:
- **`ejecuciones_incluidas`** — cuántas veces se puede ejercer. De partida **3**,
  y razona el número en el propio comentario de la columna.
- **`ejecuciones_usadas`** — cuántas se han gastado.

Por qué el tope: sin cortafuegos de gasto (no existe hasta M6), una habilitación
permanente permite relanzar sin fin. Tres ejecuciones cubre el caso honesto —el
autor corrige la ficha y vuelve a mirar— y corta el bucle.

**`credit_movements`** — **el libro. Solo se añade, nunca se actualiza ni se
borra.**
- `user_id`, `amount` con signo, `motivo`, `project_id` y `capability_id`
  opcionales, `created_at`.
- `source_system` + `idempotency_key`, con **restricción única sobre el par**.
- **El saldo se SUMA, no se guarda.** No hay columna de saldo que actualizar:
  eso es lo que mata la carrera de gastar dos veces.

**`credit_accounts`** — una fila por cuenta. **No guarda saldo**: existe para
poder bloquearla y serializar los gastos de esa cuenta.

**`payment_intents`** — el pago, con máquina de estados real:
`iniciado → pagado | fallido | caducado`, y `reembolsado` desde `pagado`.
`idempotency_key` única, `concepto` (`plan` o `creditos`), importe, referencia
externa, `creado_el`, `confirmado_el`.

**Semillas:** las tres tarifas, el catálogo inicial de capacidades, y
**suscripción `premium` activa para todas las cuentas del perfil `demo`** —
mientras se construye, nuestras cuentas van desbloqueadas al máximo.

## 3 · Dominio

**`Capacidad`** — enum o entidad, con su `lookup_key` estable. Estricto al
entrar (una clave desconocida es 400), tolerante al salir de base solo si eso no
concede nada.

**`Derecho`** — el resultado de preguntar. Tres formas y ninguna más:
`Concedido`, `Denegado(motivo)`, `RequiereCreditos(cuantos)`. Que sea un tipo
cerrado obliga a tratar los tres casos en cada punto de uso.

**`LibroDeCreditos`** — el registro contable. Dos operaciones:

- `abonar(cuenta, cantidad, clave)` — idempotente por la clave.
- `gastar(cuenta, proyecto, capacidad, cantidad, clave)` — **en una sola
  transacción**: bloquea la fila de `credit_accounts`, suma el saldo, comprueba
  que alcanza, inserta el movimiento negativo **y crea la habilitación del
  proyecto**. Comprar y habilitar no pueden quedar en transacciones distintas:
  si se parten, existe el instante en que se cobró y no se habilitó.
- **Comprobar fuera de la transacción es el error clásico**: dos retiradas pasan
  la comprobación y ambas se ejecutan.
- **El saldo nunca puede quedar negativo.** Además de la lógica, ponlo como
  invariante comprobada.

## 4 · La puerta — el corazón de la fase

Una sola pieza decide:

```java
public interface DerechoDeUso {
    Derecho puede(Long cuentaId, Long proyectoId, Capacidad capacidad);
    Concesion exigir(Long cuentaId, Long proyectoId, Capacidad capacidad);
}
```

`puede` consulta y no cobra —sirve para pintar la interfaz—. `exigir` concede o
lanza, y **es lo que hay que llamar antes de ejecutar**.

**`Concesion` es un objeto que solo la puerta puede crear.** Constructor no
público, sin forma de instanciarlo desde fuera del paquete. Y toda operación de
pago exige recibir una `Concesion` como parámetro:

```java
public Resultado ejecutar(Concesion concesion, ...) { … }
```

**Por qué así:** que sea **imposible de compilar** una llamada a una función de
pago sin haber pasado por la puerta. Un `if` se puede olvidar; un parámetro
obligatorio, no. Es la diferencia entre confiar en la disciplina y garantizarlo.

**La `Concesion` lleva el techo de gasto** de esa ejecución, no solo el permiso.
Hoy nadie lo mira: el techo vive en el orquestador del análisis y se comprueba
**después** de gastar, que es donde la auditoría dijo que no debía estar. Se
pone en la `Concesion` ahora para que M6 solo tenga que leerlo en la puerta de
salida al proveedor, sin volver a tocar este contrato.

**Orden de resolución**, y en este orden:

1. ¿La cuenta tiene suscripción activa cuyo plan abre esta capacidad? → concedido.
2. ¿El proyecto tiene habilitación comprada para esta capacidad **y le quedan
   ejecuciones**? → concedido.
3. ¿Hay saldo suficiente para comprarla ahora? → `RequiereCreditos`.
4. En cualquier otro caso → **denegado**.

Una habilitación con las ejecuciones agotadas **no es lo mismo** que no tenerla:
el motivo del `Denegado` tiene que distinguirlas, porque al autor se le dice
cosas distintas.

**El derecho se resuelve contra la base en cada petición.** Si lleva caché, que
se invalide al cambiar la suscripción o la habilitación. **Jamás desde el
token**: un token viejo seguiría abriendo funciones después de cancelar.

## 5 · Dónde se engancha con el motor que ya existe

Esto es nuevo y sale entero de la auditoría. Léelo despacio.

**El motor de análisis no sabe de planes ni de créditos, y sigue sin saberlo.**
No metas nada de esto en `analysis/service/`. Si la tarifa se cuela ahí, cada
cambio de precio pasa a tocar la IA.

El único punto donde se tocan es el lanzamiento. Hoy
`AnalisisDeProyectoService.lanzar` comprueba el modo (manual/automático) y
encola. Ahora, **antes** de encolar:

1. `exigir(cuenta, proyecto, capacidad)` → `Concesion`, o falla.
2. Si vino por créditos, incrementar `ejecuciones_usadas` **en la misma
   transacción** que crea la fila del análisis. Ni antes ni después: si se
   parten, un rollback deja una ejecución consumida sin análisis.
3. Encolar como hasta ahora.

**Y no se cobra por ejecutar.** El saldo se movió cuando se compró la
habilitación. Aquí solo se consume una de las ejecuciones incluidas.

**Qué pasa si el análisis falla.** Si falla por causa **nuestra** —proveedor
caído, cortafuegos abierto, error interno; en el código de hoy son
`MotorNoDisponibleException` y el `catch` genérico de `EjecutorDelAnalisis`— la
ejecución **no cuenta**: se devuelve al contador. Si falla porque el proyecto no
da para analizarse, sí cuenta, porque el trabajo se hizo y se pagó al proveedor.

Devolver la ejecución es **un movimiento más**, no un `UPDATE` que borre el
rastro: el libro solo crece. La habilitación sí lleva contador, y ese contador
es un dato derivado que se puede recalcular desde el libro — déjalo comprobado
con una prueba, no solo dicho.

**Lo que no puedes arreglar aquí, y hay que saberlo:** si la JVM muere con el
análisis en vuelo, la fila queda en `en_proceso`, nadie la marca fallida y la
ejecución consumida **no se devuelve**. Eso es el fallo que M5 tiene que
reconciliar. No lo arregles en M1 —es una máquina de estados entera—, pero
**déjalo escrito** en `ESTADO_DEL_PROYECTO.md` como deuda con nombre, y que la
devolución de la ejecución sea un **método público** al que M5 pueda llamar
desde su barrida. Si lo entierras dentro del ejecutor, M5 tendrá que reabrirlo.

## 6 · La pasarela simulada

Puerto `PasarelaDePagos` con `iniciar` y `consultar`, y una implementación
`PasarelaSimulada` activa solo en los perfiles `local` y `demo`.

**Lo que concede es la confirmación, nunca el inicio.** Un intento `iniciado` no
abre nada. La transición a `pagado` es la que abona créditos o activa la
suscripción, y **es idempotente**: confirmar dos veces el mismo intento abona
una vez.

**Deja marcado con un comentario dónde entra la pasarela real** y qué contrato
tendrá que cumplir. En M11 se cambia el adaptador y no se toca nada más.

## 7 · API

- `GET /api/v1/derechos` — qué puede hacer la cuenta ahora: capacidades
  concedidas, saldo de créditos, plan vigente. **Es para pintar la interfaz, no
  para autorizar.**
- `GET /api/v1/derechos/proyecto/{id}` — lo mismo para un proyecto, **incluidas
  las ejecuciones que le quedan** a cada habilitación. Proyecto ajeno → **404,
  nunca 403**.
- `GET /api/v1/planes` — el catálogo, público.
- `POST /api/v1/pagos/intentos` — inicia un pago. **Exige cabecera
  `Idempotency-Key`**; sin ella, 400.
- `POST /api/v1/pagos/intentos/{ref}/confirmacion` — solo en perfiles simulados.

**En ningún DTO de entrada existen `plan`, `creditos`, `capacidades`,
`profundidad`, `derechos` ni `ejecuciones`.** No es que se ignoren: **no hay
forma de enviarlos**, igual que ya pasa con `estado` y `ownerId` en proyectos.
Es el riesgo API3 del OWASP y aquí es crítico.

## 8 · Pruebas — sin estas, el bloque no está cerrado

Cada una es un ataque real, no una comprobación de cortesía:

1. **Dos gastos simultáneos con saldo para uno solo**: exactamente uno pasa, el
   otro es rechazado, y el saldo final es correcto. Con hilos de verdad.
2. **La misma clave de idempotencia dos veces**: un solo movimiento, misma
   respuesta las dos veces.
3. **Suscripción cancelada**: deja de conceder **en la petición siguiente**, no
   al reiniciar ni al expirar el token.
4. **Cuerpo con `"plan":"premium"`**: se ignora por completo y no concede nada.
5. **Proyecto ajeno**: 404, y no se filtra que exista.
6. **Capacidad desconocida**: denegada, no concedida por defecto.
7. **El saldo nunca queda negativo**, ni con concurrencia.
8. **Pago iniciado pero no confirmado**: no concede nada.
9. **Confirmar dos veces el mismo intento**: abona una sola vez.
10. **Sin `Idempotency-Key`** en un endpoint de dinero: 400.

Y estas cinco, que salen de la auditoría:

11. **Comprar habilitación es atómico**: si falla al crear la habilitación, el
    movimiento tampoco queda.
12. **Ejecuciones agotadas**: la habilitación existe y aun así se deniega, **con
    un motivo distinto** al de no tenerla.
13. **Un análisis que falla por causa nuestra devuelve la ejecución**; uno que
    falla por el proyecto, no.
14. **Dos lanzamientos simultáneos con una sola ejecución disponible**:
    exactamente uno arranca.
15. **El contador de ejecuciones usadas coincide con el libro**, recalculado
    desde los movimientos.

## 9 · Qué entregas

- Migración `V29` con sus semillas, incluidas las 19 claves de capacidad.
- El dominio, el libro, la puerta y la pasarela simulada.
- El enganche en el lanzamiento del análisis, **sin tocar `analysis/service/`**.
- La API con su documentación OpenAPI.
- Las quince pruebas de arriba, más las de rol y sesión que ya exige el
  repositorio.
- `MONETIZACION_Y_MOTORES.md` actualizado con el catálogo de capacidades **real**
  que hayas sembrado, el reparto por plan y el número de ejecuciones incluidas.
- `ESTADO_DEL_PROYECTO.md` con lo hecho, **lo que no comprobaste** y la deuda
  —con la ejecución no devuelta por análisis colgado escrita con nombre y
  apellidos.
- `TESTING_PENDIENTE.md` con lo que quede para la fase de testing.

**Lo que NO hay que hacer aquí:** tocar el motor de análisis por dentro, mover
el techo de gasto a la puerta de salida (es M6), arreglar la reconciliación de
análisis colgados (es M5) ni implementar ninguna capacidad. **M1 decide quién
puede; no hace nada de lo que se puede.**

**Y no se asegura, se audita**: el bloque se cierra con `mvn verify` corrido, su
salida leída y el número real de pruebas escrito. Si algo no se pudo comprobar,
se dice cuál y por qué.

---

# M4.A backend · Modelar la cadena de valor MGA — JESÚS

> **Antes de nada:** `git pull origin main` y lee, en este orden:
> `MOTOR_DE_ANALISIS.md` §0 y §2 —por qué esto es el diferenciador—,
> `AGENTS.md` §0, §4 y §5, y los **proyectos MGA reales** de la carpeta de
> documentación.

**Este bloque no verifica nada. Modela.** La verificación es M4.B y no se puede
escribir hasta que exista lo que aquí se crea.

## 0 · Por qué esto es lo primero

La investigación dejó claro cuál es el diferenciador: la MGA se apoya en marco
lógico y sus cardinalidades **son reglas**. El número de causas directas
determina el de objetivos específicos; estos condicionan los productos, e
indirectamente las actividades. Un objetivo específico sin producto es un
defecto **objetivo**, no una opinión. Eso hace verificable sin IA buena parte de
la calidad de un proyecto: gratis, instantáneo, y algo que ninguna herramienta
genérica hace porque exige conocer la MGA.

**Y hoy no se puede hacer nada de eso, porque la cadena no está en el esquema.**
Compruébalo antes de creerme: `FichaProyecto` tiene `problemStatement`,
`generalObjective` y `specificObjectives` —y este último es **una lista de texto
suelto**—, y en las 29 migraciones no hay ni una tabla de causas, productos,
actividades o indicadores. Lo único MGA modelado fue la multilocalización (V24).

Sin causas no hay cardinalidad que comprobar. Sin productos no hay huérfanos que
encontrar. **Este bloque convierte el diferenciador de idea en dato.**

## 1 · Investiga primero. No inventes el modelo

Lo más importante del bloque, y donde se puede perder todo el trabajo.

- **Lee los proyectos MGA reales** de la documentación: cómo están numerados los
  elementos, cuáles son obligatorios y cuántos suele haber de cada uno.
- **Busca el formulario y la guía oficial de la MGA del DNP.** Los nombres, las
  cardinalidades y qué es obligatorio salen de ahí, no de nuestra intuición.
  Escribe de dónde sacaste cada cosa (`AGENTS.md` §10).
- **Si lo que encuentres contradice este prompt, manda lo que encuentres.**

Si el esquema no se parece a lo que el DNP pide, todo lo que M4.B verifique
encima estará verificando otra cosa, y nadie lo notará hasta que lo mire un
evaluador real.

## 2 · Lo que hay que modelar — propuesta a confirmar

**Árbol del problema:** causas directas; causas indirectas colgando de una
directa; efectos directos; efectos indirectos colgando de uno directo.

**Árbol de objetivos y cadena de valor:**
- objetivo general — ya existe como texto, se queda donde está;
- **objetivos específicos** — hoy son una lista de texto y hay que **promoverlos
  a filas con identidad**. Sin identidad no se les puede colgar un producto, y
  sin eso no hay cadena. Cada uno enlaza con la causa directa que ataca;
- productos, colgando de un objetivo específico;
- actividades, colgando de un producto;
- indicadores, colgando de un producto: unidad, línea base y meta.

**Decide y argumenta:** ¿tablas propias o JSON validado contra esquema? Mi
inclinación son tablas —hay que contarlas y cruzarlas, y en JSON eso se paga en
cada consulta y no se indexa—, pero decídelo con los proyectos reales delante.

**Cada elemento lleva, sin excepción:** posición explícita —el orden es
significativo en la MGA y sin columna de orden dos consultas devuelven listas
distintas—, su relación con el padre, y texto acotado con máximo.

Y decide qué hacer con la **numeración MGA** (causa 1.1, producto 1.1.1):
guardarla obliga a renumerar al reordenar; derivarla de la posición lo resuelve
solo pero impide que el autor use la numeración de su formulario original.

## 3 · La migración, con los proyectos que ya existen dentro

- **Toda la cadena es opcional.** Si fuera obligatoria, cada proyecto anterior
  quedaría inválido en el momento del despliegue.
- **Migra los objetivos específicos que ya existen** sin perder ni uno, y
  **comprueba contando** que salieron tantas filas como entradas había: una
  migración de datos que nadie cuenta es una que borró algo en silencio.
- **Distingue «sin cadena» de «cadena incompleta».** Un proyecto de hace dos
  meses no la tiene porque el modelo no existía. Si no se distinguen, M4.B le
  escupirá cuarenta defectos a alguien que no hizo nada mal.

## 4 · La API — y aquí es donde se rompe si se hace granular

`PUT /api/v1/proyectos/{id}/cadena-de-valor` — **reemplazo completo y
transaccional**, no veinte endpoints por elemento. Con endpoints granulares
existe el estado en que un producto ya no tiene objetivo padre porque el autor
lo borró y aún no guardó el siguiente, y ese estado no significa nada.

`GET /api/v1/proyectos/{id}/cadena-de-valor`.

**Seguridad, sin margen:** proyecto ajeno → **404, nunca 403**
(`ProyectoService.exigirAcceso`); editable solo en los estados en que ya lo es la
ficha y con la **misma** comprobación de propiedad; **toma el mismo cerrojo que
la ficha** (`bloquearPropio`), porque cadena y estado comparten invariantes; nada
de `estado`, `ownerId` ni `derechos` en el DTO de entrada; y **topes de tamaño**
—un cuerpo con cien mil actividades no es un proyecto, es un ataque—.

## 5 · Lo que NO hay que hacer aquí

No verifiques nada —mezclarlo hace imposible saber si un fallo es del modelo o de
la comprobación—; no bloquees el envío por una cadena incompleta; no toques el
motor de análisis; y no construyas pantalla: el paso del asistente es de Ana y va
después. **Avisa al terminar** para pasarle su prompt, porque hasta que exista
nadie podrá rellenar esto.

## 6 · Qué entregas

- La migración, con lo investigado dentro y las fuentes citadas.
- El dominio con invariantes: un producto sin objetivo padre no debe **poder
  construirse**, no solo rechazarse al guardar.
- Los dos endpoints con OpenAPI.
- Pruebas: migración de objetivos con el conteo comprobado; el reemplazo que
  sustituye de verdad y no acumula; proyecto ajeno con 404; edición en estado que
  no la permite; cuerpo que se pasa de los topes; y el cerrojo compartido con la
  ficha bajo concurrencia.
- `MOTOR_DE_ANALISIS.md` con el modelo que decidiste y por qué.
- `ESTADO_DEL_PROYECTO.md` y `TESTING_PENDIENTE.md`.

**Y no se asegura, se audita.**

---

# M4.B backend · Las cinco capacidades de nivel 0 — JESÚS

> **Antes de nada:** `git pull origin main`. **Termina M4.A primero**: dos de las
> cinco no se pueden escribir sin la cadena, y lo que salga de aquella
> investigación puede cambiar lo que aquí se cuenta. Lee además
> `MOTOR_DE_ANALISIS.md` §2, `MONETIZACION_Y_MOTORES.md` §1.bis y
> `AUDITORIA_MOTOR_ANALISIS.md`.

## 0 · La regla que define el bloque

**Ninguna de las cinco llama a un modelo.** Son deterministas, gratis e
instantáneas: se pueden correr en cada guardado sin que cueste un céntimo. Si una
necesita IA está en el nivel equivocado y va a M6.

**No pasan por el motor de análisis:** sin orquestador, sin fases, sin coste, sin
cortafuegos. Meterlas por ahí les pondría encima la maquinaria de algo que no
cuesta nada.

Sus claves **ya están sembradas desde M1** y las abre cualquier tarifa, incluida
`free`. No inventes claves nuevas: reclama las que existen.

## 1 · El andamiaje, antes que las capacidades

```java
public interface CapacidadDeterminista {
    Capacidad capacidad();
    List<Hallazgo> revisar(ProyectoParaRevision proyecto);
}
```

Añadir la sexta no puede obligar a tocar el orquestador ni a las otras cinco. Eso
es extensión sin modificar, y es lo que va a hacer barato M6.

Un `RevisorDeterminista` las recorre. Recibe la lista de capacidades permitidas y
**no consulta planes ni precios**: quien decide qué está permitido es la puerta,
fuera.

**El hallazgo tiene forma:** qué elemento exacto —para que la pantalla lleve al
autor hasta él—, gravedad (`impide_enviar` / `conviene_corregir` /
`informativo`), y qué hacer **en una frase que se entienda sin saber qué es la
MGA**. Un hallazgo que no dice dónde ni qué hacer deja al autor sin nada que
hacer, y esa exigencia no se relaja porque quien lo diga sea una máquina.

## 2 · Las cinco

1. **`completitud_ficha`** — qué falta para enviar. **Ya existe** la validación
   de envío en el dominio: **no la dupliques**, consúltala y explícala.
2. **`cadena_de_valor`** — la joya, y ahora sí se puede. Objetivos sin producto;
   productos sin actividad; causas directas que ningún objetivo ataca; productos
   sin objetivo padre; cardinalidades que no cuadran. **Cada hallazgo señala el
   elemento concreto.** Y **respeta los proyectos antiguos**: uno sin cadena
   declarada recibe **un** aviso, no cuarenta.
3. **`indicadores_medibles`** — cada producto: ¿unidad, línea base y meta? Es
   comprobación de campos vacíos, **no de calidad**: juzgar si el indicador es
   bueno es nivel 2 y lleva IA.
4. **`coherencia_territorial`** — con `project_locations` (V24): punto fuera del
   municipio que declara; municipio sin punto; punto sin municipio; municipio
   principal que no está entre las ubicaciones. **La geometría no la inventes**:
   usa la del mapa territorial.
5. **`posible_duplicado`** — apóyate en el normalizador e índices del buscador,
   **no montes otro**. **Solo contra proyectos publicados**: comparar con
   borradores ajenos filtraría lo que nadie ha publicado. Devuelve parecido con
   porcentaje y enlace, **nunca un veredicto**.

## 3 · El endpoint

`GET /api/v1/proyectos/{id}/revision`. Proyecto ajeno → **404**. Pasa por
`DerechoDeUso.puede` aunque hoy salgan todas, porque el día que eso cambie no
puede haber un endpoint que no se enteró. **Es de lectura y no guarda nada**:
guardarlo obligaría a invalidarlo en cada guardado del autor. Con tope de
hallazgos devueltos.

## 4 · Lo que NO hay que hacer

Llamar a un modelo; tocar el motor por dentro; **bloquear el envío** con los
hallazgos nuevos —`impide_enviar` se reserva a lo que ya lo impedía; convertir un
aviso en barrera dejaría fuera proyectos que hoy pasan, y eso se avisa antes—; y
construir pantalla.

## 5 · Qué entregas

- El puerto, el revisor y las cinco implementaciones.
- El endpoint con OpenAPI.
- Pruebas: por capacidad, un proyecto **sano** sin ni un hallazgo y uno **roto**
  con exactamente el que toca, ni uno más. Un proyecto antiguo sin cadena que no
  recibe avalancha. Proyecto ajeno con 404. Y **una prueba que corra las cinco
  con el motor apagado y pasen todas**: si alguna llamara al modelo, caería.
- `MOTOR_DE_ANALISIS.md` con el estado real de las 19 capacidades.
- `ESTADO_DEL_PROYECTO.md` y `TESTING_PENDIENTE.md`.

**Y no se asegura, se audita.**

---

# M5 backend · Fases y progreso real del análisis — JESÚS

## 0 · Qué cambia, y por qué justo ahora

M4 cerró la mitad determinista del motor. M5 se mete dentro de `analysis/`, que
hoy solo sabe decir `pendiente` / `en_proceso` / `completado` / `fallido` /
`descartado`. Un análisis que tarda entre siete y diez minutos con esa
granularidad es una rueda girando, y M2/M3 ya prometieron en pantalla «el relato
en vivo de qué está analizando el motor».

Pero el motivo de fondo no es la pantalla: es un fallo que ya puede ocurrir hoy.
Está verificado en el código, no supuesto.

## 1 · Los cinco defectos verificados que este bloque tiene que arreglar

**1.1 — `EN_PROCESO` no es observable, y un proceso muerto bloquea el proyecto
para siempre.** `EjecutorDelAnalisis.ejecutar` corre entero en una sola
transacción `REQUIRES_NEW`: `analisis.empezar()` fija el estado pero no se
confirma hasta el final del método, así que un `GET` concurrente nunca ve
`en_proceso` —pasa de `pendiente` a `completado`—. Y `AnalisisDeProyectoService.lanzar`
rechaza si el último análisis `!haTerminado()`. Si la JVM cae, la fila queda en
`pendiente` y ese proyecto no se puede volver a analizar nunca, sin más recurso
que tocar la base. El javadoc de `DerechosService.devolverEjecucion` ya anuncia
la barrida de este bloque.

**1.2 — Toda la extracción y las llamadas HTTP al proveedor corren dentro de una
transacción de base de datos.** `TextoDelProyectoService.de()` es
`@Transactional` y se une a la del ejecutor, que además envuelve las llamadas al
modelo. Una conexión del pool queda retenida durante los minutos que dura el
análisis; una docena simultáneos agota HikariCP, que es exactamente la caída de
disponibilidad que el diseño asíncrono decía evitar. Cualquier instrumentación
que añadas dentro de esa transacción hereda el problema.

**1.3 — Bloqueo mutuo latente entre la transacción del ejecutor y la de la
decisión.** `decidirSiProcede` se invoca antes de que confirme la transacción del
ejecutor, y `DecisionAutomatica` abre `REQUIRES_NEW`. Esa transacción inserta en
`project_reviews` con clave foránea `analysis_id` apuntando a la fila de
`project_analyses` que la primera acaba de actualizar sin confirmar: necesita un
bloqueo de clave sobre ella, espera, y la primera espera a que la llamada
retorne. Se rompe por timeout. El patrón correcto ya existe en el mismo fichero:
`lanzar` usa `afterCommit`.

**1.4 — Dinero: se paga al proveedor y se devuelve el crédito.**
`AnalizadorDeProyecto.exigirQueQuedeTecho` lanza `MotorNoDisponibleException` al
superar el techo de gasto, y el ejecutor la captura con el comentario «no hubo
proveedor al que pagar» y devuelve la ejecución. Pero en ese caso el proveedor
respondió y cobró todos los bloques hasta el techo. Una misma excepción para dos
situaciones económicamente opuestas. Es repetible: un proyecto con adjuntos por
encima del techo consume cuota y recupera el crédito.

**1.5 — La devolución no sabe qué se consumió.** `consumirEjecucion(Concesion)`
es no-op si la concesión vino de suscripción o rol; `devolverEjecucion(proyectoId,
capacidad)` no conoce la concesión y decrementa la habilitación comprada. Un
proyecto que gastó créditos y cuyo dueño contrata un plan después recupera
ejecuciones pagadas provocando fallos. La barrida que vas a escribir empeora esto
si la llama a ciegas, y además nada impide devolver dos veces la misma.

## 2 · Modelo de datos — migración `V32`

Sobre `project_analyses`, aditivo:

- `current_phase` (text, nullable, `CHECK (current_phase IN ('extraccion','evaluacion'))`)
- `phase_total` (int, nullable) y `phase_done` (int, nullable)
- `last_heartbeat_at` (timestamptz, nullable)

El umbral de la barrida se mide contra `last_heartbeat_at`, no contra
`started_at`: un análisis puede tardar diez minutos legítimamente, y lo que
distingue «trabajando» de «abandonado» es que haya dado señales de vida.

`project_analyses` ya está en `BUSINESS_TABLES`. Ninguna columna nueva es clave
foránea, así que no exigen índice; sí hace falta uno para la barrida, que busca
por estado y heartbeat.

## 3 · El andamiaje, y dónde va la transacción

`FaseDelAnalisis` como enum con el mismo patrón de `EstadoDelAnalisis`
(`valorPersistido` + `desdeValorPersistido`), y en `ProjectAnalysisEntity`
métodos —nunca setters sueltos— `avanzarFase(fase, total)`,
`registrarProgreso(hecho)` y `estaColgado(ahora, umbral)`.

El punto delicado, y es el que decide si esto funciona: si el progreso se escribe
en la transacción larga del ejecutor, nadie lo ve hasta que termina —que es justo
lo que hay que evitar (1.1)—. Los avances tienen que confirmarse aparte, en su
propio `REQUIRES_NEW` corto, desde un componente propio
(`ProgresoDelAnalisisService`). No lo mezcles con la transacción larga.

Y aprovecha para atacar 1.2: la extracción no necesita estar dentro de la misma
transacción que el resto. Si la sacas, el progreso deja de ser lo único que sufre
la conexión retenida.

## 4 · Los dos puntos de instrumentación, y ninguno más

1. **Extracción**: el total de documentos se sabe antes de empezar, contando los
   adjuntos vigentes. `avanzarFase(EXTRACCION, total)` y un avance por documento
   —el bucle está en `TextoDelProyectoService`—.
2. **Evaluación**: el bucle por bloque de `AnalizadorDeProyecto.analizar` es el
   único sitio con denominador conocido (`bloques.size()`) y donde vive el gasto
   acumulado.

`AnalizadorDeProyecto` no puede importar `ProjectAnalysisEntity` —rompería la
frontera del módulo—. Pásale un puerto mínimo (`ProgresoDeAnalisis` con
`fase(nombre, total)` y `avanzar()`), opcional, que el ejecutor implementa
delegando en el servicio de progreso.

No instrumentes dentro de `MotorDeAnalisis` ni del adaptador HTTP: una llamada al
proveedor no es una fase, es una unidad de la fase de evaluación.

## 5 · SSE, aditivo sobre el polling que ya existe

`GET /api/v1/proyectos/{id}/analisis/eventos` con `SseEmitter`, `@PreAuthorize`
igual que el resto del módulo, y 404 antes de abrir el emisor si el proyecto es
ajeno.

- Emisores en memoria indexados por análisis, con `onCompletion`/`onTimeout`/
  `onError` que los retiran. Mismo supuesto de un solo contenedor que ya asumen
  `ControlDeTasa` y `AvisoDeEsperaExcesiva`; escríbelo como límite conocido, no
  lo resuelvas.
- Empuja al emisor después de confirmar, nunca antes: un evento que anuncia un
  progreso que un rollback deshace miente.
- Si no hay nadie escuchando, el progreso se guarda igual. SSE es un atajo, no la
  fuente de verdad.
- `GET /api/v1/proyectos/{id}/analisis` se extiende con `fase`, `progresoActual`
  y `progresoTotal`, opcionales y nulos cuando no aplican. `estado` no se toca:
  el contrato del frontend (`AnalisisProyecto` en `modelos.ts`) ya está en uso y
  este bloque es aditivo.
- Timeout generoso, y documenta el número y por qué.

## 6 · La barrida, y cómo NO empeorar el dinero

Mismo patrón que `AvisoDeEsperaExcesiva`: `@Scheduled` con cron configurable,
trabajo separado del disparador para poder probarlo con el reloj inyectado.

Criterio: `status = 'en_proceso' AND last_heartbeat_at < ahora - umbral`. Por cada
uno: marcar fallido con motivo, y devolver la ejecución solo si de verdad se
consumió una (1.5). Eso obliga a que la devolución deje de identificarse solo por
proyecto y capacidad: o pasa por la habilitación concreta, o deja marca de
devolución idempotente. Arréglalo aquí, porque esta barrida es justo el segundo
llamante que lo hace explotar.

Y arregla 1.4 de paso: el techo de gasto no puede compartir excepción con «no hay
proveedor». Un tipo propio, y el ejecutor que no devuelva ejecución cuando el
proveedor ya cobró.

Un análisis con heartbeat reciente no se toca: la barrida detecta abandono, no
duración. Y no decide nada sobre el proyecto:
`ValidacionService.decidirAutomaticamente` solo admite aprobar o devolver, y el
rechazo automático no se puede expresar a propósito. La barrida marca el análisis
y devuelve; nada más.

## 7 · Lo que NO hay que hacer

- No añadas estados a `EstadoDelAnalisis`: fase y progreso son metadatos dentro
  de `EN_PROCESO`.
- No toques `review` ni nada que mueva `ProjectStatus`.
- No instrumentes dentro del adaptador del proveedor.
- No conectes el frontend: esto es contrato para Ana.
- No implementes pub/sub ni lease distribuido: se documenta como límite.

## 8 · Orden de trabajo

1. Migración: valida solo con
   `./mvnw -o test -Dtest='InfrastructureIntegrationTest,IndicesDeClavesForaneasTest'`.
   Tardan menos de un minuto y detectan casi todo lo de esquema.
2. El enum, la entidad y el servicio de progreso: solo sus clases con `-Dtest=`.
3. La barrida y los arreglos de dinero: solo sus clases.
4. Y solo al final, `./mvnw verify` completo, UNA VEZ, para el número real.

## 9 · El estándar

Backend senior, SOLID explícito, entidades con invariantes —lo que no puede
existir no debe poder construirse—, cerrado por defecto, IDOR que responde 404 y
nunca 403, `@PreAuthorize` en cada endpoint, paginación en todo listado,
configuración que falla al arrancar si está incompleta. Comentarios que explican
por qué. Código y comentarios en español, tablas en inglés.

Y no se asegura, se audita. La entrega es el comando corrido y su salida leída,
el número real de pruebas, el fichero comprobado. Quien entrega dice también lo
que no comprobó. Si algo no se puede hacer bien, dilo y párate.

## 10 · Qué entregas

- `FaseDelAnalisis`, los métodos de la entidad, el puerto de progreso, el
  servicio con su transacción separada, el endpoint SSE, la barrida, y los
  arreglos de 1.4 y 1.5.
- Migración `V32`.
- Pruebas: transición de fase válida e inválida; progreso que no puede superar el
  total; la barrida marca fallido y devuelve solo cuando se consumió, y no toca
  un análisis con heartbeat reciente; que la barrida no invoca nada de `review`;
  que el techo de gasto no devuelve ejecución; que el endpoint de consulta expone
  fase y progreso sin romper las pruebas de M0/M1 que ya leen `estado`; y un humo
  del emisor SSE.
- `ESTADO_DEL_PROYECTO.md` y `TESTING_PENDIENTE.md`, con lo que no comprobaste
  —con seguridad, el comportamiento con más de una instancia—.
- Commit en español, imperativo, sin `Co-Authored-By`, y push a `main`.

---

# M6.A backend · Población afectada y población objetivo — JESÚS

**Abierto el 20-ago-2026, a partir de la reunión con Leandro y del recorrido por
MGA web.** Es el hueco más grande que quedó del registro de proyectos, y no es
un campo administrativo más: **es lo que alimenta el mapa de toma de decisiones
que pidió la dirección**.

## Por qué esto importa más de lo que parece

Leandro dijo dos cosas en la reunión que son el mismo requisito:

> «Yo lo formulé aquí en Galapa, pero la población que voy a impactar es Isabel
> López, en Baranoa.»

> «Él impacta a 1.800 personas… **hace falta la descripción ahí**. 1.800 personas
> de tal, la inversión, o sea, es como para tomar decisiones.»

Eso es **población objetivo con localización propia, distinta de la del
proyecto**. Sin ese dato el mapa no puede decir a cuánta gente llega un
proyecto, ni pintar la relación entre dónde se formula y a quién impacta. Todo
lo demás que falta del registro —participantes, alternativas, riesgos— mejora la
ficha; **esto es lo único que alimenta el mapa**, y por eso va primero.

## Lo que ya está hecho y no hay que rehacer

Mirado en el código antes de escribir esto:

- **`project_locations` ya distingue las dos poblaciones.** Tiene
  `is_affected_population` y `is_target_population` desde la V24, expuestas en
  `ProjectLocationEntity` y en el record `UbicacionDeProyecto`
  (`poblacionAfectada`, `poblacionObjetivo`). El sembrador de demo ya las marca.
- Por tanto **no hay que crear ninguna tabla de ubicaciones de población**. Lo
  que falta es solo la **cuantificación**: de qué tipo es esa población, cuánta
  es, y de dónde sale el dato.

## 1 · Migración V33

La última es la V32, así que esta es la V33.

```sql
CREATE TABLE project_populations (
    id              BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    project_id      BIGINT       NOT NULL,
    kind            VARCHAR(20)  NOT NULL,
    population_type VARCHAR(40)  NOT NULL,
    amount          INTEGER      NOT NULL,
    source          VARCHAR(300) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_project_populations_project FOREIGN KEY (project_id)
        REFERENCES projects (id) ON DELETE RESTRICT,
    CONSTRAINT uq_project_populations_kind UNIQUE (project_id, kind),
    CONSTRAINT ck_project_populations_kind
        CHECK (kind IN ('afectada', 'objetivo')),
    CONSTRAINT ck_project_populations_amount CHECK (amount > 0)
);
```

**Una fila por tipo y proyecto**, de ahí el `UNIQUE`. Es la forma de MGA: cada
población tiene **un** tipo, **un** número y **una** fuente, y puede tener
**varias** localizaciones, que ya viven en `project_locations`.

`ON DELETE RESTRICT` como el resto del esquema: un proyecto no se borra, se
archiva.

## 2 · Dos reglas que hay que respetar

**La fuente de la información es obligatoria.** En MGA lo es, y aquí más: un
número de población sin fuente es una cifra inventada, y sobre esa cifra se va a
pintar el mapa con el que alguien toma decisiones de inversión. Si nadie puede
decir de dónde salen las 1.800 personas, el tablero no vale nada. `NOT NULL` y
además no vacía en el dominio.

**La población objetivo no puede superar a la afectada.** Es regla de MGA y del
sentido común: no se interviene sobre más gente de la que el problema afecta. Va
como **validación de dominio**, no como restricción de base, porque cruza dos
filas. Mensaje en español que diga las dos cifras, no un «valor inválido».

Es de la misma familia que las cardinalidades de la cadena de valor: reglas que
se comprueban sin IA y que son el diferenciador real del sistema frente a un
formulario cualquiera.

## 3 · Alcance por capa

| Capa | Qué |
|---|---|
| Base | La V33 de arriba |
| Dominio | Entidad, record y la validación de objetivo ≤ afectada |
| Servicio | Guardado dentro del borrador, con el resto de la ficha |
| API | Los campos en el guardado y en la ficha del proyecto |
| Ficha mínima | La población pasa a ser obligatoria para poder **enviar** |
| Pruebas | Dominio y API |

## 4 · El aviso de contrato que hay que leer antes de tocar nada

El frontend necesita un paso nuevo, **Población**, entre *Ubicación* y *Punto en
el mapa*. Y ahí está el riesgo:

**`PasoDeBorrador` es contrato entre servidor y cliente.** Hoy vale
`identificacion | formulacion | ubicacion | punto | documentos | envio`, y el
`pasoGuardado` de cada borrador se persiste con uno de esos valores. Si el paso
nuevo se añade en un lado y no en el otro, **los borradores existentes fallan al
abrirse**, no al compilar.

Hay que añadirlo en los dos lados a la vez, y decidir qué pasa con los
borradores que ya tienen `pasoGuardado` posterior a *ubicacion*: lo razonable es
que se abran donde estaban y el paso nuevo aparezca sin rellenar, no que se les
retroceda.

## 5 · Lo que este bloque NO incluye

Del recorrido por MGA salieron cuatro huecos. Este bloque cierra **uno**. Los
otros tres quedan anotados y van después, porque mejoran la ficha pero **ninguno
alimenta el mapa**:

- **Participantes** — quién interviene y con qué papel.
- **Indicadores del objetivo general** — nombre, unidad, meta y fuente de
  verificación. Hoy los indicadores cuelgan de productos, no del objetivo
  general.
- **Alternativas de la solución.**

Y de la sección *Preparación* de MGA se decidió tomar solo **Riesgos** más
adelante. **Ingresos y beneficios, Préstamos y Depreciación no se hacen**: son
evaluación financiera de inversión pública —flujo de caja, VPN, TIR— y un
proyecto académico no tiene eso. Pedirlo espantaría al autor en el paso tres.
Leandro fue explícito: «no es necesario llegar a seguir con esa misma línea».

## Verificación

No se cierra con «hecho». Se cierra con:

- La V33 aplicada y `flyway_schema_history` en 33.
- Una prueba que demuestre que **objetivo > afectada se rechaza**, con el mensaje
  que ve el autor.
- Una prueba de que **enviar sin población da 422** con el campo en la lista de
  faltantes, igual que el resto de la ficha mínima.
- El número de pruebas real, no «pasan todas».
- Y lo que no se pudo comprobar, anotado en `TESTING_PENDIENTE.md`.
