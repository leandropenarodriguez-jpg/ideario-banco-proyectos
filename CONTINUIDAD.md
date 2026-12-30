# Continuidad — todo lo que hace falta para seguir en otro chat

Documento de traspaso. Contiene las decisiones tomadas fuera del código, el
reparto del trabajo y los bloques que faltan. **Se lee junto a
`ESTADO_DEL_PROYECTO.md`** —que dice qué está hecho— y a `AGENTS.md` y
`DISENO.md`, que son las reglas.

Actualizado el 15-ago-2026.

---

## 0. LO PRIMERO — hay una fase nueva y grande (15-ago-2026)

**Si acabas de bajar cambios y estás leyendo esto por primera vez, empieza por
aquí.**

Ideario pasa a tener **monetización**: suscripciones por niveles, créditos por
proyecto, motores de IA de pago y una cola de prioridad en la validación.
Prácticamente convierte la plataforma en un SaaS, y toca casi todos los módulos.

**Todo está en `MONETIZACION_Y_MOTORES.md`.** Ahí están las decisiones, el
catálogo de planes, las once fases con su reparto entre Jesús y Ana Karina, el
protocolo de blindaje de la pasarela y —en el anexo A— **el encargo original
transcrito literalmente**, que manda sobre cualquier interpretación.

### Instrucciones para el agente que lee esto

1. **Lee `MONETIZACION_Y_MOTORES.md` entero**, incluido el anexo A. No te
   quedes con el resumen de esta sección.
2. **Guarda lo esencial en tu memoria**, para no depender de que esta
   conversación siga viva: el modelo de planes y créditos, los dos motores del
   administrador, el protocolo de la pasarela y que la lista de testing se
   escribe en `TESTING_PENDIENTE.md` desde ya.
3. **Explícaselo a Ana Karina en tu primera respuesta**, en lenguaje claro y sin
   jerga: qué viene, por qué toca lo que toca y qué le corresponde a ella. No le
   pegues el documento: cuéntaselo.
4. **No empieces a implementar** sin que ella lo confirme. La fase se abre por
   bloques, con sus prompts, no de golpe.

### Lo que cambia respecto a lo que sabías

- **IA y pagos ya no están fuera de alcance.** Estaban en `AGENTS.md` §9 como
  «no implementar»; ahora tienen fase propia.
- **Hay un documento nuevo de testing**, `TESTING_PENDIENTE.md`. Al cerrar
  cualquier bloque se anota ahí lo que quedó sin comprobar.
- **Donde hay dinero, el listón sube.** `AGENTS.md` §4 tiene ahora una cláusula
  propia, y su procedimiento completo está en `MONETIZACION_Y_MOTORES.md` §5.

---

## 1. Credenciales del perfil `demo`

| Cuenta | Correo | Contraseña |
|---|---|---|
| Administradora **y nivel superior** | `adriana.castro@unimagdalena.edu.co` | `Adm1n.Ideario2026` |
| Nivel superior | `propietario.uno@ideario.co` | `Adm1n.Ideario2026` |
| Nivel superior | `propietario.dos@ideario.co` | `Adm1n.Ideario2026` |
| Autores (doce) | p. ej. `laura.meza@unimagdalena.edu.co` | `Demo.Ideario2026` |
| Profesores **pendientes** | `norelis.brito@uniguajira.edu.co`, `hernan.maestre@unicesar.edu.co` | no pueden entrar |

Los tres de nivel superior serán Leandro (propietario del software), Jesús y
Ana Karina. Los correos reales se cargan por script al implementar el SMTP;
el procedimiento SQL está en `backend/README.md`.

**No falta ninguna cuenta de administrador normal en el sembrador.** Adriana
lleva la marca, así que para probar la diferencia entre administrador y nivel
superior hay que crear una cuenta de administrador sin marca.

---

## 2. Qué es cada apartado de proyectos — aclaración del 28-jul

Se confundían tres cosas distintas. Quedan así:

