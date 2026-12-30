# Monetización y motores — la fase que convierte Ideario en un SaaS

Documento de decisiones y hoja de fases. **Se lee junto a `AGENTS.md`** (el
estándar), `DISENO.md` (las reglas de interfaz) y `ESTADO_DEL_PROYECTO.md` (lo
que ya está hecho).

Abierto el **15 de agosto de 2026**. Nada de esto está implementado todavía:
esto es lo que hay que construir y **cómo**.

> **Aviso para cualquier chat que lea esto.** El nivel de detalle de este
> documento es el nivel de exigencia, no un resumen de intenciones. No se
> reduce, no se resume y no se da por sabido. Si al llegar a una fase se ve algo
> más que añadir, **se añade**; lo que no se hace es rebajarlo. El prompt
> original del cliente está transcrito literalmente en el anexo A, y manda sobre
> cualquier interpretación que se haga de él.

---

## 0. Lo que decide todo lo demás

Ideario deja de ser una plataforma con funciones abiertas y pasa a tener
**derecho de uso**: cada función se abre o no según lo que la cuenta haya
pagado. Eso obliga a construir, antes que nada, una sola pieza que decida.

**Dos formas de pagar, y conviven:**

| Forma | Qué compra | A quién sirve |
| --- | --- | --- |
| **Suscripción** (`free`, `plus`, `premium`) | Funciones habilitadas mientras dure | Quien usa la plataforma de continuo |
| **Créditos por proyecto** | Funciones **de un proyecto concreto** | Quien solo necesita una vez lo que su plan no le da |

**La decisión vive en el servidor.** El cliente pregunta qué puede hacer y
pinta en consecuencia, pero **quien concede es el backend, en cada petición**.
Un botón oculto no es una barrera: si el endpoint no comprueba el derecho, la
función está abierta. Esto no es una recomendación de diseño, es la regla que
hace que el cobro signifique algo.

**La pasarela es simulada en esta fase.** Pero la máquina de estados, la
auditoría y la habilitación se construyen **reales desde ya**, porque son
exactamente lo que hay que tener bien puesto antes de conectar el cobro. El
punto donde entra la pasarela real queda marcado y aislado.

---

## 1. Catálogo de planes

> **CERRADO en M1, 15-ago-2026.** Lo que sigue era el criterio; el reparto real
> sembrado está más abajo, en «1.bis». Los precios son provisionales y los fija
> el cliente, pero viven en la base y no en el código: cambiarlos no pide
> despliegue.

Tres niveles. El reparto exacto de funciones se cierra en la fase M1, pero el
criterio es este:

| | `free` | `plus` | `premium` |
| --- | --- | --- | --- |
| Crear y enviar proyectos | sí | sí | sí |
| Guía de los ODS (carrusel) | **sí, gratis siempre** | sí | sí |
| Análisis de ODS por IA | no | limitado | completo |
| Visor de reestructuración en tiempo real | no | no | sí |
| Profundidad y velocidad del motor | — | estándar | **motor premium** |
| Prioridad en la cola de validación | última | media | **alta** |

**Los créditos son la puerta alternativa.** Quien está en `free` o `plus` y
necesita una función que su plan no abre, compra créditos **para ese proyecto**
y la obtiene ahí. Un proyecto con créditos comprados tiene sus funciones
habilitadas aunque la cuenta sea `free`.

**La escala de créditos lleva incentivo de volumen, a propósito.** Si el motor
de IA cuesta 50, el paquete completo no cuesta 100 sino **90-95**: comprar el
análisis entero tiene que salir a cuenta frente a comprarlo a trozos. Es una
decisión de precio deliberada y se documenta como tal, no se improvisa un número
al implementar.

**Nuestras cuentas van desbloqueadas al máximo mientras se construye.** Después
se crean cuentas específicas para probar **cada nivel**, pagando de verdad, y se
comprueba que **hasta que la transacción no está confirmada la función no se
habilita**.

---

## 1.bis Lo que quedó sembrado en M1 — esto es lo real

Migración `V29__derecho_de_uso.sql`. **Las 19 capacidades de
`MOTOR_DE_ANALISIS.md` §2 están sembradas todas**, aunque ninguna esté
implementada: que la clave exista antes que el código es lo que permite que M4 y
M6 la reclamen sin volver a migrar.

**Reparto por nivel, no capacidad a capacidad.** Es lo que se acordó de partida,
y afinar qué va en `plus` y qué en `premium` sigue siendo decisión abierta del
cliente:

| Tarifa | Abre | Compromiso | Techo por ejecución | Precio (provisional) |
| --- | --- | --- | --- | --- |
| `free` | nivel 0 | 15 días | 0 | 0 |
| `plus` | niveles 0 y 1 | 72 h | 60 000 | 29 900 COP |
| `premium` | niveles 0, 1 y 2 | 24 h | 120 000 | 79 900 COP |

**El nivel 3 no entra en ninguna tarifa.** Es de administración y se concede por
rol, leyendo el rol **de la base, no del token**. Meterlo en una tarifa abriría a
un autor las funciones con las que se le juzga.

**Precio en créditos, por capacidad:** nivel 0 → 0 (va incluido en cualquier
tarifa y no se vende suelto) · nivel 1 → 10 · nivel 2 → 25 · nivel 3 → 0 (no se
vende). Un crédito = 1 000 COP de partida, así que el mapeo de ODS sale por
10 000 COP.

