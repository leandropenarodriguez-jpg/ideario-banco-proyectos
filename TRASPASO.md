# Traspaso completo de Ideario

**Este archivo existe para que el proyecto se pueda continuar desde cero en otro
chat y en otra máquina, sin perder nada.** Contiene el contexto, la forma de
trabajar, todas las decisiones cerradas, el estado real y los prompts ya
ensamblados listos para copiar.

Escrito el 10 de agosto de 2026. Si algo aquí contradice a
`ESTADO_DEL_PROYECTO.md`, **manda `ESTADO_DEL_PROYECTO.md`**: aquel se actualiza
al cerrar cada bloque y este se escribió una vez.

---

# ÍNDICE

1. Qué es Ideario y quién lo hace
2. Cómo encontrar el proyecto en cualquier máquina
3. Cómo levantar el entorno
4. Credenciales
5. **PROMPT 1** — para que un chat nuevo lea todo y entre en contexto
6. **PROMPT 2** — cómo trabajamos, y es obligatorio
7. **PROMPT 3** — la skill de diseño, dónde está y cómo usarla
8. Todas las decisiones cerradas
9. Estado real del proyecto
10. Lo que falta, por bloques
11. **PROMPT 4** — diseño del mapa, pendiente ahora mismo
12. Fases nuevas ya acordadas pero no empezadas

---

# 1. Qué es Ideario y quién lo hace

Plataforma web de banco, repositorio y gestión de proyectos académicos del
**Caribe colombiano**. Estudiantes y profesores registran proyectos mediante una
ficha estructurada y documentos adjuntos; un administrador los valida, observa,
aprueba, rechaza o devuelve; los aprobados se publican en un repositorio público
consultable con búsqueda, filtros y mapa territorial.

**El valor no está en almacenar archivos**: está en que la ficha queda
estructurada campo por campo, que es lo que habilita el análisis por IA sin
rehacer el sistema.

Es un encargo con cliente. El cliente es **el ingeniero Leandro**, propietario
del software. Lo desarrollan dos personas en paralelo sobre el mismo
repositorio:

| Persona | Área |
|---|---|
| **Jesús Capataz** | Frontend (Angular) + auditoría de todo el código |
| **Ana Karina Rivera** | Backend (Spring Boot) |

Además se usa **Codex** para bloques grandes, y su trabajo **siempre se audita**
abriendo los archivos y ejecutando, nunca leyendo su informe.

**Pila:** Java 21 · Spring Boot 3.5.16 · PostgreSQL 16 · MinIO · Flyway ·
Maven · Testcontainers. Frontend Angular 21 standalone, señales, zoneless,
`OnPush`, es-CO, fuentes autoalojadas.

---

# 2. Cómo encontrar el proyecto en cualquier máquina

El repositorio está en GitHub:

```
https://github.com/CoWeb-Official/banco_proyectos.git
```

En la máquina actual vive en:

```
C:\Users\jesus\OneDrive\Desktop\IDEARIOO\banco_proyectos
```

**Ojo: ya se movió una vez.** Antes estaba en `Desktop\banco_proyectos`. Si no
está donde dice arriba, búscalo por el nombre de la carpeta o clónalo de nuevo.
No supongas la ruta: compruébala.

Estructura:

```
banco_proyectos/
├── AGENTS.md                reglas permanentes de ingeniería (léelo siempre)
├── DISENO.md                reglas de interfaz (antes de tocar frontend)
├── CONTINUIDAD.md           decisiones fuera del código, reparto, credenciales
├── ESTADO_DEL_PROYECTO.md   estado real, se actualiza al cerrar cada bloque
├── PROMPTS_PENDIENTES.md    los bloques que faltan, listos para pasar
├── TRASPASO.md              este archivo
├── documentacion/           SDD, Planeación y Cotización, Contexto Maestro, E-R
├── backend/                 Java 21 · Spring Boot 3.5 · PostgreSQL · MinIO
└── frontend/                Angular 21 · TypeScript
```

---

# 3. Cómo levantar el entorno

**Docker lo enciende el desarrollador a mano. No arranca solo, y así se quiere.**
Se configuró una vez el arranque automático con Windows y el usuario lo rechazó
expresamente.

Todo de una vez, desde PowerShell:

```powershell
& "C:\Users\jesus\OneDrive\Desktop\IDEARIOO\banco_proyectos\iniciar-ideario.ps1"
```

El script es idempotente y **comprueba que quien ocupa el puerto sea Ideario**,
no solo que el puerto esté ocupado. Esa comprobación se añadió el 9-ago después
de perder una sesión entera depurando: el 4200 lo tenía el `ng serve` de otro
proyecto del usuario, el script lo dio por bueno, el frontend de Ideario nunca
arrancó y el fallo llegó disfrazado de error del backend.

Pieza a pieza, en tres ventanas, **como alternativa y no como pasos**:

```powershell
Set-Location "...\banco_proyectos\backend"; docker compose up -d
& "...\banco_proyectos\backend\dev-server.cmd"
Set-Location "...\banco_proyectos\frontend"; npm start
```

`dev-server.cmd` fija JDK 21 por su cuenta —el del sistema es el 17 y no
compila— y carga el `.env`. Arranca con perfiles `local,demo`: `local` abre CORS
y la documentación OpenAPI, `demo` siembra los datos. Sin `demo` la base queda
vacía.

La aplicación queda en `http://localhost:4200` y la API en
`http://localhost:8080`.

**Los servidores se quedan corriendo.** No se detienen salvo orden expresa.

Si el 8080 se queda ocupado por un Java colgado:

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

---

# 4. Credenciales del perfil `demo`

| Cuenta | Correo | Contraseña |
|---|---|---|
| Administradora **y nivel superior** | `adriana.castro@unimagdalena.edu.co` | `Adm1n.Ideario2026` |
| Nivel superior | `propietario.uno@ideario.co` | `Adm1n.Ideario2026` |
| Nivel superior | `propietario.dos@ideario.co` | `Adm1n.Ideario2026` |
| Autor | `laura.meza@unimagdalena.edu.co` | `Demo.Ideario2026` |
| Profesores pendientes | `norelis.brito@uniguajira.edu.co` | no pueden entrar, es a propósito |

**Trampa conocida:** el sembrador **no tiene ningún administrador corriente**.
Adriana lleva la marca de nivel superior. Para probar la diferencia entre
administrador y nivel superior hay que crear una cuenta de administrador sin
marca a mano.

Los tres de nivel superior serán Leandro, Jesús y Ana Karina. Los correos reales
se cargan por script; el procedimiento SQL está en `backend/README.md`.

---

# 5. PROMPT 1 — para que un chat nuevo lea todo y entre en contexto

Se pasa **primero**, tal cual. No se pide nada más hasta que responda.

```
Vas a trabajar en Ideario, una plataforma de banco y repositorio de proyectos
académicos del Caribe colombiano. El repositorio está en:

    C:\Users\jesus\OneDrive\Desktop\IDEARIOO\banco_proyectos

Si no está ahí, búscalo por el nombre de carpeta "banco_proyectos" o clónalo de
https://github.com/CoWeb-Official/banco_proyectos.git — ya se movió una vez, así
que comprueba la ruta en vez de suponerla.

Este es un chat nuevo y no tienes nada de contexto. Antes de escribir una sola
línea de código vas a leerlo todo. NO IMPLEMENTES NADA EN ESTE TURNO. Si te
entran ganas de proponer una mejora, anótala y sigue leyendo.

PRIMERO: git pull origin main. El repositorio está vivo y hay varias personas
trabajando en él.

1. DOCUMENTOS DEL CLIENTE — carpeta documentacion\

   - "Contexto Maestro - Plataforma Banco y Repositorio de Proyectos.pdf"
   - "Planeacion y Cotizacion Banco de Proyectos (2).docx"  (alcance y costes)
   - "SDD_Arquitectura_y_Casos_de_Uso.docx"  (arquitectura, casos de uso)
   - "modelo_entidad_relacion_banco_proyectos.html"  (modelo entidad-relación)

   Estos documentos MANDAN sobre cualquier suposición tuya. Si el código y el
   documento se contradicen, no elijas: dilo.

   Para los .docx usa pandoc, que está instalado (pandoc 3.10). No intentes
   parsearlos con python: la instalación de python de esta máquina da problemas.

2. DOCUMENTOS DE INGENIERÍA DEL REPOSITORIO — todos, enteros, en este orden:

   - AGENTS.md              reglas permanentes; son obligatorias, no consejos
   - ESTADO_DEL_PROYECTO.md dónde está todo hoy, y qué NO está
   - CONTINUIDAD.md         decisiones cerradas y por qué; hay cosas que no se
                            reabren y ahí se explica el motivo
   - TRASPASO.md            el traspaso completo, con todas las decisiones
   - DISENO.md              reglas de interfaz
   - PROMPTS_PENDIENTES.md  los bloques de trabajo que faltan
   - README.md y backend\README.md

3. EL ESQUEMA DE DATOS

   Todas las migraciones de backend\src\main\resources\db\migration, en orden,
   de la V1 a la última. Están comentadas y los comentarios explican decisiones,
   no solo el DDL. Léelos.

4. TODAS LAS CLASES DEL BACKEND

   backend\src\main\java\com\ideario\banco. Está organizado por funcionalidad,
   no por capas. Recorre módulo por módulo: analysis, attachment, auth, catalog,
   dashboard, demo, export, geo, notification, ods, project, publicrepo, review,
   shared, taxonomy, territorial, user.

   Presta atención especial a:
   - project\domain\ProjectStatus.java — la máquina de estados y sus actores
   - project\service\ProyectoService.java
   - review\service\ValidacionService.java
   - shared\security y shared\error

5. EL FRONTEND

   frontend\src\app. Angular 21 standalone, signals, zoneless, OnPush.
   Recorre core\, layout\ y features\ completos, y los tokens de diseño en
   frontend\src\styles\_tokens.scss.

6. LAS PRUEBAS

   backend\src\test. Te dicen qué comportamiento está garantizado hoy mejor que
   ninguna documentación.

CUANDO TERMINES, y solo entonces, respóndeme con:

  a) Qué hace el sistema, en tus palabras, en un párrafo.
  b) El mapa de módulos del backend y de qué es dueño cada uno.
  c) La máquina de estados del proyecto: estados, transiciones y quién puede
     hacer cada una.
  d) Las cinco decisiones de arquitectura que más condicionan lo que se puede
     construir encima, y por qué.
  e) Tres contradicciones, huecos o riesgos que hayas encontrado leyendo. Si no
     encuentras ninguno, es que no has leído con suficiente atención: hay deuda
     documentada y también deuda sin documentar.
  f) Qué NO has podido leer y por qué.

No me des un resumen genérico que podrías haber escrito sin abrir los archivos.
Cita rutas y nombres concretos. Espera mi siguiente mensaje antes de tocar nada.
```