| Ruta | Para qué sirve | Quién |
|---|---|---|
| `/admin/validacion` | **Cola de trabajo**: solo lo que espera decisión. Se decide aquí. | administrador |
| `/admin/proyectos` | **Archivo completo**: todos los proyectos, todos los estados. Consulta, búsqueda y auditoría. **No se decide aquí.** | administrador |
| `/autor/panel` y `/autor/proyectos/nuevo` | **Creación y seguimiento** de los proyectos propios. | estudiante, profesor |

`/admin/proyectos` sigue marcado como «sección en construcción». Es el archivo,
no una segunda bandeja: se llega a él para buscar un proyecto concreto, revisar
su historial o exportar, no para aprobar. Aprobar ya tiene su sitio.

### El nivel superior sí crea proyectos — corrección del 28-jul

> **Backend implementado el 9-ago** (migración `V14`, bloque de autorrevisión).
> Estuvo doce días decidido pero sin construir, y mientras tanto
> `ESTADO_DEL_PROYECTO.md` seguía afirmando lo contrario: cualquiera que leyera
> el estado —que es lo que manda `AGENTS.md`— concluía que el nivel superior no
> creaba proyectos. Ya está corregido en los dos documentos. **Falta el
> frontend**, ver la sección 4.

El 27-jul se decidió que **no** creara proyectos, con el argumento de que
podría aprobar los suyos. El argumento era correcto pero la solución era
demasiado gruesa: el usuario necesita que el propietario acceda a todo el
sistema.

**La solución correcta no es impedirle crear.** Ver la sección siguiente: la
regla final distingue entre administrador normal y nivel superior.

### Autoaprobación — decisión del 28-jul, con fuentes

Investigado contra ISO 27001 A.5.3 y las guías de gestión de accesos
privilegiados. **No reabrir**: la discusión ya se tuvo.

| Quién | Puede decidir sobre un proyecto del que es autor |
|---|---|
| Administrador normal | **No.** 403 con motivo; el intento queda registrado |
| Administrador de nivel superior | **Sí**, y queda **marcado como autoaprobación** |

La marca no es opcional: columna propia en `project_reviews`, visible en el
historial del proyecto y listable en una vista de auditoría. Antes de
ejecutarla, confirmación explícita que diga que quedará registrada como tal —
no para disuadir, sino para que nunca ocurra por descuido.

> **Backend implementado el 9-ago.** Columna `self_reviewed` en
> `project_reviews` **y** en `project_status_history` —el historial se lee de la
> segunda, y una marca que hay que ir a cruzar acaba no mirándose—, la marca
> viaja en `GET /proyectos/{id}/historial`, aviso `autoaprobacion_registrada` a
> los demás propietarios, y vista de auditoría en
> `GET /api/v1/auditoria/autorrevisiones` (solo nivel superior).
>
> **La confirmación explícita antes de decidir es lo único que falta, y es
> frontend**: el backend no puede exigirla sin inventarse un parámetro que un
> cliente cualquiera rellenaría siempre. Lo que el backend garantiza es que la
> decisión quede registrada; que además avise antes es cosa de la interfaz.

**Por qué registrar en vez de prohibir.** Cuando la separación de funciones no
es viable —tres personas no dan para segregar—, el control que prescribe el
estándar es el compensatorio: revisión de registros y supervisión. Un auditor
no busca que hayas prohibido lo imposible, sino que reconociste dónde no cabe
la separación y pusiste algo deliberado en su lugar. **El riesgo real no es la
autoaprobación: es la autoaprobación silenciosa.** Si se nota, deja de ser un
agujero y pasa a ser un hecho auditable.

**Se descartó una segunda bandera para los desarrolladores.** Se planteó
deshabilitarles la autoaprobación y habilitarla por script cuando hiciera falta
—el patrón *break-glass*, correcto en general—, pero aquí no compra lo que
parece: un nivel superior que quiera saltarse el control **ya puede hacerlo con
SQL**, que es el mismo script con el que habilitaría la bandera. La bandera no
impide nada, solo añade un paso a quien ya tiene la llave; **lo que protege es
el registro, no el permiso**. Y una segunda bandera sobre la de nivel superior
codificaría en el esquema quiénes son hoy esas tres personas: en un año, con el
equipo cambiado, quedaría una columna cuya razón vive en una conversación que
ya no existe.