### La decisión que M0 cambió: los créditos compran un derecho, no una ejecución

La auditoría del motor encontró que un análisis que muere con la JVM deja el
proyecto bloqueado. Si además el crédito se gastara **por intento**, el usuario
habría pagado por nada y no podría reintentar: **un fallo de disponibilidad se
convertiría en un fallo de dinero**.

Así que los créditos compran una fila en `project_entitlements` —la capacidad
habilitada para ese proyecto— y ejecutar consume esa habilitación, no saldo. Un
reintento tras un fallo **nuestro** no vuelve a cobrar.

**El contrapeso son las ejecuciones incluidas: 3 de partida.** Sin ellas una
habilitación permanente permitiría relanzar sin fin y quemar el presupuesto del
proveedor, porque el cortafuegos por gasto **no existe hasta M6**. Se copian a la
habilitación al comprarla: cambiar el número después no altera lo que alguien ya
pagó.

Y una ejecución que falla por causa nuestra **se devuelve**, con un asiento más y
nunca con un `UPDATE`: el libro solo crece, y lo impone un disparador en la base.

---

## 2. Lo que se construye, por fases

Las fases están ordenadas por **dependencia real**, no por gusto: M1 va primero
porque sin derecho de uso no se puede cerrar ninguna de las demás. El reparto
busca que Jesús y Ana Karina puedan **trabajar en paralelo**: mientras uno hace
el backend de una fase, el otro hace el frontend de otra ya contratada.

| Fase | Qué es | Backend | Frontend |
| --- | --- | --- | --- |
| **M0** | **Auditoría del motor de análisis que ya existe** (`analysis/`) | **Jesús** | — |
| **M1** | **Derecho de uso**: planes, capacidades, libro de créditos, la puerta única, pasarela simulada | **Jesús** | — |
| **M2** | Panel de planes y compra simulada | (M1) | **Ana** |
| **M3** | Guía de los ODS (carrusel gratis) | Jesús · contenido | **Ana** |
| **M4** | **Capacidades de nivel 0**: la cadena de valor MGA verificada **sin IA** | **Jesús** | — |
| **M5** | Fases y **progreso real** del análisis (máquina de estados + SSE) | **Jesús** | — |
| **M6** | Capacidades de IA, niveles 1 y 2 | **Jesús** | — |
| **M7** | Visor de reestructuración en tiempo real | Jesús · contrato | **Ana** |
| **M8** | **Motor de atención**: cola y asignación, **una sola fase** | **Jesús** | — |
| **M9** | Rediseño de validación | (M8) | **Ana** |
| **M10** | Capacidades de administración, nivel 3 | **Jesús** | — |
| **M11** | **Pasarela real y blindaje** (protocolo del §5) | ambos | ambos |
| **M12** | Testing con agentes (`TESTING_PENDIENTE.md`) | ambos | ambos |

**Tres cambios respecto al primer borrador, y por qué:**

- **La cola y la asignación se fundieron en M8.** Eran dos fases porque se creía
  que eran dos motores; ordenar y asignar son **la misma operación atómica**.
- **M4 se adelantó.** Las capacidades de nivel 0 —la integridad de la cadena de
  valor MGA— **no usan IA**, son gratis, instantáneas y son el mayor
  diferenciador. Van antes que cualquier cosa con LLM.
- **M0 es nuevo.** El motor de análisis **ya existe** y se escribió antes de la
  investigación: hay que auditarlo antes de extenderlo, y lo que salga puede
  cambiar el contrato de M1.

**Paralelismo:** M0 → M1 (Jesús) ∥ M3 (Ana) · M1 → M2 (Ana) ∥ M4 (Jesús) ·
M5 (Jesús) ∥ M2/M3 (Ana) · M6 (Jesús) ∥ M7 (Ana) · M8 (Jesús) → M9 (Ana) ∥
M10 (Jesús).

**Cómo se entregan los prompts:** **fase a fase**. De la fase en curso se dan
**todos sus prompts completos a la vez**; al cerrarla, los de la siguiente. No se
adelantan prompts de fases futuras: el plan cambia con lo aprendido, como acaba
de pasar con M8 y M4.

**En este chat se hace más backend que frontend**, y en particular los motores:
son la parte que exige investigación y donde un error no se ve en pantalla.

---

## 2.bis Cuántos motores, y por qué — decidido con investigación

**Cuatro en total.** Tres los pone esta fase; el cuarto —el agente auditor del
nivel superior— ya estaba decidido antes y **sigue siendo aparte, con razón**.

| Motor | Qué decide | Estado |
| --- | --- | --- |
| **1 · Derecho de uso** | Si esta cuenta o este proyecto puede hacer X | **Nuevo** (M1) |
| **2 · Análisis** | Qué dice la IA de un proyecto | **Ya existe**: módulo `analysis/`. Se **extiende**, no se rehace |
| **3 · Atención** | Qué se revisa primero **y quién lo coge** | **Nuevo** (M6+M7 son uno solo) |
| **4 · Agente auditor** | Qué necesita ahora la atención del nivel superior | Decidido antes, sin construir |

### El motor de análisis NO se hace: ya está, y está bien planteado

Comprobado en el código, no supuesto. `backend/…/analysis/` tiene:

- **`MotorDeAnalisis`, un puerto** hacia el modelo, con adaptador HTTP aparte.
  La aplicación nunca depende del SDK de un proveedor: cambiar de modelo es
  configuración, no código. Y la rúbrica y la verificación de citas viven
  **fuera** del adaptador a propósito, porque son reglas del sistema.
- **`MotorResiliente` + `Cortafuegos`**: se apaga solo ante fallos sostenidos.
- **`MotorDeshabilitado`**: objeto nulo cuando no hay clave, con motivo legible.
- **Rúbrica** (`EsquemaDeLaRubrica`, `EvaluadorDeRubrica`, `DimensionDeRubrica`),
  **verificador de citas**, troceador, extractor y ensamblador del insumo.
- `ProjectAnalysisEntity` persistida, con `ModoDeAnalisis`
  (automático / semiautomático / manual) y `EstadoDelAnalisis` (pendiente, en
  proceso, completado, fallido, descartado).

Hoy está **deshabilitado por falta de clave** (`app.analisis.api-key`), no por
estar sin terminar.

**Lo que le falta, y es lo que se construye:**

1. **Un perfil de autor para los ODS.** Otra rúbrica y otra instrucción; el
   puerto ya recibe instrucción, insumo y esquema, así que un perfil nuevo **no
   toca el adaptador**.
2. **Progreso real.** Hoy el estado salta de `en_proceso` a `completado`: **no
   hay fases ni porcentaje**. Eso es exactamente lo que hay que añadir para el
   donut, y es lo que la investigación señala: máquina de estados con **fases
   nombradas** y registro de transiciones que solo se añade. El porcentaje es
   *fases hechas / fases totales*.
3. **Profundidad por plan.** Ojo: `ModoDeAnalisis` dice **quién decide**
   (la IA, la persona, nadie), **no cuánto se analiza**. La profundidad es un eje
   nuevo y no se mete a la fuerza en ese enum.

### Regla que separa el dinero de la IA

**El motor de análisis no sabe de planes ni de créditos.** Recibe «analiza con
el perfil X a la profundidad Y» y ya. Quién decidió que le corresponde esa
profundidad es el **motor de derecho de uso**.

Si la tarifa se cuela en el código del motor, cada cambio de precio pasa a tocar
la IA, y el día que se añada un plan hay que volver a auditar el análisis. Son
dos cosas que cambian a ritmos distintos y por motivos distintos.

### Por qué el agente auditor sí es un motor aparte

No es capricho: falla el criterio de cohesión por todos lados.

| | Motor de análisis | Agente auditor |
| --- | --- | --- |
| Cuándo actúa | a petición, sobre un proyecto | **continuo**, sobre el sistema |
| Qué mira | documentos y ficha de un proyecto | estado del sistema y auditorías |
| Qué produce | veredicto de rúbrica | avisos y sugerencias de en qué centrarse |
| Para quién | administradores y autores | **solo nivel superior** |

Cambian por motivos distintos y en momentos distintos: son contextos separados.
**El agente consume a los otros tres, no los duplica**, y sigue pendiente de la
investigación que ya tenía anotada —dónde vive, dentro del JAR o aparte—.

### Por qué la cola y la asignación NO pueden ser dos motores

Era la duda del cliente y la respuesta es clara. El patrón estándar de cola en
PostgreSQL —el que usan las bibliotecas de trabajos como Que u Oban— hace el
**orden y la toma en la misma sentencia**:

```sql
SELECT id FROM revisiones
 WHERE estado = 'pendiente'
 ORDER BY <prioridad>, recibido_el
 LIMIT 1
 FOR UPDATE SKIP LOCKED;
```

`SKIP LOCKED` hace que cada administrador se lleve una fila distinta **sin
esperar a los demás**. Con dos motores habría un hueco entre «el motor A dice
que el siguiente es el 42» y «el motor B se lo asigna a Ana», y en ese hueco
otro administrador puede haberlo cogido. **La carrera no se arregla
sincronizando dos motores: se elimina no teniendo dos.**

Sigue habiendo dos piezas de apoyo, que **no son motores**:

- **El vencimiento de la toma** (*lease*): si un administrador coge una revisión
  y desaparece —cierra el navegador, se le cae la red—, la toma caduca y vuelve
  a la cola. Es un proceso de barrido, no lógica de decisión.
- **El aviso en tiempo real** de que no te la asignaron. Es transporte.

**Cuidado documentado:** `FOR UPDATE SKIP LOCKED` protege las filas que
selecciona, no impone límites que crucen filas distintas. Si se quiere «un
administrador no puede tener más de N revisiones a la vez», eso necesita además
un *advisory lock*. Queda anotado para no descubrirlo tarde.

### Y dos módulos que tampoco son motores

- **El libro de créditos.** Es un **registro contable**, no una decisión:
  asiento doble, solo se añade, el saldo se **suma**, nunca se sobrescribe. Eso
  mata por construcción la carrera de gastar dos veces. Cada operación de dinero
  lleva **clave de idempotencia** con restricción única, para que un reintento no
  cobre dos veces.
- **La pasarela.** Es un adaptador reemplazable detrás de un puerto. Hoy
  simulada, mañana real, sin tocar quien decide.

### La forma del derecho de uso

Se copia el modelo que ya es estándar (el de Stripe Billing), porque el día que
se conecte la pasarela real encaja sin rehacer nada:

- **Función** con una **clave interna única** (`lookup_key`): `analisis_ods`,
  `visor_reestructuracion`, `prioridad_alta`…