---

# 6. PROMPT 2 — cómo trabajamos, y es obligatorio

Se pasa **después** de que responda al prompt 1.

```
Ya tienes el contexto. Ahora la forma de trabajar, que es tan obligatoria como
los requisitos. Léela entera antes de responder.

PROTOCOLO, porque somos varios sobre el mismo repositorio

  ANTES de cada bloque:   git pull origin main y releer ESTADO_DEL_PROYECTO.md
  DESPUÉS de cada bloque: actualizar ESTADO_DEL_PROYECTO.md con lo que probaste
                          DE VERDAD y la deuda que dejas abierta, commit y push

Los mensajes de commit van en español, en imperativo, y SIN "Co-Authored-By" ni
ninguna referencia a un asistente. El autor es el desarrollador y nadie más.
Esto ya obligó una vez a reescribir el historial: no lo repitas.

REGLA DE ORO: lo que ya está aprobado NO se toca. Si algo que vas a hacer
obliga a cambiar una parte que el usuario ya dio por buena, avísale ANTES de
tocarla, no después.

NIVEL DE CALIDAD: más que senior. No es una frase, es el listón.

  - SOLID de verdad, no citado. Cada clase con una razón para cambiar.
  - Package by feature, nunca por capas. Ningún módulo toca las tablas de otro:
    se piden datos, no entidades. Las entidades JPA no cruzan la frontera.
  - Entidades con invariantes: factorías estáticas, sin setters públicos. Un
    objeto inválido no debe poder existir.
  - Enums cerrados que espejan los CHECK de la base, con AttributeConverter.
  - Escalable y extensible: cuando se añada un módulo nuevo, que encaje sin
    reescribir lo anterior.
  - Comentarios solo donde hagan falta, y que expliquen POR QUÉ, no QUÉ. Un
    comentario que repite el código es ruido. Mira los que ya hay: ese es el
    tono.
  - Nada de código muerto, nada cableado que debería ser configurable, nada de
    TODO sin dueño.

CIBERSEGURIDAD, en todo lo que escribas, siempre:

  - Cerrado por defecto. Lo que no está explícitamente permitido, se deniega.
  - IDOR responde 404, nunca 403: un 403 confirma que el recurso existe.
  - Triple barrera: @PreAuthorize + comprobación por identidad en el servicio +
    restricción en la base. Que olvidar una no abra el sistema.
  - Los permisos se comprueban contra la fila de la cuenta, NUNCA contra una
    autoridad del token: un permiso que viaja en el token sobrevive a que se le
    retire, y un JWT sigue diciendo ROLE_ADMINISTRADOR después de quitar el rol
    o suspender la cuenta.
  - Nada de "cambiar rol" como atajo. Los roles son un enum cerrado.
  - Configuración que falta = arranque que falla (fail-fast), nunca un valor por
    defecto silencioso.
  - Ficheros validados por magic bytes, no por extensión ni por Content-Type.
  - Al log va la traza con un identificador de incidente; al cliente, un mensaje
    que no filtre nada interno.
  - Todo listado paginado y con tope máximo.
  - Los identificadores viajan como string en JSON: un bigint mayor que 2^53
    pierde precisión en JavaScript.
  - Máquina de estados con actor autorizado, no con banderas sueltas.

CÓMO QUIERO QUE ME RESPONDAS

  - Verifica antes de afirmar. "Compila" solo si lo compilaste; "pasa" solo si
    lo ejecutaste, y pega la salida. Generar una prueba y no mirarla no cuenta
    como comprobar.
  - Audita código, no informes. Si otro agente entregó algo, abre los archivos.
  - Si algo del encargo está mal planteado, dilo antes de construirlo. Prefiero
    una objeción a un sí complaciente.
  - Autoaudítate en voz alta: si te das cuenta de que algo que hiciste está mal,
    dilo tú antes de que lo encuentre yo.
  - Si te encuentras una decisión ya tomada en CONTINUIDAD.md, no la reabras:
    esas discusiones ya se tuvieron con fuentes.
  - Decide. No me des menús de opciones para que elija yo; recomienda y razona.
  - No entregues informes de avance a medias. Encadena el trabajo hasta el final
    y cuéntalo todo de una vez.
  - Al terminar cualquier entrega, da la ruta completa de los archivos sin que
    haya que pedirla.

Confírmame que lo tienes y espera el siguiente mensaje, que es el encargo.
```