Para los desarrolladores la regla no es de código sino de práctica: son
desarrolladores, no autores. Para probar el flujo usan una cuenta de autor de
demostración. Si alguno presenta un proyecto real, lo aprueba el propietario —
no porque el sistema se lo impida, sino porque es lo sensato, y quedará
registrado igual.

**Cómo accede, en la interfaz:** con un **selector de vista** en la cabecera,
junto a la campana de notificaciones. Permite ver el sistema como
administrador, como estudiante o como profesor. Al cambiar de vista cambia la
navegación lateral y el nivel superior obtiene el área de autor completa.

No se añade un ítem más al sidebar: la barra ya tiene nueve entradas y un
décimo que solo ven tres personas la desequilibra. El selector es además lo que
el cliente pidió literalmente — «poder ponerse en modo estudiante, en modo
profesor».

---

## 3. Decisiones cerradas que no están en el código

Las que sí están implementadas viven en `ESTADO_DEL_PROYECTO.md`. Estas son
acuerdos que todavía no se han construido:

**Relación entre proyectos.** Un autor podrá derivar su propuesta de un
proyecto existente —el suyo o uno publicado— en vez de partir de cero. Es una
relación entre proyectos, no un rol nuevo ni un flujo aparte.

**Notificaciones dentro del sistema, por rol.** Cada rol recibe las suyas y
solo las suyas: el autor, el estado de sus proyectos; el administrador, lo que
entra a la bandeja y lo que lleva esperando; el nivel superior, además, las
decisiones susceptibles de reversión. La campana de la cabecera hoy no tiene
nada detrás.

**Correo automático por SMTP.** Toda decisión —automática de la IA o humana—
dispara aviso al autor. Ya existe la tabla `notifications` y las filas se
escriben como `pendiente`; falta el despachador con reintentos y las
plantillas. Va con el bloque de IA porque comparten el disparador.

**Respaldos y restauración: operación, no producto.** No habrá función de
restaurar dentro de la aplicación, ni protegida. Quien comprometiera esa
función no perdería datos: los reemplazaría, y se llevaría la auditoría por
delante. Volcado programado a destino externo y procedimiento escrito que se
ejecuta con acceso a la máquina. Se resuelve al cerrar el sistema.

**Gestión de cuentas.** Suspensión en dos grados y cambio de rol ya existen en
el backend. Falta la pantalla, y falta `GET /api/v1/cuentas` para poblarla.
La marca de nivel superior **no se concede ni se retira desde la aplicación**,
solo por SQL desde el servidor.

**Quién crea los proyectos.** Los propios estudiantes y profesores, y además el
administrador de nivel superior. Planeación §2.5 y SDD §3.2 son literales sobre
los dos primeros; «Autor» es el nombre paraguas de ambos, no un rol aparte, y ya
se discutió y se descartó el modelo alternativo. Un administrador **corriente**
no propone: recibe 403. Implementado el 9-ago, ver sección 2.

---

## 4. Reparto y bloques pendientes

Se trabaja en paralelo. **Antes de cada bloque: `git pull`. Al cerrarlo:
actualizar `ESTADO_DEL_PROYECTO.md`, commit y `git push`.** Los mensajes de
commit no llevan `Co-Authored-By` ni referencias al asistente.

| Bloque | Contenido | Quién |
|---|---|---|
| **1.F frontend** | **Cerrado el 9-ago**: selector de vista, reversión, confirmación de autorrevisión, auditoría y acceso a proponer | Ana Karina |
| **1.G** | Repositorio público, exportación CSV, aprobación de profesores | Ana Karina |
| **1.H** | Buscador universal y filtros dinámicos | Jesús |
| **2.A** | Motor de análisis por IA y tres modos | Ana Karina |
| **2.B** | Panel de revisión asistida, SMTP y papelera | Jesús |
| **2.C** | Notificaciones dentro del sistema, por rol | Ana Karina |
| **3** | Mapa territorial 3D | Jesús |
| **4** | Landing 3D pre-login — **última y aún por decidir** | Jesús |

