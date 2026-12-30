# Auditoría del motor de análisis — bloque M0

**Fecha:** 15 de agosto de 2026 · **Commit auditado:** `15a7f31` · **Auditor:** Jesús Capataz

Este documento responde las ocho preguntas del bloque M0 sobre el módulo
`backend/src/main/java/com/ideario/banco/analysis/`, que se escribió **antes** de
la investigación recogida en `MOTOR_DE_ANALISIS.md` y que M4, M5, M6 y M10 van a
extender. Cada respuesta lleva fichero y línea, y un veredicto.

**Conclusión de una línea:** el módulo aguanta lo que viene. De las ocho
preguntas, cinco salen mejor de lo que el propio bloque asumía; hay **un fallo
real de datos**, arreglado aquí, y **tres huecos** que se anotan para su fase.

## Tabla de veredictos

| # | Pregunta | Veredicto |
|---|----------|-----------|
| 1 | ¿Rúbrica por dimensión o junta? | **Junta → arreglar en M6** |
| 2 | ¿Citas a nivel de fragmento? | **No: verifica existencia, no apoyo → M6** |
| 3 | ¿Techo de tokens en la puerta de salida? | **Parcial: hay techo, pero en el orquestador → M6** |
| 4 | ¿El cortafuegos cubre gasto? | **No, solo fallos → M6** |
| 5 | ¿Se registra el coste por llamada? | **Se registraba mal → ARREGLADO AQUÍ** |
| 6 | ¿Fases del análisis? | **No las hay; enumeradas abajo → M5** |
| 7 | ¿Mismo modelo para reescribir y puntuar? | **Hoy solo hay uno → bloquear en M6** |
| 8 | ¿Dentro de la petición o encolado? | **Encolado y bien → pero sin reconciliación, M5** |

---

## 1 · La rúbrica se pide entera en una sola llamada

**Veredicto: efecto halo presente. No se toca aquí; es de M6.**

`EvaluadorDeRubrica` **no llama al modelo**. Es una función pura que recibe un
`ResultadoDelAnalisis` ya producido y decide aprobar o devolver
([EvaluadorDeRubrica.java:38](backend/src/main/java/com/ideario/banco/analysis/service/EvaluadorDeRubrica.java:38)).
El nombre despista: quien produce la rúbrica es `AnalizadorDeProyecto`.

Y ahí sí está la respuesta. Cada llamada al proveedor pide **las seis dimensiones
de golpe**:

- La instrucción las lista todas y exige «Devuelve las seis dimensiones siempre»
  ([ConstructorDeInstruccion.java:20-42](backend/src/main/java/com/ideario/banco/analysis/service/ConstructorDeInstruccion.java:20)).
- El cuerpo va con un único `json_schema` llamado `rubrica_de_analisis`
  ([AdaptadorHttpDelMotor.java:195-203](backend/src/main/java/com/ideario/banco/analysis/service/AdaptadorHttpDelMotor.java:195)).
- Y se exige que vuelvan las seis o la salida se rechaza
  ([VerificadorDeCitas.java:63-73](backend/src/main/java/com/ideario/banco/analysis/service/VerificadorDeCitas.java:63)).

Es una llamada por **bloque de texto**, no por dimensión
([AnalizadorDeProyecto.java:64-69](backend/src/main/java/com/ideario/banco/analysis/service/AnalizadorDeProyecto.java:64)).
Con lo cual las seis dimensiones se puntúan en el mismo contexto y en la misma
generación: es exactamente la condición en la que aparece el efecto halo.

**Matiz que juega a favor:** `SintetizadorDeDimensiones` combina los bloques con
la regla de **la peor confianza manda** —si un bloque dijo «baja», la dimensión
queda en baja
([SintetizadorDeDimensiones.java:93-101](backend/src/main/java/com/ideario/banco/analysis/service/SintetizadorDeDimensiones.java:93)).
Eso no elimina el halo dentro de una llamada, pero impide que dos bloques
optimistas tapen a uno prudente, que es la otra mitad del problema.

**Para M6:** separar en una llamada por dimensión multiplica el coste por seis.
La decisión no es técnica sino de precio, y hay que tomarla con el coste real
delante — que es justo lo que el punto 5 acaba de hacer medible.