- **Función por plan**: qué funciones trae cada plan.
- **Derecho activo por cuenta**: lo que esa cuenta tiene ahora mismo.
- **Derecho por proyecto**: lo que los créditos compraron para *ese* proyecto.

Dos cosas que la propia documentación de Stripe recomienda y que aquí se
adoptan: **persistir los derechos en local** para resolverlos rápido, y **poder
reconsultarlos** para reconciliar cuando un aviso se pierda. Y el evento que
concede o revoca es **uno solo**, con el resumen completo del estado —no un
«añade esto» / «quita aquello», que se desincroniza en cuanto se pierde un
mensaje—.

### Un solo transporte en tiempo real: SSE

Tanto el porcentaje del análisis como el aviso de «no se te asignó» van por
**Server-Sent Events**, no WebSocket. Son server → cliente, viajan sobre HTTP
normal, y traen **reconexión automática e identificador de evento**, así que al
recuperarse la conexión no se pierden mensajes. WebSocket solo se justifica
cuando hace falta ida y vuelta de verdad, y aquí no.

### El porcentaje real sale de la máquina de estados

La forma de que el porcentaje **no sea inventado** es que el análisis sea una
**máquina de estados con fases nombradas** y un registro de transiciones que
solo se añade. El porcentaje es *fases completadas / fases totales*, y el relato
en vivo es el nombre de la fase en curso. Si una fase no se puede medir por
dentro, se dice qué fase es y no se finge avance dentro de ella.

### Cómo se ordena la cola — decidido el 15-ago con investigación

**Ni envejecimiento ni cuotas: se ordena por fecha límite.** Cada plan tiene un
**compromiso de primera respuesta**, y la cola se ordena por **cuál vence
antes**. Es lo que hacen las plataformas de soporte de verdad, y resuelve de una
vez las cuatro cosas que se pedían.

**La regla completa cabe en un `ORDER BY`:**

```sql
ORDER BY (recibido_el + compromiso_del_plan) ASC, recibido_el ASC
```

`recibido_el + compromiso` es la **fecha límite** de ese proyecto. Se atiende
primero el que vence antes. El desempate es el más viejo.

**Qué garantiza, punto por punto:**

| Lo que se pedía | Cómo lo cumple |
| --- | --- |
| Premium antes | Su compromiso es más corto → su límite llega antes |
| A igual plan, el más viejo | Mismo compromiso → ordena la fecha de llegada |
| Un `free` **no espera eternamente** | Su límite también llega, y entonces **adelanta** a premium que aún tienen holgura |
| Que dependa de la carga | Con muchos administradores todo se atiende dentro de plazo; con pocos, todo se retrasa **pero en el orden correcto** |
| Créditos | Compran el compromiso premium **para ese proyecto** |

**Por qué no envejecimiento a secas.** Evita el hambre, pero no **promete**
nada: no puedes decirle a un premium «te respondemos en X». Y el ritmo al que
sube la prioridad es un número mágico que nadie sabe justificar.

**Por qué no cuotas a secas.** Garantizan una **porción del caudal**, no un
**tiempo**. Con poca carga desperdician la ventaja del premium, y con mucha, un
`free` puede seguir esperando muchísimo: tiene su parte, pero no una fecha.

**Por qué la fecha límite sí.** Convierte «premium va antes» en **una promesa
con número**, que es justo lo que se está vendiendo; y el hambre desaparece **por
construcción**, sin ningún parámetro que ajustar.

#### Cuándo adelanta un `free` — con número

No hay que adivinarlo, se calcula. Un `free` adelanta a un `premium` cuando
lleva esperando más que la diferencia entre sus dos compromisos.

**Compromisos propuestos** (son una **promesa comercial**: los fija el cliente,
aquí solo se propone un punto de partida):

| Plan | Primera respuesta |
| --- | --- |
| `premium` y proyectos con créditos | **24 horas** |
| `plus` | **72 horas** |
| `free` | **15 días** |

Con esos números: un `free` adelanta a un `premium` recién llegado cuando lleva
esperando **más de 14 días**. Y adelanta a un `plus` recién llegado a los **12
días**. Son consecuencias aritméticas de la promesa, no perillas que tocar.

#### Un seguro que NO se implementa todavía

Si algún día hay atasco sostenido y **todo** está vencido, el orden degenera en
«el más vencido primero» y el premium pierde su ventaja. La defensa conocida es
un **suelo de reparto**: de cada diez que se toman, reservar algunas para
premium aunque aún tenga holgura.

**No se implementa ahora**: sería resolver un problema que todavía no existe. Se
deja escrito para reconocerlo el día que la métrica de vencidos no baje, y va a
`TESTING_PENDIENTE.md` como escenario de carga a probar.