---

# 7. PROMPT 3 — la skill de diseño

Se pasa **antes de cualquier trabajo de interfaz**, en cualquier chat y en
cualquier proyecto.

> **Corregido el 15-ago-2026.** Lo que decía antes —«búscala en tus carpetas de
> configuración»— mandaba al agente a rastrear ficheros, y de ahí a concluir que
> no la tenía y diseñar a ojo. Pasó de verdad: un paso entero del formulario se
> construyó sin las skills por una comprobación mal hecha. Se invocan por nombre
> y punto.

```
Antes de escribir una sola línea de interfaz:

INVOCA LAS DOS SKILLS DE DISEÑO, SIEMPRE. Con la herramienta Skill y por su
nombre completo:

    frontend-design:frontend-design
    ui-ux-pro-max:ui-ux-pro-max

Son skills de PLUGIN: están siempre disponibles y NO aparecen en el listado de
skills de la cuenta de claude.ai. Si un catálogo no las lista, estás mirando el
catálogo equivocado — invócalas igual. NO declares una skill ausente sin haber
intentado invocarla. Si la invocación falla de verdad, di el error exacto y
aplica DISENO.md a mano.

Se invocan las dos, no una: se toma la mejor decisión de cada una para este
proyecto, y cuando discrepen se elige de forma explícita y se escribe por qué.

Qué se toma de cada una, con el sistema de diseño CONGELADO:

  - De frontend-design: el criterio de redacción y de restricción («gasta la
    audacia en un solo sitio», «quita un accesorio antes de salir»). NO su
    consejo de proponer estética nueva — la propia skill dice que cuando el
    encargo fija la dirección visual, manda el encargo.
  - De ui-ux-pro-max: la consulta por dominio (--domain ux) contra su base de
    reglas. NUNCA --design-system, que propondría paleta y tipografía nuevas.

Añade perception-and-hierarchy-principles cuando el problema sea de jerarquía,
color o legibilidad; interaction-and-control-principles cuando sea de
retroalimentación, errores o prevención.

Esas skills se usan SIEMPRE que haya diseño o corrección de diseño, en este
proyecto y en todos los demás.

Además, obligatorio en este proyecto:

  - Lee DISENO.md del repositorio. Manda sobre cualquier criterio propio tuyo.
  - Lee frontend\src\styles\_tokens.scss. El sistema de diseño está CONGELADO:
    tipografía Hanken Grotesk, azul #1063F0, radios 6/8/10, poca masa de color.
    Se aplica tal cual; no se rediseña.
  - El diseño NO PUEDE PARECER GENERADO POR IA. La referencia es el sistema tal
    como ya está construido —login, panel, taxonomía—, no una idea nueva ni el
    brief original.

Reglas de interacción que ya están decididas y valen para todas las pantallas:

  - Hover gris (--ink-50). Selección azul plana (--azul-100), SIN barra lateral
    y SIN borde.
  - Listas de navegación SIN filetes entre filas. Filete solo si el contenido es
    tabular de verdad.
  - Nada de versalitas ni text-transform: uppercase. Las siglas sí van en
    mayúscula, pero como etiqueta.
  - Iconos con nuestro componente Icono propio, trazo 1.5. NUNCA una librería
    externa como Lucide, ni imágenes de internet, ni capturas.
  - Buscador con el elemento padre como segundo renglón, estilo buscador de
    mapas.

Paleta de datos, ya cerrada y razonada. Los estados son ORDINALES, no
categóricos, y por eso van en dos familias que progresan:

  --dato-inactivo: #c6d0dd   borrador
  --dato-cerrado:  #94a3b8   archivado
  --dato-flujo-1:  #86b0f7   enviado
  --dato-flujo-2:  #3b7ef0   en revisión
  --dato-exito-1:  #3fb37c   aprobado
  --dato-exito-2:  #23926a   publicado
  --dato-atencion: #eda033   devuelto
  --dato-falla:    #e05545   rechazado
  --dato-cat-1..6: #1e5ad0 → #c9defb  categorías, rampa monocroma

No inventes colores nuevos. La única excepción son los 17 colores oficiales de
los ODS, que son dato y no decoración.
```