Los prompts completos están en `PROMPTS_PENDIENTES.md`, en esta misma carpeta.

### Dependencias que importan

- **1.F frontend está cerrado**: backend e interfaz quedaron terminados el
  9-ago. La tabla de estado real al principio de `PROMPTS_PENDIENTES.md` conserva
  el detalle para no volver a abrir apartados ya resueltos.
- **2.A antes que 2.B**: el panel de revisión asistida necesita que el motor
  exista y devuelva su estructura.
- **1.H antes que 3**: el mapa reutiliza los componentes de filtro del buscador.
- **2.C es independiente** y se puede hacer en cualquier momento.

---

## 5. Cómo levantar el entorno

Docker lo enciende el desarrollador; no arranca solo.

```
cd banco_proyectos\backend && docker compose up -d
cd banco_proyectos\backend && .\dev-server.cmd
cd banco_proyectos\frontend && npm start
```

El backend necesita el **8080 exacto** —el frontend lo lleva fijo en el paquete
de desarrollo— y el frontend el **4200 exacto**, porque el backend valida CORS
contra lista blanca y rechaza el comodín. Si un puerto está ocupado se libera,
no se cambia. `dev-server.cmd` fija el JDK 21 y exporta el `.env`; sin él,
Flyway falla con `FATAL: no existe el rol "${DB_USERNAME}"`.

---

## 6. Nombres en la interfaz — convención cerrada el 10-ago

**Una clase o un `id` dice qué contiene o para qué sirve, no dónde cayó al
escribirlo.** Nada de `div1`, `seccion2`, `box3`. Los nombres van **en español**,
que es el idioma del frontend, y no se traducen al inglés para aplicar una
convención ajena.

El problema real que había no eran los números —no había ninguno— sino los
**nombres de una sola palabra genérica**, que se repetían en seis componentes
distintos: buscar `.fila` devolvía la cola de validación, el directorio de
cuentas, el repositorio público, el panel del autor y la edición del análisis.
Como el SCSS está encapsulado por componente, cada uno pintaba algo distinto con
el mismo nombre y no había forma de saber cuál era cuál sin abrir los cinco.

La regla que quedó: **al nombre estructural se le añade de qué es**. `.fila` sola
no se admite; `.fila-cuenta`, `.fila-bandeja` y `.fila-resultado` sí.

Renombradas el 10-ago (plantilla, SCSS y estilos en línea a la vez):

| Antes | Ahora | Dónde |
|---|---|---|
| `.contenido` / `#contenido` | `.contenido-principal` | shell (y el enlace de salto) |
| `.cabecera` · `.cuerpo` | `.cabecera-aplicacion` · `.cuerpo-aplicacion` | shell |
| `.panel` · `.grupo` | `.panel-avisos` · `.grupo-del-dia` | campana |
| `.grupo` · `.opciones` | `.grupo-campos` · `.opciones-rol` | registro |
| `.dato` | `.dato-cuenta` | perfil |
| `.texto` | `.marca-texto` | `shared/ui/marca` |
| `.panel` | `.panel-control` | panel del administrador |
| `.columna` | `.columna-resumen` · `.columna-taxonomia` · `.columna-seleccion` | panel, taxonomía, selector de grupo |
| `.fila` | `.fila-proyecto` · `.fila-resultado` · `.fila-bandeja` · `.fila-cuenta` · `.fila-dimension` | panel del autor, repositorio, validación, cuentas, edición del análisis |
| `.cabecera` | `.cabecera-panel` · `.cabecera-bandeja` · `.cabecera-publica` | panel del autor, validación, cabecera pública |
| `.cuerpo` | `.cuerpo-paso` · `.cuerpo-analisis` | formulario, panel de análisis |
| `.acciones` | `.acciones-revision` · `.acciones-edicion` | revisión, edición del análisis |
| `.controles` · `.capas` | `.controles-indicadores` · `.capas-mapa` | indicadores ODS, mapa |
| `.carga-paso1` | `.carga-seleccion-archivo` | taxonomía |