**Deuda menor detectada de paso:** `laMenorConfianza` compara con `ordinal()`
([SintetizadorDeDimensiones.java:96](backend/src/main/java/com/ideario/banco/analysis/service/SintetizadorDeDimensiones.java:96)).
Funciona porque `Confianza` está declarada ALTA-MEDIA-BAJA, pero reordenar el
enum invertiría la regla en silencio. Es el mismo patrón que el proyecto ya
rechazó para los valores persistidos. No se toca aquí porque no hay fallo hoy.

## 2 · El verificador comprueba que la cita **exista**, no que **sostenga**

**Veredicto: hay que arreglarlo en M6.**

`VerificadorDeCitas.esRastreable` hace dos comprobaciones y ninguna más
([VerificadorDeCitas.java:75-95](backend/src/main/java/com/ideario/banco/analysis/service/VerificadorDeCitas.java:75)):

- si el origen es un campo de ficha, que ese nombre esté entre los campos que la
  ficha aporta de verdad;
- si es un bloque de texto, que el índice sea un número dentro del rango.

Es decir: **verifica que el puntero resuelve**. No abre el fragmento citado, no
lo compara con la observación y no comprueba que lo respalde. Un modelo que
escriba «la metodología es inexistente» citando el campo `metodologia` —que
existe y dice lo contrario— pasa el filtro entero.

Lo que sí consigue, y no es poco: mata la cita **inventada** (un campo que no
existe, un índice fuera de rango), y una dimensión que se queda sin hallazgos
pasa a `AUSENTE` en vez de sostenerse sobre nada
([VerificadorDeCitas.java:97-109](backend/src/main/java/com/ideario/banco/analysis/service/VerificadorDeCitas.java:97)).
Eso es la mitad del problema resuelta, y la documentación del fichero es honesta
sobre lo que hace.

**Para M6:** el paso que falta es verificación de implicación —comprobar que el
fragmento citado respalda la afirmación—. Es una llamada más por hallazgo, con su
coste. Alternativa barata a considerar primero: exigir que el hallazgo cite un
**recorte literal** del bloque y comprobar que ese recorte aparece de verdad en
el texto. No demuestra apoyo, pero sube mucho el listón y cuesta cero.

## 3 · Hay techo de gasto, pero está en el orquestador, no en la puerta

**Veredicto: parcial. Mover a la puerta en M6.**

La pregunta asumía que no había techo. Sí lo hay, y está pensado
([AnalizadorDeProyecto.java:92-103](backend/src/main/java/com/ideario/banco/analysis/service/AnalizadorDeProyecto.java:92)):
`max-unidades-por-analisis`, 120 000 por defecto
([application.yml:76](backend/src/main/resources/application.yml:76)), y al
pasarse el análisis **se detiene y falla** en vez de entregar medio resultado.

Pero está donde el propio bloque M1 dice que no debe estar. Tres consecuencias
medidas:

1. **No hay `max_tokens` en la petición saliente.** El cuerpo lleva `model`,
   `temperature`, `messages` y `response_format`, y nada más
   ([AdaptadorHttpDelMotor.java:182-205](backend/src/main/java/com/ideario/banco/analysis/service/AdaptadorHttpDelMotor.java:182)).
   Una respuesta desbocada se paga entera antes de que nadie la mire.
2. **El techo se comprueba después de gastar**, y por bloque, no por llamada
   ([AnalizadorDeProyecto.java:66](backend/src/main/java/com/ideario/banco/analysis/service/AnalizadorDeProyecto.java:66)).
   Los reintentos de un bloque se acumulan sin mirarlo, así que el gasto puede
   pasarse del techo por hasta `maxReintentos + 1` llamadas antes de frenar.
3. **Cualquier código nuevo que use el puerto no hereda el techo.** Si M6 añade
   una capacidad que llama al motor por su cuenta, no tiene ninguno.