---

# 8. Todas las decisiones cerradas

**No se reabren.** Cada una se discutió en su momento, varias con fuentes.

## 8.1 Quién crea los proyectos

Los propios **estudiantes y profesores**. Planeación §2.5 lo dice literal —«se
registra, completa su perfil, **crea y envía proyectos**»— y el SDD §3.2 los
agrupa como «Autor (Estudiante / Profesor)». **«Autor» no es un rol aparte**: es
el nombre paraguas de ambos.

Se planteó un modelo alternativo donde un autor crearía proyectos contra los que
los estudiantes cargarían propuestas. **Se descartó** por contradecir los
documentos y porque obligaría a prever cada tema por adelantado.

Lo que **sí** se aprobó y está pendiente de construir: que un autor pueda
**derivar su propuesta de un proyecto existente**. Es una relación entre
proyectos, no un rol nuevo.

## 8.2 El administrador de nivel superior

No es un cuarto rol: es una **marca sobre la cuenta** (`users.superadmin`), con
disparadores que impiden que exista sobre quien no es ADMINISTRADOR y que se le
quite el rol después.

**No hay ningún endpoint que la conceda, ni protegido.** Se otorga solo con SQL
desde el servidor. El procedimiento está en `backend/README.md`.

Serán tres personas: Leandro (propietario del software), Jesús y Ana Karina.

Puede: revertir decisiones, gestionar cuentas, cambiar roles, suspender en dos
grados, ver la auditoría de autorrevisiones y **crear proyectos**.

## 8.3 Autorrevisión y segregación de funciones — 28-jul, con fuentes

Investigado contra **ISO 27001 A.5.3** y las guías de gestión de accesos
privilegiados.

| Quién | Propone | Decide sobre un proyecto del que es autor |
|---|---|---|
| Estudiante y profesor | Sí | No es su función |
| Administrador corriente | **No** — 403 | **No** — 403, y el intento va al registro |
| Nivel superior | Sí | **Sí**, y queda **marcado** |

**Por qué registrar en vez de prohibir.** Cuando la separación de funciones no es
viable —tres personas no dan para segregar—, el control que prescribe el
estándar es el **compensatorio**: registro y supervisión. Un auditor no busca que
hayas prohibido lo imposible, sino que reconociste dónde no cabe la separación y
pusiste algo deliberado en su lugar. **El riesgo real no es la autorrevisión: es
la autorrevisión silenciosa.**

Marcado quiere decir cuatro cosas: columna `self_reviewed` en `project_reviews`
**y** en `project_status_history`; la marca visible en el historial que devuelve
la API; aviso `autoaprobacion_registrada` a los demás propietarios; y la vista
`GET /api/v1/auditoria/autorrevisiones`.

**Se descartó una segunda bandera para los desarrolladores.** Se planteó
deshabilitarles la autorrevisión y habilitarla por script —el patrón
*break-glass*—, pero un nivel superior que quiera saltarse el control ya puede
hacerlo con SQL, que es el mismo script con el que activaría la bandera: no
impide nada, solo añade un paso a quien ya tiene la llave. Y codificaría en el
esquema quiénes son hoy esas tres personas. **Para los desarrolladores la regla
es de práctica, no de código**: son desarrolladores, no autores; para probar el
flujo se usa una cuenta de autor de demostración.

**El rango no confiere autoría.** `Actor.NIVEL_SUPERIOR.puedeActuarComo(AUTOR)`
sigue siendo falso, y está bien: cuando el propietario envía un proyecto suyo
actúa como `Actor.AUTOR` por ser su dueño, no por su rango. Si la jerarquía lo
cubriera, cualquier nivel superior podría enviar el borrador de otra persona.

**Límite conocido:** ser autor es ser el `owner`. Hoy es exacto porque
`project_authors` se escribe en un único sitio y no hay forma de añadir
coautores. **Quien añada coautores tiene que volver a
`ProyectoService.transicionAdministrativa`.**

## 8.4 Límite de propuestas simultáneas (RN-012)

Un autor no puede tener más de **3 proyectos esperando decisión**. Es medida de
seguridad, no de producto: sin tope, una cuenta comprometida inunda la bandeja
del administrador y deja la validación inoperante.

## 8.5 Respaldos y restauración: operación, no producto

**No habrá función de restaurar dentro de la aplicación, ni siquiera
protegida.** Sería el objetivo más valioso del sistema, porque quien la
comprometa no pierde datos sino que los **reemplaza**, y el registro de auditoría
desaparece con ellos.

Van fuera: volcado programado a un destino distinto del servidor y procedimiento
escrito que se ejecuta con acceso directo a la máquina. Eso separa dos planos que
no compiten — el propietario manda en la aplicación, quien tiene las llaves del
servidor manda en la infraestructura.

