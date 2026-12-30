# El motor de análisis — investigación y diseño

Documento de investigación previa al código, del **15 de agosto de 2026**. Se
lee junto a `MONETIZACION_Y_MOTORES.md` (los cuatro motores y los planes) y
`ANALISIS_PROYECTOS_REALES_MGA.md` (el dominio real).

> Todo lo que sigue está investigado y con fuente. Donde hay una decisión que le
> toca al cliente, se dice que está abierta en vez de resolverla por él.

---

## 0. El hallazgo que lo cambia todo

**El diferenciador de este motor no es el modelo de lenguaje: es la MGA.**

Los proyectos de Ideario son **MGA — Metodología General Ajustada del DNP**, el
formulario oficial con el que se presenta cualquier proyecto de inversión pública
en Colombia. Y la MGA no es prosa libre: está construida sobre **marco lógico**,
con una **cadena causal cuyas cardinalidades son reglas**:

> El número de **causas directas** determina el número de **objetivos
> específicos**; estos condicionan el número de **productos**, e indirectamente
> el de **actividades** necesarias para entregarlos.

Eso significa que **buena parte de la calidad de un proyecto es verificable sin
IA**: se cuenta, se cruza y se detectan huérfanos. Un objetivo específico sin
producto es un defecto **objetivo**, no una opinión.

**Ninguna IA genérica hace esto.** ChatGPT no sabe que en MGA cada causa directa
debe tener su objetivo, ni que un «objetivo» que empieza por un verbo de acción
operativa es en realidad una actividad mal colocada. Aquí sí, porque el dominio
es fijo y conocido.

**Consecuencia de diseño:** el motor no es «un LLM que opina de proyectos». Es
**una cascada** que empieza barata y determinista, y solo llama al modelo donde
hace falta juicio. Es además lo que la industria recomienda para controlar
alucinaciones: *heurística barata primero, clasificador después, juez LLM solo en
lo dudoso*.

---

## 1. Un motor, muchas capacidades — no varios motores

El cliente preguntó si el motor grande debía subdividirse. **La respuesta es
no dividir el motor, sino dividir lo que hace.**

- **Un orquestador** con una máquina de estados explícita y fases nombradas.
- **Un catálogo de capacidades**, cada una una unidad independiente.
- Añadir una capacidad **no toca el orquestador**: se registra en el catálogo.

Cada capacidad declara:

| Campo | Para qué |
| --- | --- |
| `clave` | **La misma clave que usa el motor de derecho de uso.** Así el plan abre capacidades sin que el motor sepa de dinero |
| `nivel` | 0 determinista · 1 IA básica · 2 IA profunda · 3 solo administración |
| `necesitaModelo` | Si consume tokens o no |
| `coste` | Créditos y techo de tokens |
| `fase` | Dónde entra en el recorrido |
| `dependeDe` | Qué capacidades exige antes |

**Por qué esto y no varios motores:** la investigación de 2026 sobre monolitos
modulares es tajante — más del 90 % de los sistemas se sirven mejor con un
monolito bien modularizado, y *el problema nunca fue el despliegue, siempre
fueron las fronteras*; la peor posición es **poca modularidad y encima
distribuido**. Aquí las fronteras se resuelven en proceso, donde equivocarse es
barato.

Y encaja con el patrón que usan los orquestadores de LLM serios: una **máquina de
estados finita explícita** con fases nombradas y un registro de transiciones que
solo se añade.

**Eso resuelve además el porcentaje real**: el avance es *fases completadas /
fases previstas*, y el relato en vivo es el nombre de la fase. No se inventa nada.

---

## 2. Catálogo de capacidades — aprobado y en construcción

El catálogo quedó cerrado en `Capacidad` y sembrado por la V29. El reparto por
tarifa ya no es una propuesta: `free` abre el nivel 0, `plus` llega al 1,
`premium` al 2 y el nivel 3 se concede por rol administrativo. Los precios
siguen siendo provisionales.

### Nivel 0 · Determinista, sin modelo — gratis e instantáneo

Se puede correr en cada guardado, sin coste.