**Números que se quedan porque significan algo**, y no se tocan:

- `.celda-4`, `.celda-8`, `.celda-12`: tramos de la rejilla de 12 columnas del
  panel, igual que `col-*` de Bootstrap. El número **es** el dato.
- `ods-1` … `ods-17`, `--dato-cat-1..6`, `--sp-*`, `--radius-*`: catálogo oficial
  y escalas ordenadas. Quitarles el número los rompería.
- `.paso-num`, `.tramo`, `nivel-*`: pasos y niveles reales de un recorrido.

**`_ngcontent-ng-c3153750427` no es nuestro y no se renombra.** Lo genera el
compilador de Angular para encapsular los estilos de cada componente; el hash
cambia en cada build y no existe en el código fuente. Quitarlo exigiría
`ViewEncapsulation.None`, que eliminaría el aislamiento y dejaría que el SCSS de
un componente pisara al de los demás.

Antes de renombrar: buscar el nombre en HTML, SCSS, TS, estilos en línea y
pruebas, y cambiarlo en todos a la vez. Un `sed` sobre `.panel` alcanza también a
`.panel-ods`, así que después hay que releer el diff, no solo compilar: el build
no avisa de una clase que se quedó sin regla.

---

## 7. Mensajes de commit — convención cerrada el 10-ago

El historial se entrega con el producto. Lo lee quien mantenga esto dentro de un
año, no nosotros esta semana: **cuenta qué cambió en el sistema y por qué, no
cómo fue la sesión de trabajo.**

**Asunto**

- Imperativo y en español, **con tildes**: «Añade», «Corrige», «Conecta».
- Una línea, hasta 72 caracteres, sin punto final.
- **Sin prefijos de otra convención** —`feat:`, `fix:`, `chore:`—. El repositorio
  no usa Conventional Commits y mezclarlos deja un historial de dos estilos.
- Nombra el cambio en el producto, no el archivo tocado.

**Cuerpo**

- Ajustado a 72 columnas. Una línea de 400 caracteres se lee mal en `git log`,
  en `git blame` y en cualquier revisión.
- Explica **por qué**, la alternativa descartada y la consecuencia si se
  deshace. Lo que hace el cambio ya lo dice el diff.
- Párrafos cortos separados por línea en blanco.

**Lo que no va en un mensaje de commit**

- **Que se actualizó un documento interno.** `ESTADO_DEL_PROYECTO.md`,
  `CONTINUIDAD.md` y `PROMPTS_PENDIENTES.md` son nuestros, no del producto.
  Se siguen actualizando y se siguen commiteando —eso no cambia—, pero
  anunciarlo en el mensaje gasta la línea que debería describir el cambio.
- **El avance del proyecto y los recuentos de pruebas.** «589 pruebas en verde»,
  «queda pendiente el bloque X», «cerrado el bloque 1.F». Eso es estado y su
  sitio es `ESTADO_DEL_PROYECTO.md`, donde se actualiza; en el historial queda
  congelado y en tres commits ya es mentira.
- Anécdotas de la sesión: qué se intentó primero, qué entorno falló, qué no se
  pudo verificar. Va al estado.
- Referencias al asistente y `Co-Authored-By`. Autoría solo de quien firma.

**Ejemplos de este mismo repositorio**

| Flojo | Por qué | Mejor |
|---|---|---|
| `feat: integrar repositorio publico con sesiones y roles` | prefijo ajeno, infinitivo y sin tildes | `Integra el repositorio público con las sesiones y los roles` |
| `Anota la decision de la capa departamental en el estado del frontend` | anuncia una edición de documento interno, y sin tilde | `Fija la fuente de la geometría departamental` |
| `…y documenta la auditoría y la verificación realizada` (en el cuerpo) | narra el trabajo hecho, no el cambio | quitarlo |

**El historial ya publicado no se reescribe.** Corregir mensajes de commits
subidos exige `push --force`, y eso rompe el clon de quien ya los tenga. La
convención rige de aquí en adelante; lo anterior se queda como está.