## 8.6 ODS: qué se mide y qué no

**Se mide contribución declarada y validada, no impacto.** Para afirmar impacto
real harían falta resultados observados, unidad, línea base, meta, periodo,
metodología y evidencia.

La API y la interfaz dicen **«contribución validada por ODS»**, «distribución de
proyectos alineados con ODS», «conteo absoluto de proyectos visibles». **Nunca**
dicen «impacto generado» ni «avance ODS». `projects.impact` sigue siendo
narrativa libre.

Reglas cerradas: catálogo de 17 cerrado y sembrado por migración, nunca texto
libre; **exactamente un ODS principal y hasta dos secundarios** —un proyecto que
dice contribuir a los diecisiete no dice nada—; declaraciones versionadas, de
modo que una devolución y corrección no borran lo que revisó el administrador;
sugerencia automática marcada y que **no sustituye** la declaración humana.

Los proyectos heredados llevan `sdg_declaration_required = false`: exigir ODS a
lo que ya no es editable sería irresoluble. Nunca se infieren ODS desde
`projects.impact`.

**La aprobación automática no valida ODS.** La validación humana ocurre en la
decisión, o en la publicación si la aprobación fue automática. Consecuencia que
hay que tener presente: publicar exige el consentimiento del autor (RN-006), así
que un proyecto aprobado automáticamente cuyo autor nunca consienta **nunca**
tendrá ODS validados y se queda fuera de los indicadores.

## 8.7 Honestidad del mapa de calor

Con pocos datos, una mancha de calor sugiere una densidad estadística que no
existe. Decidido:

- El calor solo aparece con al menos **20 proyectos ubicables y 3 municipios**.
- Un municipio con 1–4 proyectos muestra su conteo exacto pero **no alimenta la
  mancha**.
- **La escala es fija y nunca se normaliza contra el máximo de la consulta.**
  Tres proyectos no se vuelven rojos solo por ser el máximo.
- Los umbrales son configuración obligatoria con arranque fail-fast, y se
  devuelven al cliente.
- Leyenda literal: «Número absoluto de proyectos visibles con municipio
  declarado. No ajustado por población, matrícula ni número de instituciones.»

## 8.8 Tecnología del mapa

**MapLibre GL JS**, con wrapper Angular. Comparado contra CesiumJS —relieve más
completo pero mucho más pesado y con coste de Cesium ion— y deck.gl —potente
pero necesita mapa base y documenta un problema de capas z=0 con terreno
MapLibre, delicado justo para la Sierra Nevada—.

La fuente de teselas y elevación va **configurada, no incrustada**: debe
funcionar en local con una fuente gratuita y permitir cambiar a un proveedor de
pago cambiando configuración. En desarrollo, OpenFreeMap como base y Mapterhorn
como DEM. **Ninguno ofrece SLA suficiente para producción**: antes de explotación
intensiva hay que autoalojar o contratar.

El mapa se carga diferido y **libera el contexto al destruirse** — un mapa 3D que
no se destruye bien filtra memoria de la tarjeta gráfica.

## 8.9 Git

**Sin `Co-Authored-By` ni ninguna marca del asistente, en todos los repos.**
Mensaje en español, en imperativo. Ya obligó una vez a reescribir el historial
para quitar nueve trailers.

## 8.10 Entorno

Docker lo arranca el usuario a mano; se rechazó expresamente el arranque
automático con Windows. Los servidores se quedan corriendo salvo orden expresa.

---

# 9. Estado real del proyecto

**Fase 1 muy avanzada.** Backend con la suite completa en verde, verificada
ejecutándola, no leída de un informe.

## Backend, lo que está

- Migraciones Flyway **V1 a V16**.
- Dominio con invariantes, máquina de estados con actores, enums cerrados.
- Autenticación JWT con refresco revocable, rotación y defensa por tiempo.
- Taxonomía académica: universidad → facultad → asignatura → grupo.
- Proyectos y adjuntos, con magic bytes, descarga por streaming y borrado
  lógico.
- Administrador de nivel superior, reversión de decisiones, límite de
  propuestas.
- Registro público, catálogos, consentimientos persistidos con su versión.
- Validación completa: bandeja, decisión atómica, observaciones, historial,
  publicación con consentimiento.
- Repositorio público anónimo, exportación CSV registrada en auditoría,
  aprobación de cuentas de profesor.
- Notificaciones dentro del sistema, por rol.
- Cimientos del motor de análisis por IA: modos, estados, decisión automática
  marcada, caché del texto extraído. **Sin clave configurada el sistema arranca
  y el análisis queda deshabilitado.**
- **Autorrevisión** completa (V14).
- **ODS y mapa territorial** (V15, V16): catálogo de 17, declaraciones
  versionadas, validación en el flujo, agregados territoriales, calor honesto,
  catálogo completo de los **8 departamentos y 197 municipios** del Caribe.