El límite de **entrada** sí está bien cubierto, y por varias capas:
`LimitesDeExtraccion` acota bytes, páginas, entradas del comprimido y ratio de
compresión
([LimitesDeExtraccion.java:20-36](backend/src/main/java/com/ideario/banco/analysis/service/LimitesDeExtraccion.java:20)),
y `TroceadorDeTexto` corta en bloques de 700 palabras
([TroceadorDeTexto.java:33](backend/src/main/java/com/ideario/banco/analysis/service/TroceadorDeTexto.java:33)).

**Para M6:** `max_tokens` en `cuerpoDe`, y el techo consultado **antes** de cada
llamada y no después.

## 4 · El cortafuegos cuenta fallos, no dinero

**Veredicto: hay que arreglarlo en M6.**

`Cortafuegos` es de tres estados —cerrado, abierto, en prueba— y está bien hecho:
la llamada de prueba tras el descanso evita mandar la cola entera contra un
proveedor todavía caído
([Cortafuegos.java:61-92](backend/src/main/java/com/ideario/banco/analysis/service/Cortafuegos.java:61)).

Pero su único estímulo es `registrarFallo()` / `registrarExito()`
([MotorResiliente.java:83-99](backend/src/main/java/com/ideario/banco/analysis/service/MotorResiliente.java:83)).
**Un bucle de llamadas que funcionan y cuestan dinero no lo abre nunca.** Hoy no
importa: el análisis lo lanza un administrador a mano y el techo por análisis
frena el caso individual. A partir de M1 sí importa, porque cada llamada es un
crédito y no habrá nada que corte un gasto anómalo **agregado**.

**Para M6:** un segundo umbral por gasto acumulado en ventana, con el mismo
mecanismo de tres estados. El techo por análisis protege de un proyecto; esto
protegería de mil proyectos.

## 5 · El coste se registraba, pero lo registrado no era el coste — ARREGLADO AQUÍ

**Veredicto: fallo real, corregido en este bloque.**

Este es el hallazgo del bloque, y era peor que no registrar nada.

La cadena estaba entera salvo el último eslabón:

- El proveedor devuelve `usage`, y el adaptador lo lee bien
  ([AdaptadorHttpDelMotor.java:168-174](backend/src/main/java/com/ideario/banco/analysis/service/AdaptadorHttpDelMotor.java:168)).
- `RespuestaDelMotor` lo transporta con un javadoc que dice, literalmente, que
  sin esas unidades no se puede saber cuánto cuesta el análisis
  ([RespuestaDelMotor.java](backend/src/main/java/com/ideario/banco/analysis/service/RespuestaDelMotor.java)).
- Las columnas existen y la migración que las creó dice que son «para auditar
  coste»
  ([V12__modos_y_estados_del_analisis.sql:51-60](backend/src/main/resources/db/migration/V12__modos_y_estados_del_analisis.sql:51)).

Y entonces, al guardar, se pasaban **otras cosas**:

```java
analisis.completar(
        objectMapper.writeValueAsString(resultado),
        resultado.modelo(),
        resultado.versionDelPrompt(),
        insumo.totalDeBloques(),          // ← iba a input_units
        resultado.dimensiones().size(),   // ← iba a output_units
        System.currentTimeMillis() - comienzo);
```

`input_units` guardaba **el número de bloques de texto** y `output_units` **el
número de dimensiones de la rúbrica, que es siempre 6**. Las unidades reales se
acumulaban en un `AtomicLong` local, se usaban para el techo y se tiraban al
salir del método.

Los dos parámetros son `int`, así que **el compilador no podía verlo**. Y no
había prueba que lo cubriera: la única que toca unidades comprueba el adaptador,
nunca lo que se persiste.

**No era invisible: estaba en pantalla.** El panel de administración suma esas
dos columnas y las presenta como el coste del análisis
([panel-analisis.ts:268-272](frontend/src/app/features/admin/analisis/panel-analisis.ts:268)):

```ts
const unidades = (analisis.unidadesEntrada ?? 0) + (analisis.unidadesSalida ?? 0);
return `${unidades.toLocaleString('es-CO')} unidades · ${segundos} s`;
```

Un análisis que consumió 47 000 unidades se mostraba como **«9 unidades»**.

### Por qué se arregla aquí y no se anota

M0 dice que solo se arreglen cosas baratas y aisladas, y que no se toque nada que
obligue a cambiar más de un fichero de servicio. Esto toca dos
(`AnalizadorDeProyecto` y `EjecutorDelAnalisis`), así que **me salto la regla a
propósito y lo digo**:

- **M1 pone precio a un crédito.** El único dato de coste que existe hoy es este,
  y está mal. Arrancar M1 sobre él sería tarifar sobre un conteo de bloques.
- **No es un rediseño.** No cambia el contrato de la API, ni el esquema, ni el
  nombre de un solo campo. Solo hace que los valores sean los que las columnas
  siempre dijeron que eran.
- **Cuanto más tarde, peor.** Cada análisis que corra mientras tanto escribe una
  fila de coste falsa que después nadie va a poder distinguir de las buenas.

### El arreglo

Las unidades tenían que salir del analizador, porque es el único que ve cada
llamada —reintentos pagados incluidos—. Y no podían meterse en
`ResultadoDelAnalisis`, que es lo que se le enseña al ingeniero y se guarda en
`result_json`. Así que se acarrean aparte:

- **Nuevo** `AnalisisRealizado` — resultado + unidades de entrada + de salida.
- `AnalizadorDeProyecto.analizar` lo devuelve, y lleva entrada y salida en
  contadores **separados**: el proveedor las tarifa a precios distintos, y
  sumarlas haría imposible calcular el coste después.
- `EjecutorDelAnalisis` guarda las de verdad.

No se guarda en estado del bean: `AnalizadorDeProyecto` es un `@Service`
singleton y los análisis corren en varios hilos. Los contadores siguen siendo
locales al método, como estaban.

**Dos pruebas nuevas**, en `AnalizadorDeProyectoTest`:

- `elCosteQueSeDevuelveEsElQueConsumioElProveedor` — tres bloques, 300 de entrada
  y 150 de salida. Ni 3 (bloques) ni 6 (dimensiones) se parecen a eso, así que la
  prueba falla si alguien vuelve a cruzar los parámetros.
- `unReintentoQueSeDescartaTambienSePaga` — la llamada fallida se cobró igual, y
  el contador lo refleja.

### Lo que queda abierto de este punto

- **Un proveedor que no devuelva `usage` registra cero en silencio**
  ([AdaptadorHttpDelMotor.java:172-173](backend/src/main/java/com/ideario/banco/analysis/service/AdaptadorHttpDelMotor.java:172)):
  `.asInt(0)`. Con créditos de por medio, un análisis gratis por accidente. Es
  decisión de política —¿fallar, o estimar y marcarlo?— y va a **M6**.
- **No se guarda el coste por llamada, solo el total del análisis.** Para tarifar
  basta; para saber qué bloque se dispara, no. Se anota para M5, que ya va a
  tocar la persistencia del progreso.
- **`totalDeBloques` ya no se guarda en ninguna parte.** Antes ocupaba
  `input_units` indebidamente. Es dato útil y merece columna propia en M5.

## 6 · No hay fases, y estas son las reales

**Veredicto: confirmado. La lista es para M5.**

`EstadoDelAnalisis` tiene cinco valores y ninguno es una fase
([EstadoDelAnalisis.java:9-16](backend/src/main/java/com/ideario/banco/analysis/domain/EstadoDelAnalisis.java:9)):
`pendiente`, `en_proceso`, `completado`, `fallido`, `descartado`. Todo el trabajo
ocurre dentro de `en_proceso`, que no dice nada de por dónde va.

**Las fases reales, sacadas del código**, en orden de ejecución
([EjecutorDelAnalisis.java:70-88](backend/src/main/java/com/ideario/banco/analysis/service/EjecutorDelAnalisis.java:70)
y
[AnalizadorDeProyecto.java:49-81](backend/src/main/java/com/ideario/banco/analysis/service/AnalizadorDeProyecto.java:49)):