1. **Completitud de la ficha.** Qué falta para poder enviar.
2. **Integridad de la cadena de valor.** Causas ↔ objetivos ↔ productos ↔
   actividades: huérfanos, cardinalidades que no cuadran, ramas sin cerrar. **Es
   la joya**, y es pura estructura.
3. **Indicadores medibles.** Cada producto: ¿unidad, línea base y meta?
4. **Coherencia territorial.** Municipios declarados contra puntos situados en el
   mapa; incoherencias entre lo escrito y lo señalado.
5. **Posible duplicado en el banco.** Similitud contra lo ya publicado.

### Nivel 1 · IA básica — plan `plus` o créditos bajos

6. **Mapeo de ODS con evidencia citada.** No «este proyecto es ODS 6»: *«ODS 6,
   por este párrafo»*, con el fragmento señalado.
7. **Objetivos mal formulados.** Detectar el error clásico: un «objetivo» que en
   realidad es una actividad, o un producto redactado como resultado.
8. **Claridad del problema central.** Si el problema está enunciado como
   ausencia de solución («falta un centro de acopio») en vez de como problema.
9. **Resumen ejecutivo** generado y fiel.

### Nivel 2 · IA profunda — plan `premium` o créditos altos

10. **Rúbrica multidimensional con puntuación y evidencia** por dimensión.
11. **Verificación de citas.** Cada afirmación del análisis anclada a un
    fragmento real del documento; lo que no se puede anclar se marca como no
    verificado en vez de afirmarse.
12. **Coherencia problema → solución.** ¿La alternativa elegida ataca las causas
    declaradas, o resuelve otra cosa?
13. **Riesgos y supuestos no declarados.**
14. **Comparación con proyectos similares del banco.** Qué hicieron distinto los
    que sí se publicaron. **Esto no lo puede hacer ninguna IA de fuera: requiere
    el banco.**
15. **Reescritura sugerida sección por sección**, aceptable o editable en el
    visor.

### Nivel 3 · Solo administración — siempre desbloqueado

16. **Veredicto con decisión sugerida** y su porqué.
17. **Solapamiento entre proyectos** del banco.
18. **Consistencia entre la ficha y los adjuntos.** Lo declarado contra lo que
    dice el documento.
19. **Lectura agregada del territorio** para priorizar.

**Estado real al 16-ago-2026:** las cinco capacidades del nivel 0 están
implementadas por M4.B. Las otras catorce todavía no existen como capacidad
ejecutable:

| Nivel | Implementadas | Pendientes |
| --- | --- | --- |
| 0 · determinista | `completitud_ficha`, `cadena_de_valor`, `indicadores_medibles`, `coherencia_territorial`, `posible_duplicado` | ninguna |
| 1 · IA básica | ninguna | `analisis_ods`, `objetivos_mal_formulados`, `claridad_del_problema`, `resumen_ejecutivo` |
| 2 · IA profunda | ninguna | `rubrica_puntuada`, `verificacion_de_citas`, `coherencia_problema_solucion`, `riesgos_y_supuestos`, `comparacion_con_el_banco`, `visor_reestructuracion` |
| 3 · administración | ninguna | `veredicto_sugerido`, `solapamiento_entre_proyectos`, `consistencia_ficha_adjuntos`, `lectura_agregada_territorio` |

---

## 3. Cómo se construye cada capacidad de IA — reglas no negociables

La investigación sobre jueces LLM es contundente y **hay que aplicarla o el
análisis no vale lo que se cobra**.

### 3.1 Una llamada por criterio

**Cada dimensión de la rúbrica se evalúa en su propia llamada.** Evaluarlas
juntas produce **efecto halo**: si la primera sale bien, las demás suben. Cuesta
más y es la diferencia entre una nota y una opinión.

### 3.2 Los sesgos conocidos, y qué hacer

| Sesgo | Qué hace | Contramedida |
| --- | --- | --- |
| **Posición** | En comparaciones, la opción A gana 10-15 puntos de más | Comparar en los dos órdenes |
| **Verbosidad** | Lo más largo puntúa más a igual calidad | Rúbrica con criterios explícitos, no impresión general |
| **Autopreferencia** | El modelo prefiere su propio texto | **Nunca la misma familia de modelo generando y juzgando** |
| **Deriva** | La misma entrada puntúa distinto con el tiempo | Conjunto de oro + recalibración programada |