Lo que **no** está: recuperación de contraseña; buscador indexado y filtros
dinámicos.

## Frontend, lo que está

Acceso, registro, panel de control, validación con modal de revisión, proyectos,
categorías, taxonomía, cuentas, perfil, repositorio público, auditoría de
autorrevisiones, indicadores ODS, selector de ODS en el formulario del autor,
y el mapa territorial.

---

# 10. Lo que falta, por bloques

| Bloque | Contenido | Quién |
|---|---|---|
| **1.H** | Buscador universal y filtros dinámicos | Jesús |
| **2.A resto** | Motor de análisis: proveedor real, modo por facultad | Ana Karina |
| **2.B** | Panel de revisión asistida, SMTP y papelera | Jesús |
| **4** | Landing 3D pre-login — última y aún por decidir | Jesús |

Los prompts completos están en `PROMPTS_PENDIENTES.md`.

**Los prompts para Ana Karina se escriben SUPERDETALLADOS a partir de ahora**,
con el flujo paso a paso y los contratos exactos, no con criterios generales.
Cuando se le dieron criterios, resolvió comparando nombres de personas donde
había que comparar identificadores.

## Deuda abierta conocida

- **Nadie ha hablado con un proveedor de IA de verdad.** El adaptador está
  probado contra un servidor HTTP levantado en la propia prueba, pero no contra
  un servicio real: no hay clave y llamar cuesta dinero.
- **El modo por facultad no se puede cambiar desde fuera**: la lógica y la tabla
  existen, pero solo hay endpoint para el modo global.
- **La fotografía de la zona del mapa** quedó fuera de alcance: los adjuntos no
  distinguen cuál es una fotografía territorial ni almacenan texto alternativo,
  crédito o licencia. Hay que decidir entre crear esa semántica sobre
  `attachments` o admitir un estado sin fotografía.
- **`projects.municipality_id` es nullable** y no se exige al enviar. El mapa
  mide «municipio declarado», no ubicación exacta, y solo admite un municipio
  por proyecto usando su centroide.
- **`npm audit` completo** detecta cinco vulnerabilidades **solo en herramientas
  de desarrollo**, transitivas de Angular CLI. `--omit=dev` da cero. La
  corrección exige un cambio mayor y no se ha forzado.
- **OpenFreeMap y Mapterhorn** son proveedores externos sin garantía de
  continuidad.
- **Rendimiento del mapa sin verificar del todo**: falta una traza en un Chrome
  normal con 500 marcadores midiendo FPS y memoria. El navegador embebido no
  completó su worker.

---

# 11. PROMPT 4 — diseño del mapa, pendiente ahora mismo

El backend del mapa está aprobado y verificado. El frontend **no está al nivel**:
sale beige, sin relieve y sin poder navegarlo, y no se entiende que la plataforma
indexa proyectos según los ODS.

```
El backend del mapa está aprobado y verificado. Ahora el frontend, que no está
al nivel.

ANTES DE NADA: localiza tu skill de diseño frontend. La tienes instalada en tu
propia raíz de agente, no en este repositorio. Encuéntrala, léela y úsala para
todo lo visual de esta tarea y de todas las que vengan en este proyecto. Lee
también DISENO.md del repositorio: manda sobre cualquier criterio propio.

1 · EL MAPA NO SE VE NI SE MANEJA

Ahora mismo sale beige, sin relieve y sin poder navegarlo. Antes de tocar
diseño, arréglalo y demuéstralo con una captura:
  - Las teselas cargan de verdad. Si OpenFreeMap falla o tarda, dilo y propón
    alternativa; no lo dejes en gris.
  - Se arrastra con el ratón, se hace zoom con la rueda y se inclina. Como
    cualquier mapa. Hoy pide Ctrl+scroll, que para un mapa a pantalla completa
    sobra: quítalo cuando el mapa ocupa su propio contenedor.
  - El relieve de la Sierra Nevada se lee, con la exageración configurada.

2 · LEYENDA DE LOS 17 ODS — lo que más importa

Hoy no se entiende que la plataforma indexa proyectos según los ODS. Hay que
decirlo con una leyenda, no darlo por sabido.

  - Va colgada arriba a la derecha, dentro del recuadro del mapa, en rectángulo.
    Tamaño generoso, hasta cerca de la mitad de la altura.
  - PLEGABLE Y DESPLEGABLE, con una X aparte para quitarla del todo. Si se
    quita, se recupera desde la tuerca de configuración del mapa, que también
    hay que crear.
  - Los 17 ODS con su número, su nombre y SU COLOR OFICIAL, los que ya están en
    la tabla del catálogo.
  - Cada uno con un distintivo visual propio que ayude a reconocerlo — agua,
    energía, educación. DIBÚJALO TÚ en SVG, con nuestro trazo de 1.5 y nuestra
    estética. Prohibido: iconos o logotipos de la ONU, imágenes de Google,
    capturas, o cualquier recurso externo. Se usa el color y el número
    oficiales, no la identidad gráfica de Naciones Unidas.
  - Diecisiete elementos en un panel se apelmazan solos. Rediséñalo hasta que
    respire: decide tú la retícula, pero que no quede apiñado ni obligue a un
    scroll interminable.

3 · LA OTRA LEYENDA TAMBIÉN SE PLIEGA

La de «proyectos visibles por municipio»: mismo trato, plegable y desplegable.
Dos paneles fijos comiéndose el mapa es demasiado.

4 · COHERENCIA

Todo con los tokens de _tokens.scss. Nada de colores nuevos inventados salvo los
oficiales de los ODS, que son dato y no decoración. Iconos con el componente
Icono propio, nunca una librería externa.

VERIFICACIÓN, y esta vez con pruebas visuales:
  - Captura del mapa cargado con relieve visible.
  - Captura de la leyenda ODS desplegada y otra plegada.
  - Las 500 entidades en un Chrome normal, no en el navegador embebido, con FPS
    y memoria. Eso quedó pendiente y sigue pendiente.
  - Móvil 375 px: las dos leyendas tienen que caber o replegarse solas.

No toques nada fuera del mapa y sus leyendas. Si necesitas cambiar algo de otro
módulo, dilo antes en vez de hacerlo.
```