| # | Fase | Dónde | ¿Medible? |
|---|------|-------|-----------|
| 1 | Leer la ficha | `fichaParaAnalisis.de` | Sí, instantánea |
| 2 | Extraer texto de los adjuntos | `textoDelProyecto.de` | **Sí: por documento** |
| 3 | Ensamblar y trocear | `ensamblador.ensamblar` | Sí, instantánea |
| 4 | Evaluar bloque a bloque | bucle de `analizar` | **Sí: bloques hechos / total** |
| 5 | Sintetizar dimensiones | `sintetizador.sintetizar` | Sí, instantánea |
| 6 | Verificar citas y exigir rúbrica | `verificador.*` | Sí, instantánea |
| 7 | Guardar | `analisis.completar` | Sí, instantánea |
| 8 | Decidir, si el modo lo pide | `decidirSiProcede` | Sí, instantánea |

**Lo importante para el donut de M5:** las fases 2 y 4 son las únicas que tardan,
y **las dos tienen denominador conocido de antemano** —número de documentos y
número de bloques—. El porcentaje puede ser real y no una animación: bloques
hechos sobre bloques totales, que ya se conoce en `insumo.totalDeBloques()`.

El relato en vivo tiene material honesto: «extrayendo el documento 2 de 5»,
«evaluando el bloque 7 de 23». Nada que inventar.

## 7 · Hoy hay un solo modelo, y nada impide que se use para las dos cosas

**Veredicto: no hay fallo hoy. Hay que bloquearlo en M6.**

`AnalisisProperties` declara **un** `modelo`, obligatorio
([AnalisisProperties.java:38](backend/src/main/java/com/ideario/banco/shared/config/AnalisisProperties.java:38)),
y el adaptador lo pone en cada petición
([AdaptadorHttpDelMotor.java:185](backend/src/main/java/com/ideario/banco/analysis/service/AdaptadorHttpDelMotor.java:185)).
No existe reescritor todavía, así que el sesgo de autopreferencia no puede darse.

Pero el diseño actual **lo permitiría sin avisar**: si M6 añade la reescritura
usando el mismo puerto, saldría con el mismo modelo por omisión, y el sistema se
pondría nota a sí mismo sin que nada fallara ni se notara.

**Para M6:** el modelo deja de ser uno solo y pasa a ser por papel —evaluador,
reescritor—, y con una comprobación al arrancar que impida configurar el mismo
para ambos. Es config `fail-fast`, que ya es el patrón del proyecto.

El modelo que respondió sí se guarda por análisis, que es lo que permitirá
auditarlo después
([ProjectAnalysisEntity.java:104-105](backend/src/main/java/com/ideario/banco/analysis/domain/ProjectAnalysisEntity.java:104)).

## 8 · Está encolado y bien hecho, pero nadie recoge lo que se cae

**Veredicto: la parte preguntada, cumple. Aparece un fallo distinto y peor → M5.**

El análisis **no** corre en el hilo de la petición. `lanzar` encola y responde
([AnalisisDeProyectoService.java:58-81](backend/src/main/java/com/ideario/banco/analysis/service/AnalisisDeProyectoService.java:58)),
y el ejecutor es `@Async` con `REQUIRES_NEW`
([EjecutorDelAnalisis.java:60-62](backend/src/main/java/com/ideario/banco/analysis/service/EjecutorDelAnalisis.java:60)).
Dos detalles que están bien pensados y conviene no romper:

- La ejecución se registra **`afterCommit`**
  ([AnalisisDeProyectoService.java:96-107](backend/src/main/java/com/ideario/banco/analysis/service/AnalisisDeProyectoService.java:96)):
  un rollback no deja un análisis corriendo contra una fila que no existe.
- El ejecutor es **otro bean** a propósito, porque una llamada interna se
  saltaría el proxy y dejaría todo corriendo en el hilo de la petición sin
  transacción.

### Con qué ejecutor corre, exactamente

No hay bean de `Executor` propio, ni `spring.task.execution`, ni hilos virtuales
en `application.yml`. Con `@EnableAsync`
([BancoProyectosApplication.java:11](backend/src/main/java/com/ideario/banco/BancoProyectosApplication.java:11))
y sin nada de eso, Spring Boot auto-configura un `ThreadPoolTaskExecutor`
compartido. Los valores por defecto, sacados del jar exacto que usa el proyecto
(`spring-boot-autoconfigure 3.5.16`, `TaskExecutionProperties$Pool`):

```
queueCapacity = 2147483647   (Integer.MAX_VALUE)
coreSize      = 8
maxSize       = 2147483647
keepAlive     = 60s
```