**Consecuencia dura para nosotros:** si el motor reescribe el proyecto
(capacidad 15) **no puede ser el mismo modelo que lo puntúa** (capacidad 10).

### 3.3 La puntuación cruda no se enseña sin calibrar

Las notas de un juez LLM **no son comparables entre versiones ni en el tiempo**
sin calibrarlas contra etiquetas humanas. Hace falta:

- Un **conjunto de oro**: proyectos evaluados por Leandro y el equipo.
- Un **registro de prompts de juez** versionado.
- Un **trabajo de recalibración** y un vigilante de deriva.

Lo caro no es montarlo: es **mantener el conjunto de oro**. Se dice ahora para
que no sorprenda.

### 3.4 Citas: el fallo más común de 2026

El modo de fallo más habitual en producción es una respuesta que parece
fundamentada pero cuyas citas **no sostienen la frase**: el usuario pincha y no
está. La defensa es **atribución a nivel de fragmento** y verificación por
implicación textual, con el juez LLM solo en lo dudoso.

**Ideario ya tiene `VerificadorDeCitas`.** Hay que auditarlo contra este listón,
no darlo por bueno.

### 3.5 RAG o contexto largo

El estándar de 2026 es **híbrido**: recuperar los fragmentos relevantes y razonar
sobre ellos con contexto largo. El contexto largo puro pierde más del 30 % de
acierto cuando lo importante queda en mitad de la ventana —el «perdido en el
medio»—, y sale carísimo por consulta.

**Para Ideario:** un proyecto MGA son 40-50 páginas. Cabe entero. Pero la
capacidad 14 —comparar con el banco— **sí necesita recuperación**, porque el
banco crece sin límite. Así que: **contexto largo para el proyecto, recuperación
para el banco.**

---

## 4. Coste y abuso — el motor no se protege solo

Con el cobro por créditos, **cada llamada al modelo es dinero real**. La
industria enmarca esto en cinco capas, y todas aplican:

1. **Techo por petición.** Máximo de tokens de entrada y de salida en *cada*
   llamada saliente. Sin esto, un adjunto enorme se lleva el presupuesto.
2. **Presupuesto por análisis.** Un análisis no puede gastar más de lo que
   compró.
3. **Tope por cuenta y periodo.**
4. **Enrutado por nivel.** Modelo más barato para el nivel 1, el bueno para el 2.
5. **Cortafuegos.** Ante fallos o gasto disparado, se corta. **Ideario ya tiene
   `Cortafuegos` y `MotorResiliente`**: se extienden a coste, no solo a fallos.

**Y la regla de oro:** el tope se aplica **en la puerta de salida al proveedor**,
no en quien llama. Si se aplica en el llamador, cada sitio nuevo que llame al
motor puede olvidarlo. En la puerta es **imposible saltárselo**.

Cada llamada registra: modelo, tokens de entrada y salida, coste, latencia,
capacidad y cuenta. Sin eso no se puede fijar el precio de un crédito con
fundamento.

---

## 5. Seguridad del derecho de uso — por dónde se rompe

El motor de derecho de uso es **el que decide**, así que es el que hay que
blindar. Los vectores que aplican, del catálogo oficial de riesgos de API:

- **Autorización rota a nivel de objeto (API1).** Pedir el análisis de un
  proyecto ajeno. Respuesta: **404, nunca 403** — ya es la regla del repositorio.
- **Autorización rota a nivel de propiedad (API3).** Mandar en el cuerpo campos
  que no deberían aceptarse: `plan`, `creditos`, `profundidad`, `capacidades`.
  **Un campo que no está en el DTO no llega al dominio aunque el cliente lo
  mande** — ya es una regla escrita del módulo de proyectos, y aquí es crítica.
- **Confiar en el token.** Si el plan viaja dentro del JWT, un token viejo sigue
  abriendo funciones después de cancelar. **El derecho se resuelve contra la base
  en cada petición**, o con caché invalidable, nunca desde el token.