**Fuentes:** [Políticas de SLA en Zendesk](https://support.zendesk.com/hc/en-us/articles/5600997516058-About-SLA-policies-and-how-they-work) ·
[Métricas por prioridad](https://www.eesel.ai/blog/zendesk-sla-policy-metrics-by-priority) ·
[EDF y menor retraso global](https://arxiv.org/pdf/math/0407136) ·
[Híbridos con envejecimiento](https://ijarcse.org/index.php/ijarcse/article/view/127) ·
[Envejecimiento](https://en.wikipedia.org/wiki/Aging_(scheduling))

---

### El hueco original del encargo: el hambre

El encargo dice «a igual plan, manda lo más viejo», pero **no dice qué pasa con
un proyecto `free` cuando entran premium sin parar**: se queda abajo para
siempre. Eso tiene nombre —*starvation*— y solución estándar: **envejecimiento**,
subir la prioridad según el tiempo esperado, de modo que todo acabe atendiéndose.
La alternativa es repartir por cuotas (de cada diez, siete premium, dos plus,
uno free).

**Decisión pendiente del cliente**, y va en el prompt de M6 como pregunta
explícita, no como algo que se decide sobre la marcha.

### Fuentes

- Entitlements como servicio de decisión y tipos de derecho:
  [Orb](https://www.withorb.com/blog/what-are-entitlements-in-saas) ·
  [Lago](https://getlago.com/blog/saas-entitlements) ·
  [Dodo Payments](https://dodopayments.com/blogs/entitlement-management-saas) ·
  [Schematic](https://schematichq.com/blog/entitlement-management-system)
- Modelo concreto de funciones, claves y eventos:
  [Stripe Entitlements](https://docs.stripe.com/billing/entitlements)
- Libro contable, idempotencia y doble gasto:
  [Payment System Design](https://singhajit.com/payment-system-design/) ·
  [Solving the Double Spend](https://medium.com/codetodeploy/solving-the-double-spend-system-design-patterns-for-bulletproof-fintech-ee5d73f33415) ·
  [La carrera que encontró un test de estrés](https://dev.to/xidoke/the-race-condition-a-stress-test-found-in-my-double-entry-ledger-and-how-i-fixed-it-b5o)
- Cola y toma exclusiva:
  [SKIP LOCKED para colas](https://www.netdata.cloud/academy/update-skip-locked/) ·
  [Guía de bloqueos de fila](https://scalablearchitect.com/postgresql-row-level-locks-a-complete-guide-to-for-update-for-share-skip-locked-and-nowait/) ·
  [Por qué SKIP LOCKED no basta para límites entre filas](https://terrislinenbach.medium.com/why-for-update-skip-locked-isnt-enough-using-pg-advisory-xact-lock-to-build-a-correct-postgresql-d3eb9db46473)
- Prioridad, cuotas y hambre:
  [Priority Queue Pattern](https://layrs.me/course/hld/11-cloud-design-patterns/priority-queue/) ·
  [Envejecimiento](https://en.wikipedia.org/wiki/Aging_(scheduling)) ·
  [Priorizar sin matar de hambre a nadie](https://www.supportbench.com/prioritize-internal-tickets-without-starving-paying-customers/)
- SSE frente a WebSocket:
  [SSE en Spring](https://www.baeldung.com/spring-server-sent-events) ·
  [La alternativa que deberías usar](https://germano.dev/sse-websockets/)
- Máquina de estados del análisis y registro de fases:
  [EDM-ARS, orquestador con FSM explícita](https://arxiv.org/pdf/2603.18273)
- Cuántos servicios: [Modular Monolith 2026](https://dev.to/x4nent/the-modular-monolith-2026-complete-guide-spring-modulith-archunit-fitness-functions-and-lessons-878) ·
  [Bounded contexts de GitLab](https://handbook.gitlab.com/handbook/engineering/architecture/design-documents/modular_monolith/decisions/002_bounded_contexts_definition)

---

## 3. Lado del autor — los ODS

### 3.1 La guía, gratis

Junto al selector de ODS, **en letra pequeña y bien colocada** —no un cartel—:
«¿No estás seguro?», y debajo el botón **«Abrir guía»**. Tratamiento tipográfico
y de jerarquía como cualquier ayuda contextual profesional: presente para quien
la necesita, invisible para quien no.

Abre un **carrusel** con los **17 ODS**, uno a uno: qué es cada uno, con
**imágenes**, ejemplos y explicación clara y fácil. **Calidad premium de
verdad**, con las dos skills de front y todas las leyes de interfaz. El objetivo
no es decorar: es que el autor entienda lo suficiente para **elegir él** qué ODS
aplica a su proyecto.

**Es gratis a propósito.** Es la parte que da valor sin cobrar y la que hace que
el análisis de pago tenga sentido.

### 3.2 El análisis personalizado, de pago

Debajo del carrusel, **siempre visible**: «Ver cómo se aplicaría a mi proyecto».

Analiza la ficha real del proyecto y responde **qué ODS aplican y por qué**, con
una profundidad que no da ninguna otra plataforma. Si el resultado se parece a lo
que devolvería una IA genérica, **no justifica el cobro** y no está terminado.
Antes de escribirlo se investiga qué analizan otros motores de plataformas
similares, para superarlo aquí.

**El progreso es real, nunca decorativo.** Un **círculo tipo donut**, gris, que
se va llenando en azul con el **porcentaje verdadero**; al lado, el relato en
vivo de qué está analizando el motor en cada momento —como una IA generativa que
enseña lo que hace—. **Nada inventado**: si el porcentaje no se puede medir, se
mide lo que sí se pueda y se dice qué significa.

El análisis puede tardar minutos. Se busca que sea **óptimo, sin sacrificar
profundidad**; los planes altos tendrán un motor **más profundo y más rápido**.

### 3.3 El visor de reestructuración

**Panel propio a pantalla completa. No es un visor de PDF ajeno**: es una
navegación nueva, hecha por nosotros para este proyecto.

La IA propone correcciones sobre el proyecto **en tiempo real** y el autor
**acepta, edita a mano o rechaza** cada una. Al terminar: aceptar y enviar, y
descargar copia.

Se habilita **por plan o por créditos**. Con créditos comprados para ese
proyecto, queda habilitado para ese proyecto.

---

## 4. Lado del administrador — dos motores

### 4.1 Cola de prioridad

Ordena lo que llega. Evalúa **plan, créditos, antigüedad** y sus empates:

- A igual plan, manda **lo más viejo**.
- Un proyecto viejo con plan barato puede quedar **por debajo** de uno nuevo
  premium.
- Lo enviado con créditos entra con su propia prioridad.

**Sabe qué está en revisión** y no lo pone primero, pero **no lo saca de la
cola**: solo sale cuando está aprobado y respondido. Si quien lo tomó lo suelta,
**vuelve conservando su prioridad**.

### 4.2 Asignación exclusiva

Un proyecto lo trabaja **un solo administrador**. Si dos pulsan a la vez, se
asigna al primero y **al otro le llega en tiempo real —sin recargar— que no se
le asignó**, y busca otro.

**Van separados y sincronizados.** Cada motor a lo suyo —uno ordena, otro
reparte— hablándose en milisegundos, para que ninguno acumule responsabilidades
que no le tocan. Si al investigar resulta que la industria lo resuelve mejor con
otra forma, **se argumenta y se cambia**: esto es la intención, no el diseño
cerrado.

**Tiene que aguantar** miles de administradores y millones de peticiones. El
listón no es que funcione con tres.

### 4.3 Lo que se ve en validación

De cada proyecto se verá **de qué manera llegó**: con qué plan, con qué
créditos. Auditado, no deducido.

### 4.4 Motor de análisis del administrador

Extensión del mismo núcleo, con más funciones. **Ya hay una parte en el código**
(el motor de resumen): hay que **auditarla y subirla de nivel**, no darla por
buena.

---

## 5. Pasarela de pagos — protocolo obligatorio

**Esto se aplica entero cuando se toque la pasarela, los créditos, las
suscripciones o cualquier cosa que habilite funciones por dinero.** Está
transcrito del cliente y **solo se puede endurecer, nunca rebajar**.

1. **Primero como atacante (sombrero negro).** Investigar en la web **todos** los
   métodos que existan para romper un sistema de pagos, del más peligroso al
   menos. **Una, dos, tres, cuatro, cinco, seis veces**, las que hagan falta,
   hasta reunir **muchos** métodos. No se pasa de aquí con una lista corta.
2. **Después como defensor (sombrero blanco).** Investigar igual de a fondo cómo
   se blinda cada vector y **parchearlo aquí**, uno por uno. Cubrir todo,
   absolutamente todo. **Ningún hueco, ninguna fuga.**
3. **Varias pasadas y varios agentes.** **Cinco, seis, diez veces** si hace
   falta, con **la cantidad de agentes que haga falta**, cada uno buscando bugs y
   brechas. Objetivo: **el 100 % de los casos**.
4. **Prueba con dinero real.** Cuentas por cada nivel, pagando de verdad contra
   la plataforma real. **Hasta que la transacción no esté confirmada, la función
   no se habilita.** Se comprueba de forma real.

---

## 6. Testing

Hay una fase de testing al final, y **la lista se va escribiendo desde ahora**
en **`TESTING_PENDIENTE.md`**. Cualquier chat que cierre un bloque anota ahí lo
que no pudo comprobar. Ver ese documento.

---

## Anexo A — el encargo original, literal

> Lo que sigue es la transcripción del encargo del cliente del 15-ago-2026, sin
> corregir ni resumir. **Manda sobre cualquier interpretación** que se haya
> hecho de él en las secciones anteriores. Si algo de arriba lo contradice,
> vale esto.

```
Nosotros vamos a hacer un tema de gestión de créditos. De momento no lo vamos a
diseñar, pero es para que veas más o menos cómo va la cosa para ir modelando
algunas partes. Manejaremos suscripciones, un tema de créditos, o una
suscripción... o un sistema de créditos para ciertas funciones de la plataforma.
Puede optar por diferentes suscripciones, diferentes niveles; algunas
desbloquearán más cosas, lógicamente. Si están en la free o en alguna suscripción
de un nivel un poco más bajo, como no tiene desbloqueadas ciertas funciones del
sistema, tendría que optar por comprar una suscripción más alta o un sistema de
créditos para un proyecto puntual en específico que desee. Entonces no compra
suscripción, sino que es por uso, para un proyecto en específico, ciertas
funcionalidades, para estudiantes, profesores o cualquier cliente, a la hora de
cargarlo.

Ese tema de las suscripciones y los créditos hay que hacer una clase global para
manejar todo eso, para que habilite las opciones según qué tipo de suscripción
tenga. Eso tiene que estar bien seguro, porque aquí está el dinero, está el pago.
Tiene que buscar bien en la web para que eso no lo hackeen, para que no tenga
huecos ni fugas de seguridad. Aquí dedicaremos varias fases; revisaremos cinco,
seis, diez veces si es necesario, con varios agentes para identificar cada bug y
cada brecha de seguridad. Investigar bien en la web: primero como un atacante, un
sombrero negro, todos los métodos que haya para intentar hackear, desde lo más
riesgoso hasta lo menos riesgoso, todos los métodos que haya; investigarás una,
dos, tres, cuatro, cinco, seis veces hasta que encuentres muchos métodos, las
veces necesarias, para parcharlos aquí. Luego actuarás como un hacker de sombrero
blanco para investigar bien en la web y cubrir todas esas brechas de seguridad de
la pasarela de pago, que no venga ningún hacker a querer hackearlo. Tiene que
estar bien seguro el tema de los pagos. Blindar todo, absolutamente todo, no
dejar ningún hueco; pasar tres, cuatro, cinco, seis, diez veces con la cantidad
de agentes necesaria. Eso cuando lo hagamos, pero déjalo en memoria a ese nivel
de rigurosidad tal cual, sin omitir, y en los MD, para que salga tal cual en
cualquier chat, sin omitir nada, sino agregando más rigurosidad todavía si es
necesario.

En el apartado de los ODS: que el usuario que carga su proyecto seleccione los
ODS que él crea que su proyecto tiene. Y si no está seguro, le vamos a
implementar un apartado de una guía. Ahí al lado de los ODS, con ese diseño bien
puesto con las skills: si no está seguro, una pregunta en letras pequeñitas, bien
profesional, con las leyes de diseño de interfaz, «¿no estás seguro? utiliza
nuestra guía», y abajo el botón de abrir guía. Y ahí le abrirá una guía de
calidad premium, nivel pro, bien explicada, bien fácil, bien detallada, con
imágenes, ejemplos, bien clara. Una guía tipo carrusel, tipo presentación de
diapositivas, para cada ODS en específico, los 17, con imágenes, bien descrito,
calidad premium. Tendrás que buscar bien en la web, bien diseñado, bien bonito,
con nuestras skills de frontend, las dos, como lo haría un diseñador frontend
profesional.

Abajo de esa guía siempre estará el botón «ver cómo se aplicaría a nuestro
proyecto». El usuario puede ver toda la guía general y ver a qué van los ODS,
para relacionarlos con su proyecto. Y al pulsar ese botón se abriría otro
apartado donde la IA analizaría en tiempo real. Que sea un tiempo óptimo, que no
tarde tanto, pero en todo momento estará el estado real del análisis en pantalla,
el porcentaje real, no inventado: un círculo a modo de donut, un círculo gris y
el porcentaje de carga en azul, que irá llenando el círculo, y ahí saldrá en
tiempo real lo que va haciendo la IA, qué parte va analizando, como si fuera una
IA generativa que va mostrando lo que hace, hasta que llegue a 100 y le muestre
el análisis. Que no omita ningún nivel de detalle, que analice a fondo; si tiene
que tardar 7 o 10 minutos, ya veremos. En suscripciones más altas los análisis
serán de calidad todavía más alta y un poco más rápidos: habrá que implementar
una versión más premium del motor.

Esta función es cuando el usuario haya comprado los créditos. Si no los compra,
no. El carrusel es gratis, de manera general, qué es cada ODS. El análisis
personalizado es el otro botón, y ahí bien blindado, que no venga cualquiera a
alterar el sistema y acceder a funciones que no. Haremos muchas pruebas para
cubrir todos los casos al 100 %.

Nuestras cuentas de estudiantes tendrán todo desbloqueado al nivel máximo
mientras creamos el sistema. Ya crearemos cuentas para probar cada nivel de
suscripción, que de verdad sea real, y que deban pagar de forma real contra la
plataforma real; hasta que el dinero no sea confirmado, que llegó la transacción,
no se habilita.

El análisis de IA: un análisis premium de su proyecto, de qué ODS aplicaría más y
por qué. Algo no visto, que no hay en ninguna plataforma, que aporte valor de
verdad. Investigar bien en la web qué podríamos analizar, qué otros motores hay
en otras plataformas similares, y mejorarlos. Que le reestructure su proyecto si
es necesario, de la manera más profesional, si el usuario lo desea, o que lo vaya
guiando de manera manual en tiempo real: que le abra un visor de su proyecto en
tiempo real y le sugiera las correcciones; el usuario las acepta o no, y aun así
puede editarlo de manera manual. Ese visor se habilita dependiendo de la
suscripción. Con el sistema de créditos, si compró crédito para ese proyecto,
tendrá todas las opciones habilitadas para ese proyecto. Si se maneja por
suscripción, habrá que hacer bien el catálogo de habilitación según qué plan.

Dependiendo de la cantidad de créditos, saldrá cuántos créditos necesita para
hacer un análisis completo de ese proyecto, o para un análisis a medias donde se
habilita solo la corrección en tiempo real o solo el motor de IA. Haremos una
escala. Con un aporte de valor: que valga más la pena comprar más créditos. Si
con el motor de IA son 50, la segunda función quizás 100; no, 95 o 90, para que
se haga un descuento y el usuario vea el valor y se decida a comprar más
créditos. Estrategia de marketing bien profesional.

El visor es diseñado por nosotros, especializado para nuestro proyecto. No es un
visor de PDF de Google ni cualquiera: es un panel dinámico, una navegación nueva,
un panel completo que cubra toda la pantalla, para hacer ese análisis del
proyecto en tiempo real, y el usuario al final pueda aceptar todo y enviar, y
descargarlo también.

Cuando estemos en la revisión, a los proyectos enviados con un plan más premium
les daremos más prioridad: habrá orden de prioridad según el plan para que la
respuesta sea más rápida, y a los enviados con créditos también. Saldrá auditado
de qué manera fue enviado el proyecto. Hay que corregir la vista admin para eso.

De momento no habrá pasarela de pagos, pero para diseñar esto hay que ir
estableciendo las suscripciones y las habilitaciones. Podemos hacer una pasarela
de pagos simulada, simplemente simulada, pero con toda la lógica establecida de
manera real. Estructuremos el catálogo para los planes: el free, el plus y el
premium. El premium tiene desbloqueadas todas las funciones del sistema, el plus
unas cuantas. Simulemos esta plataforma de momento para establecer toda la lógica
de manera correcta. Hacemos el panel bien bonito, que muestre las ofertas, bien
desarrollado, como cualquier plataforma para sus planes de pago, y ya en su
momento lo conectaremos a una plataforma real y de manera bien segura.

Luego, en validación, el rediseño: según cómo van llegando los proyectos les
daremos el orden de prioridad. Haremos una lógica de cola de prioridad en el
backend que evalúe. Nosotros en la validación veremos el orden que la lógica va
imprimiendo. Si tienen el mismo plan, hay que darle prioridad a lo más viejo. Esa
lógica bien profesional, un pequeño motor dedicado exclusivamente a eso, que
evalúe los múltiples casos que se pueden presentar para ver cuál tiene más
prioridad: los diferentes créditos que se hayan comprado, si se mandaron a la
misma hora pero uno es de un plan más pro, si uno es más viejo que otro pero el
más viejo tiene un plan más económico que el más premium. Investigar bien en la
web cómo hacen otras plataformas enterprise esa lógica de cola de atención, bien
profundo, para saber qué plan conviene más a nuestro proyecto.

Esa gestión estará en tiempo real por diferentes admins. Habrá una bandeja donde
estarán todas esas peticiones, que verán todos los admins. Un admin agarrará una
y el estado se actualizará enseguida. No debe permitir que dos admins agarren la
misma: si otro la agarró, después de un tiempito le saldrá que no fue asignada,
que ya fue tomada por otro admin, y buscará otra. Para garantizar que si hay
muchos usuarios viendo lo mismo y muchos dan clic a la misma petición, solo se le
asigne a uno, al primero que la tomó. Investígala bien en la web, cómo hacen
otras plataformas esa parte, de manera bien profesional. Se le avisa al otro
admin en tiempo real, sin necesidad de recargar la página. Y si el primero no la
continúa, la deshace, vuelve otra vez al panel para que otro admin la agarre, y
según el motor de prioridad sigue teniendo alta prioridad, sigue arriba.

El motor no desaudita ninguna de las revisiones pendientes hasta que es aprobada
y se reenvió la respuesta al usuario; lo que pasa es que el motor es consciente
de que esa está en revisión, y entonces no la pone primera, pone las otras que
están pendientes. Ese motor es consciente de qué admin está trabajando en qué
cosa. Todo debe funcionar bien habiendo mil administradores arreglando mil, dos
mil, cinco mil, diez mil proyectos; con muchísima carga de usuarios y muchísimas
peticiones a la vez. Todo dinámico, profesional.

Sugerencia: quizás no dos motores, sino uno que gestione la cola; o mejor
separaditos, para que cada uno se dedique a una cosa. Uno que gestiona la cola y
tiene presente lo que está en revisión, y otro pendiente de qué admin agarró qué
cosa, para asegurarse de que solo se le asigne a uno. Cada uno enfocado en lo
suyo para que no haya errores, sincronizados entre sí para manejar el estado y el
flujo en tiempo real. Apenas el motor de cola asigna, en milisegundos le llega
que está en revisión. Y el otro motor, pendiente de si el admin lo libera o lo
reenvió, para darle el estado real al motor de cola, que actualiza el estado del
proyecto o lo elimina de la cola si ya se envió. Pero investiga bien en la web
todo esto e implementa lo más correcto aquí.

En esa parte de validación el rediseño será bien grande: sus modales, sus paneles
para todo lo que te estoy diciendo. Y luego el otro motor de IA para el análisis
del proyecto para la parte de los admins, que tendrá muchas más funciones.

Investiga bien en la web todo, para todos los apartados, diseñando motores más
premium que los de otras plataformas, exclusivos para esta plataforma, con
resultados por los que haya que pagar de verdad, que no se encuentran en otras
guías. Que no falle con 10.000, 100.000 usuarios, un millón de usuarios, millones
de peticiones, miles de admins.

Deja todo esto en memoria y en los MD para que cualquier chat lo sepa tal cual,
sin omitir nada. Haremos varias fases con sus prompts de backend y frontend, al
detalle, repartidos entre Ana y yo, de manera que se pueda trabajar en paralelo.
En este chat haremos más backend que frontend, sobre todo los motores.

Cuando lleguemos a la fase de testing, con la plataforma bastante avanzada: haz
un MD para los testing pendientes, que cualquier chat sepa que ahí van los
testing pendientes y vaya agregando. Lo probaremos con agentes integrados en
nuestro código que prueben con varios proyectos reales ese motor, en busca de
fallos o de que entregue los resultados de nivel premium que estamos hablando,
que ameriten el cobro. Agentes que den reportes tal cual de lo que hizo el motor,
y mejorar lo que haga falta.
```