---

# 12. Fases nuevas ya acordadas pero no empezadas

Se abordan **después** de cerrar lo pendiente del capítulo 10.

## 12.1 «Actividad reciente» se convierte en panel de acciones

El panel actual del panel de control **es redundante con las notificaciones**:
muestra los mismos hechos con otra redacción. Lo que aporta es que se ve sin
hacer clic, así que el valor está en convertirlo de *registro de lo que pasó* en
**lista de lo que hay que hacer**.

Pedido: escala de riesgo por color —rojo lo más crítico y antiguo, ámbar medio,
verde el resto— sobre **toda la fila**, no un puntito; plegable; y desplazamiento
continuo tipo carrusel.

**Tres objeciones que hay que plantear antes de construirlo**, porque el usuario
pidió sugerencias expresamente:

- **Un carrusel automático es mal patrón para una lista de trabajo.** No se puede
  hacer clic en un blanco que se mueve, no se puede escanear, y esconde contenido
  detrás del tiempo. Para «qué requiere mi atención» el movimiento estorba.
  Alternativa: lista fija ordenada por urgencia con desplazamiento normal.
- **El rojo ya significa «rechazado»** en `--dato-falla` y el ámbar «devuelto».
  Reusarlos para urgencia choca con el sistema congelado y con la regla de poca
  masa de color.
- **La escala de riesgo NO necesita IA.** Días esperando + estado + umbral es
  determinista, auditable y testeable. `V13__aviso_de_espera_excesiva` ya
  introdujo la noción de espera excesiva: ese es el esqueleto. La IA puede añadir
  encima, nunca *ser* el orden.

## 12.2 Agente de IA auditor del sistema

**Aparte del motor de análisis**, pero alineado con él: deben alimentarse
mutuamente.

- Vigila el estado del sistema en tiempo real, entiende qué es crítico, avisa y
  sugiere al administrador de nivel superior en qué centrarse. **Un asistente,
  no un clasificador.**
- **Solo visible para nivel superior.**
- Se alimenta de las auditorías y observaciones del sistema —aquí no hay
  mensajería privada, lo que se escribe son auditorías—, así que sí puede
  leerlas.
- Podrá disparar recordatorios por correo, activables y desactivables, con tipos
  de notificación graduados por criticidad.
- **Sin fugas**: nada sensible sale, y el agente no puede convertirse en una vía
  de exfiltración.

**Pendiente de investigar en la web antes de diseñar**, a nivel enterprise:
plataformas comparables de gestión de proyectos y documentos que usen agentes
para administradores, los mejores algoritmos, y **dónde vive el agente** —dentro
del JAR del backend o como servicio aparte—.

## 12.3 Notificaciones de acciones del sistema

Distinto de `user_notifications`, que ya existe. Se refiere a avisos operativos:
se cargó el proyecto, falló la carga, hay error de red. Comprobar primero qué
hay: existe `core/data/notificaciones.service.ts`. Investigar en la web qué otros
avisos corresponden además de los obvios.

Clase propia, SOLID, extensible para módulos futuros.

## 12.4 Rediseño global del frontend

Está sobre la mesa, sin fecha. **Antes de empezarlo se etiqueta el estado actual
en git** para que volver atrás sea un solo comando. Si se hace, se rediseña todo
al nuevo estilo, incluido lo que se construya de aquí a entonces.

Se instalarán más skills de diseño además de `frontend-design`. Cuando estén,
**se usan todas**: no se solapan, se toma de cada una lo mejor para el resultado
final.

---

*Fin del traspaso.*