- **Gastar dos veces.** Dos peticiones simultáneas con el mismo saldo. Lo resuelve
  el libro contable de asiento doble con clave de idempotencia única.
- **Reintento que cobra dos veces.** Clave de idempotencia obligatoria con
  restricción única en `(origen, clave)`.
- **Carrera entre comprobar y gastar.** Comprobar el saldo fuera de la
  transacción es el error clásico: dos retiradas pasan la comprobación y ambas
  se ejecutan. La comprobación y el gasto van **en la misma transacción**.

> El protocolo completo de ataque y defensa para la pasarela está en
> `MONETIZACION_Y_MOTORES.md` §5 y **se aplica entero** cuando llegue M10. Lo de
> aquí es lo que hay que tener bien **antes**, con la pasarela todavía simulada.

---

## 6. Escala — millones de usuarios

**El análisis no se hace en la petición HTTP.** Se encola y se responde con un
identificador; el progreso viaja por SSE. Un análisis que tarda minutos dentro de
una petición agota el pool de hilos con veinte usuarios.

Piezas, todas ya validadas por la industria:

- **Trabajo en cola con toma exclusiva**, el mismo patrón del motor de atención.
- **Índice parcial** sobre lo no procesado. Sin `WHERE procesado IS NULL` el
  índice crece para siempre y la consulta se degrada.
- **Lotes de 50-200.** Más grande significa transacciones largas y bloqueos
  retenidos.
- **Idempotencia en el consumidor.** La entrega es *al menos una vez*: hay que
  deduplicar por identificador de evento.
- **Contrapresión.** Un atasco recuperado puede avalanchar el sistema; sondeo,
  concurrencia y reintentos se ajustan **como una sola capacidad**.

---

## 7. Sobre los ODS: lo que dice la investigación y una advertencia

Existe trabajo académico serio en clasificación automática de ODS: **OSDG**
(entrenado con etiquetas de expertos, 15 idiomas), la **API de Aurora**, el mapeo
de **Elsevier** y `text2sdg`.

**Y traen una advertencia que hay que respetar:** la precisión **varía mucho
según el ODS**. Es razonable en ODS 3, 4, 7 y 14, y **notablemente baja en ODS 1,
2, 10 y 12**. Las consultas por palabras clave o son demasiado estrechas —usan el
texto original de la ONU— o demasiado amplias por polisemia, y producen falsos
positivos.

**Qué significa para nosotros, y es una decisión de producto:**

- El motor **propone y justifica con evidencia; no decide**. El autor elige.
- En los ODS de baja precisión, **decir la incertidumbre** en vez de afirmar.
- **No usar solo palabras clave.** La evidencia citada es lo que separa una
  sugerencia útil de un falso positivo elegante.

---

## 8. Lo que hay que auditar de lo que ya existe

El módulo `analysis/` está bien planteado —puerto, adaptador, cortafuegos,
rúbrica, verificador de citas— pero se escribió **antes** de esta investigación.
Antes de extenderlo:

- [ ] `VerificadorDeCitas` contra el listón de atribución por fragmento (§3.4).
- [ ] ¿`EvaluadorDeRubrica` hace **una llamada por dimensión** o las junta? (§3.1)
- [ ] ¿Hay techo de tokens en la **puerta de salida**? (§4)
- [ ] ¿El `Cortafuegos` cubre gasto, o solo fallos?
- [ ] ¿Se registra el coste por llamada?
- [ ] `EstadoDelAnalisis` no tiene fases: hay que añadirlas para el progreso real.

---

## Fuentes