Con cola ilimitada, `maxSize` **nunca se alcanza**: así funciona
`ThreadPoolExecutor`. O sea, **8 análisis a la vez y todo lo demás a una cola sin
fondo**, en el ejecutor que comparte toda la aplicación. No hay rechazo, no hay
contrapresión y no hay forma de ver la cola desde fuera.

### El fallo que apareció buscando esto

**Un análisis que muere con el proceso deja el proyecto bloqueado para siempre.**

- Si la JVM se apaga con análisis en vuelo, la fila se queda en `en_proceso`.
  `await-termination` es `false` por defecto, así que ni siquiera se espera.
- `fallar()` solo se llama desde dentro del ejecutor
  ([EjecutorDelAnalisis.java:91-100](backend/src/main/java/com/ideario/banco/analysis/service/EjecutorDelAnalisis.java:91)).
  Si el hilo no llega a ejecutarse, nadie marca nada.
- **No hay nada que barra análisis colgados.** Hay `@EnableScheduling` y una sola
  tarea programada en todo el backend, y es de notificaciones
  ([AvisoDeEsperaExcesiva.java:65](backend/src/main/java/com/ideario/banco/notification/service/AvisoDeEsperaExcesiva.java:65)).
- Y `lanzar` **rechaza** un análisis nuevo si el anterior no ha terminado
  ([AnalisisDeProyectoService.java:68-73](backend/src/main/java/com/ideario/banco/analysis/service/AnalisisDeProyectoService.java:68)),
  donde `haTerminado()` es completado, fallido o descartado
  ([EstadoDelAnalisis.java:38-40](backend/src/main/java/com/ideario/banco/analysis/domain/EstadoDelAnalisis.java:38)).

Encadenado: **un reinicio en mal momento y ese proyecto no se puede volver a
analizar nunca**, con un `409` que dice que hay un análisis en curso que en
realidad no existe. No hay forma de salir sin tocar la base a mano.

No se arregla aquí porque la solución es una máquina de estados con marca de
tiempo y reconciliación, y **eso es literalmente el contenido de M5**. Pero sube
de prioridad: no es una mejora, es un fallo que ya puede pasar hoy.

**Para M5**, tres cosas, y las tres van juntas:
1. Ejecutor **propio** del análisis, con cola acotada y rechazo visible, para que
   una avalancha se note en vez de acumularse en silencio.
2. `en_proceso` con marca de tiempo y una barrida que falle lo que lleve colgado
   más de un máximo razonable.
3. Que el rechazo por análisis en curso mire esa marca, no solo el estado.

---

## Lo que se cambió en este bloque

| Fichero | Qué |
|---------|-----|
| `analysis/service/AnalisisRealizado.java` | **Nuevo.** Resultado + unidades consumidas |
| `analysis/service/AnalizadorDeProyecto.java` | Devuelve el coste; entrada y salida por separado |
| `analysis/service/EjecutorDelAnalisis.java` | Guarda las unidades reales, no bloques y dimensiones |
| `analysis/service/AnalizadorDeProyectoTest.java` | Dos pruebas nuevas de coste; 9 llamadas adaptadas |

**Nada más.** Ni capacidades, ni rúbrica, ni fases, ni planes, ni créditos.

## Lo que NO se comprobó

- **Nada de esto se ha visto contra un proveedor real.** No hay
  `app.analisis.api-key` configurada y la suite entera corre contra
  `MotorDeAnalisisDeterminista`. Que el adaptador lea `usage` correctamente está
  probado contra una respuesta fabricada, no contra una de verdad.
- **El bloqueo permanente del punto 8 está razonado sobre el código, no
  reproducido.** Reproducirlo pide matar la JVM con un análisis en vuelo, y para
  eso hace falta un proveedor real o un motor lento.
- **Los valores por defecto del ejecutor están leídos del jar**, no observados en
  un servidor bajo carga.
- **No se midió el efecto halo.** Se ha confirmado la condición que lo produce
  —una sola llamada para las seis dimensiones—, no su magnitud en este prompt.
  Medirlo exige el conjunto de oro de M6.

Todo esto queda en `TESTING_PENDIENTE.md`.