**Dominio MGA** ·
[Manual conceptual MGA (DNP)](https://colaboracion.dnp.gov.co/CDT/MGA/Tutoriales%20de%20funcionamiento/Manual%20conceptual.pdf) ·
[Documento conceptual 2023](https://mgaayuda.dnp.gov.co/Recursos/Documento_conceptual_2023.pdf) ·
[Identificación del problema](https://colaboracion.dnp.gov.co/CDT/MapaInversiones/Documents/IDENTIFICACION%20DEL%20PROBLEMA%20-%20MANUAL%20CONCEPTUAL.pdf)

**Juez LLM, rúbricas y sesgos** ·
[Buenas prácticas 2026](https://futureagi.com/blog/llm-as-judge-best-practices-2026) ·
[Mitigación de sesgos](https://futureagi.com/blog/evaluating-llm-judge-bias-mitigation-2026/) ·
[Rúbricas y validación empírica](https://medium.com/@adnanmasood/rubric-based-evals-llm-as-a-judge-methodologies-and-empirical-validation-in-domain-context-71936b989e80) ·
[Autorubric](https://arxiv.org/html/2603.00077v2)

**Citas y alucinación** ·
[Evaluar citación y atribución](https://futureagi.com/blog/evaluating-llm-citation-attribution-2026/) ·
[Detección a nivel de fragmento](https://arxiv.org/pdf/2607.00895) ·
[Estado del arte 2026](https://zylos.ai/research/2026-01-27-llm-hallucination-detection-mitigation)

**RAG o contexto largo** ·
[Qué dicen los datos de 2026](https://usewire.io/blog/long-context-vs-rag-what-the-data-shows/) ·
[Context rot e híbrido](https://glasp.co/articles/context-rot-rag-long-context-hybrid) ·
[Evaluación y revisitas](https://arxiv.org/pdf/2501.01880)

**Coste y abuso** ·
[Cinco capas de presupuesto](https://aisecuritygateway.ai/blog/llm-token-budget-strategies-for-agents) ·
[Gestión de coste de API](https://tokonomics.ca/blog/complete-guide-llm-api-cost-management)

**Seguridad de API** ·
[API1 Autorización rota a nivel de objeto](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/) ·
[API3 Nivel de propiedad](https://owasp.org/API-Security/editions/2023/en/0xa3-broken-object-property-level-authorization/)

**Escala y trabajos** ·
[Escalar el outbox](https://milanjovanovic.tech/blog/scaling-the-outbox-pattern) ·
[Outbox en producción](https://www.momentslog.com/development/spring-boot-transactional-outbox-in-production-design-the-relay-idempotency-and-cleanup-as-one-system)

**ODS automáticos** ·
[text2sdg](https://journal.r-project.org/articles/RJ-2024-005/) ·
[OSDG 2.0](https://www.researchgate.net/publication/365633374_OSDG_20_a_multilingual_tool_for_classifying_text_data_by_UN_Sustainable_Development_Goals_SDGs) ·
[Aurora SDG API](https://aurora-universities.eu/sdg-research/sdg-api/) ·
[Evaluación de enfoques](https://arxiv.org/pdf/2209.07285) ·
[Elsevier SDG Mapping](https://www.elsevier.com/about/sustainability/sdg-research-mapping-initiative)

**Evaluación de convocatorias** ·
[Software de revisión con IA](https://www.sopact.com/use-case/grant-application-review-software) ·
[Revisión de propuestas](https://vertesiahq.com/solutions/grant-proposal-review-process) ·
[Rúbricas y criterios 2026](https://grants.com/grant-scoring-systems-2026-key-criteria-rubrics-winning-strategies/)

---

## 9. La cadena de valor y la revisión determinista — M4.A/M4.B

Migración `V30__cadena_de_valor_mga.sql`. **Antes de esto, el diferenciador no
se podía construir**: la ficha tenía `problem_statement`, `general_objective` y
`specific_objectives` —una lista de texto suelto— y ninguna tabla de causas,
productos, actividades ni indicadores. Sin causas no hay cardinalidad que
comprobar; sin productos no hay huérfanos que encontrar.

**Lo que aportó la investigación oficial, además de lo que ya sabíamos:**

- La regla, literal de la guía del DNP: «el número de causas directas que
  refleje el problema central determina el número de objetivos específicos del
  proyecto, y estos a su vez condicionan el número de productos e
  indirectamente el número de actividades».
- **Los mínimos**, que son los que M4.B tiene que comprobar: por cada objetivo
  específico **al menos un producto**, y por cada producto **mínimo dos
  actividades**.
- Los **indicadores de gestión cuelgan de las ACTIVIDADES**, no de los
  productos. Los de producto miden el bien entregado; los de gestión miden la
  ejecución. Eso descartó el modelo que teníamos previsto, donde todos colgaban
  del producto.

**El modelo:** seis tablas —causas, efectos, objetivos específicos, productos,
actividades, indicadores—. Tablas y no JSON porque todo esto se **cuenta y se
cruza**, y en JSON eso se paga entero en cada consulta y no se indexa.

**Los objetivos específicos pasaron de lista de texto a filas con identidad.**
Es el cambio que hace posible lo demás: sin identidad no se les puede colgar un
producto. La columna vieja no se borra todavía, para no quedarse sin red.

**Tres invariantes que sostiene la base y no el código:** el par
`(id, project_id)` único permite una clave foránea compuesta que **impide colgar
un elemento de otro proyecto**; el CHECK de profundidad impide que el nivel y el
padre se contradigan; y el CHECK del indicador exige **exactamente un padre**,
del tipo que le corresponde.

**La que la base no puede sostener** —que el padre de una causa indirecta sea
una causa **directa**— vive en el dominio, y hay una prueba que la comprueba.

### M4.B · Cinco capacidades ejecutables — 16-ago-2026

`GET /api/v1/proyectos/{id}/revision` arma una fotografía inmutable y la pasa a
las cinco implementaciones de `CapacidadDeterminista`. `RevisorDeterminista`
descubre esas implementaciones por inyección, recibe desde fuera la lista que
`DerechoDeUso.puede` abrió para el dueño y no conoce tarifas, créditos ni el
motor de análisis. El resultado no se persiste y se acota a cien hallazgos,
informando tanto el total real como si hubo recorte. La composición completa se
ejecuta con aislamiento `REPEATABLE_READ`: la marca de cadena declarada, sus
filas y los candidatos públicos pertenecen a la misma fotografía aunque haya
un guardado concurrente.

- **`completitud_ficha`** transforma directamente los `ValidationError` que
  usa `ProyectoService.enviar`; no mantiene otra lista de obligatorios. Son los
  únicos hallazgos `impide_enviar`, porque ya bloqueaban antes de M4.B.
- **`cadena_de_valor`** cruza objetivos, productos, actividades y causas con
  los mínimos citados arriba. Un proyecto anterior al modelo recibe un solo
  aviso y no una cascada de defectos.
- **`indicadores_medibles`** comprueba presencia, unidad, línea base y meta de
  los indicadores de **PRODUCTO**. Los de gestión siguen siendo hijos de una
  actividad, no sustituyen al indicador del producto y no se evalúan como si
  fueran del mismo tipo.
- **`coherencia_territorial`** informa municipios sin punto, puntos sin
  municipio y el municipio principal ausente. La comprobación punto dentro del
  municipio queda preparada, pero **no se ejecuta todavía**: el mapa solo tiene
  polígonos departamentales y usar un centroide como límite municipal sería
  inventar geometría.
- **`posible_duplicado`** usa la función
  `ideario_palabras_distintas(text)` y el índice GIN de V31 para localizar
  títulos con palabras normalizadas en común, solo entre proyectos `publicado`
  con consentimiento y excluyendo el actual. La consulta calcula Jaccard en
  SQL, descarta porcentajes inferiores al umbral informativo de 25 y puntúa
  **antes** de aplicar el límite de cincuenta candidatos; así el recorte no
  expulsa el título más parecido por orden alfabético. Cada hallazgo muestra el
  porcentaje y el enlace público, nunca un veredicto, y la capacidad devuelve
  como máximo diez coincidencias.

La fotografía se compone por fronteras escalares de `project`, `valuechain` y
`publicrepo`; ninguna capacidad consulta la base. La cadena completa se trae en
un único SQL `UNION ALL`. Sus hallazgos localizan causas, objetivos, productos,
actividades e indicadores mediante los mismos índices que expone el contrato
editable; las ubicaciones existentes se localizan por `municipioId`, que es
único dentro del proyecto y ya viaja en la ficha. La pantalla puede resolver el
elemento sin depender de identificadores de filas que desaparecen al reemplazar
la cadena o las ubicaciones.

**Estado de las 19 capacidades:** 5 implementadas, todas de nivel 0; 14
pendientes, enumeradas en §2. Ninguna de estas cinco llama a un modelo ni pasa
por el orquestador de IA.
