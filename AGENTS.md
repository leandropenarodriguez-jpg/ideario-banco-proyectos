# Ideario — Backend (Fase 1 / MVP)

Reglas permanentes del repositorio. Aplican a **todo** cambio, en toda tarea,
sin excepción y sin necesidad de repetirlas en cada prompt.

---

## 0. El estándar es uno solo, y se audita

No hay dos niveles de exigencia en este repositorio. No existe «esto es
pequeño», «esto es interno» ni «esto ya se arreglará en el rediseño». Todo lo
que se entregue —backend, frontend, migración, prueba, documento o prompt para
otro agente— sale al mismo nivel:

- **Backend: senior, con las mejores prácticas de la industria.** SOLID
  explícito —una responsabilidad por unidad, extensión sin tocar lo que ya
  funciona, dependencias hacia abstracciones—, entidades con invariantes en vez
  de sacos de campos, configuración que falla al arrancar si está incompleta, y
  **ciberseguridad como requisito de primer orden** (§4): cerrado por defecto,
  IDOR que responde 404, validación en el servidor y nunca en la interfaz,
  autorización por rol declarada, y nada de confiar en un dato porque venga del
  cliente. La seguridad no es un repaso al final: es cómo se escribe la primera
  línea.
- **Frontend: senior largo, no «suficiente».** Las dos skills siempre (§11) y
  **todas** las leyes del diseño de interfaz (`DISENO.md` §0).
- **Escalable a diez años, no a la demo.** El listón es que el sistema no falle
  con muchos usuarios y muchos proyectos encima. Se elige la solución que la
  industria ya tiene resuelta, no la que se nos ocurra primero: ante cualquier
  decisión con precedente —cómo se guarda una coordenada, cómo se captura una
  ubicación, qué tipo de dato usar— **se investiga en la web cómo lo hacen los
  sistemas profesionales antes de escribir la primera línea** (§10) y se escribe
  de dónde salió.
- **Vale para todo el mundo.** Jesús, Ana Karina, Codex y cualquier otro agente
  o modelo. Los prompts que se escriban para otro chat **llevan este estándar
  dentro**; no se da por sabido ni se deja implícito, porque quien lo reciba
  puede no haber leído esta conversación.

### Y no se asegura: se audita

«Está hecho a nivel senior», «cumple SOLID», «es seguro» **no son entregas**:
son afirmaciones. La entrega es el comando corrido y su salida leída, el archivo
abierto y comprobado, el número real de pruebas, la pantalla mirada en el
navegador.

- **El reporte de un agente no es evidencia de nada.** Se abre el código y se
  verifica contra los documentos fuente y el esquema real, no contra el resumen.
- **Compilar no es haber probado.** El punto de color de las insignias de estado
  estuvo roto semanas sin que fallara una sola prueba.
- **Quien entrega dice también lo que no comprobó**, y por qué. Un hueco
  declarado se puede cerrar; uno maquillado se descubre en producción.
- **Autoauditarse con la misma dureza.** Encontrarse un fallo propio y decirlo
  en voz alta vale más que una entrega sin objeciones.

---

## 1. Qué es este sistema

Plataforma web de banco, repositorio y gestión de proyectos académicos.
Autores (estudiantes y profesores) registran proyectos mediante una ficha
estructurada y documentos adjuntos; un administrador los valida, observa,
aprueba, rechaza o devuelve; los aprobados se publican en un repositorio
público consultable.

Documentos fuente de verdad, en `C:\Users\jesus\OneDrive\Desktop\Ideario-Documentacion\`:

| Archivo | Contiene |
|---|---|
| `SDD_Arquitectura_y_Casos_de_Uso.docx` | UC-01…06, arquitectura, vista de módulos y capas, modelo de datos, ADR |
| `Planeacion y Cotizacion Banco de Proyectos (2).docx` | RF-001…030, RN-001…011, requisitos no funcionales, ficha A–F, alcance del MVP |
| `Contexto Maestro - Plataforma Banco y Repositorio de Proyectos.pdf` | Visión general y contexto del producto |
| `modelo_entidad_relacion_banco_proyectos.html` | Modelo entidad-relación (17 tablas, PK/FK/UK) |

Consúltalos siempre que tengas una duda de alcance, de esquema o de regla de
negocio. No trabajes de memoria.

**Ante cualquier contradicción entre un prompt y estos documentos, mandan los
documentos.** Si un prompt pide algo que los documentos excluyen, no lo
implementes: dilo y detente.

---

## 2. Stack — no sustituir sin autorización explícita

| Componente | Tecnología |
|---|---|
| Lenguaje | Java 21 |
| Framework | Spring Boot 3.5.x |
| Seguridad | Spring Security + JWT |
| Persistencia | Spring Data JPA (Hibernate) |
| Migraciones | Flyway (SQL versionado, nunca `ddl-auto` distinto de `validate`) |
| Base de datos | PostgreSQL 16 |
| Objetos | API S3 — AWS SDK for Java v2 (`software.amazon.awssdk:s3`), apuntando a MinIO en local |
| Build | Maven |
| Pruebas | JUnit 5 + Testcontainers + MockMvc |
| Infra local | Docker Compose |

No introducir Lombok, MapStruct, ModelMapper ni ninguna dependencia nueva sin
justificarla primero. Java 21 tiene `record`; úsalo para DTOs.

---

## 3. Arquitectura

**Monolito modular, organizado por funcionalidad (package-by-feature).**
Cada módulo agrupa sus propias capas. Nunca organizar por capa técnica global
(`/controllers`, `/services`, `/entities` en la raíz) — eso está prohibido.

```
com.ideario.banco
├── modulo/                    # p. ej. auth, user, project, attachment…
│   ├── api/                   # @RestController + DTOs de request/response
│   ├── domain/                # entidades JPA, enums, invariantes del dominio
│   ├── repository/            # interfaces Spring Data
│   └── service/               # lógica de negocio (interfaz + impl si aporta)
└── shared/                    # transversal: seguridad, errores, auditoría, config
```

Módulos previstos (SDD §5.2): `auth`, `user`, `project`, `catalog`
(categories + project_types), `review`, `notification`, `geo`, `attachment`,
`dashboard`, `publicrepo`, `export`. El módulo `analysis` (IA) es **Fase 2**:
no implementarlo, solo dejar el modelo de datos que lo habilita.

### Reglas de capas — se verifican en revisión

- Un controlador **nunca** toca un repositorio. Solo servicios.
- Un controlador **nunca** recibe ni devuelve una entidad JPA. Solo DTOs.
- Una entidad JPA **nunca** sale del módulo que la posee. Cruce entre módulos
  = por servicio o por DTO, jamás importando la entidad ajena.
- La lógica de negocio vive en el servicio. Un servicio que solo delega al
  repositorio sin decidir nada es un servicio de más: elimínalo.
- Sin dependencias circulares entre módulos.

---

## 4. Seguridad — requisito de primer orden (RNF §6.1)

Este sistema se entrega a un cliente y maneja datos personales de estudiantes
y profesores bajo la Ley 1581 de 2012 (Colombia). La seguridad no es una capa
posterior.

Obligatorio, sin excepción:

- **Contraseñas** con BCrypt (fuerza ≥ 12). Nunca en logs, nunca en DTOs de
  respuesta, nunca en `toString()`.
- **JWT** firmado con HS256 o superior, secreto ≥ 256 bits desde variable de
  entorno. Nunca un secreto por defecto embebido en el código o el YAML.
  Access token corto (15 min) + refresh token. `sub`, `iat`, `exp`, `jti`.
- **Autorización por rol** en cada endpoint (`@PreAuthorize`). Denegar por
  defecto: ninguna ruta queda abierta por olvido. Lista blanca explícita de
  rutas públicas.
- **Autorización por propiedad (RN-003)**: que el usuario tenga rol AUTOR no
  basta — hay que verificar que el proyecto le pertenece. Es la vulnerabilidad
  más probable de este sistema (IDOR). Toda operación sobre un recurso ajeno
  responde **404**, no 403 (no filtrar existencia).
- **Validación en backend siempre**, aunque el frontend ya valide. Bean
  Validation en los DTOs + reglas de negocio en el servicio.
- **Archivos**: validar tipo real por *magic bytes*, no por extensión ni por
  `Content-Type` del cliente. Lista blanca: PDF, DOC, DOCX, JPG, JPEG, PNG.
  Máx. 20 MB. Nombre interno aleatorio (UUID), nunca el nombre del usuario.
  Nunca servir con `Content-Disposition: inline` un archivo subido; siempre
  `attachment`. Sanear el nombre original antes de devolverlo.
- **SQL**: solo consultas parametrizadas / Spring Data. Prohibida la
  concatenación de strings en JPQL o SQL nativo.
- **Paginación obligatoria** en todo listado, con tamaño máximo acotado
  (`size` > 100 se rebaja a 100). Sin esto hay DoS por memoria.
- **Errores**: nunca devolver stack traces, nombres de clase, ni SQL al
  cliente. Un `@RestControllerAdvice` traduce toda excepción a un cuerpo de
  error uniforme. Los logs no registran contraseñas, tokens ni documentos.
- **Credenciales** solo por variable de entorno. Ningún secreto real
  versionado; `.env.example` con valores de mentira.
- **CORS** restringido al origen del frontend por perfil. Nunca `*` con
  credenciales.
- **Rate limiting** en `/auth/login` y `/auth/register` (mínimo por IP).
- **Enumeración de usuarios**: login y recuperación responden igual exista o
  no el correo. El registro sí puede informar que el correo está tomado
  (RF-003 lo exige), pero con rate limit.

### Donde hay dinero, el listón sube — y hay un protocolo

Todo lo que **habilite funciones a cambio de dinero** —pasarela, créditos,
suscripciones, catálogo de habilitación— se hace con el procedimiento escrito en
**`MONETIZACION_Y_MOTORES.md` §5**, entero y sin resumir: investigar primero
como atacante todos los métodos que existan, varias veces hasta reunir muchos;
después parchearlos uno a uno como defensor; **cinco, seis, diez pasadas** con
los agentes que hagan falta; y prueba final con **dinero real**, donde la función
no se habilita hasta que la transacción está confirmada.

**Ese protocolo solo se puede endurecer.** Si al llegar se ve algo más que
añadir, se añade; lo que no se hace es rebajarlo ni darlo por sabido.

Y la regla que lo sostiene: **quien concede es el servidor, en cada petición**.
Un botón oculto no es una barrera. Si el endpoint no comprueba el derecho, la
función está abierta por mucho que la interfaz diga lo contrario.

---

## 5. Reglas de negocio — son invariantes, no sugerencias

| Código | Regla |
|---|---|
| RN-001 | Correo único. Un usuario desactivado no puede iniciar sesión. |
| RN-002 | El rol administrador **no** se puede seleccionar en el registro público. |
| RN-003 | Un usuario solo modifica sus propios proyectos. |
| RN-004 | Un proyecto enviado no se edita, salvo que esté devuelto. |
| RN-005 | Solo el administrador aprueba/rechaza/devuelve. Solo un aprobado se publica. |
| RN-006 | Un proyecto es público solo con autorización expresa; los archivos privados exigen autenticación. |
| RN-007 | Nunca borrado físico por defecto — eliminación lógica. |
| RN-008 | Todo cambio de estado y toda observación conservan autor y fecha. |
| RN-009 | Los documentos cumplen tamaño y formato permitidos. |
| RN-010 | Los datos personales publicados se limitan a los autorizados. |

### Máquina de estados del proyecto

Es la pieza central del dominio. Implementarla como una transición explícita
y validada en el servicio (no con `if` dispersos por los controladores).
Cualquier transición no listada se rechaza con error de negocio:

```
borrador     → enviado                      (autor)
enviado      → en_revision                  (admin)
enviado      → devuelto | aprobado | rechazado   (admin)
en_revision  → devuelto | aprobado | rechazado   (admin)
devuelto     → enviado                      (autor, reenvío)
aprobado     → publicado                    (admin, exige consentimiento aceptado)
publicado    → aprobado                     (admin, retirar publicación)
cualquiera   → archivado                    (admin, eliminación lógica)
```

Toda transición escribe una fila en `project_status_history` con
`changed_by` y fecha, dentro de la misma transacción.

---

## 6. Modelo de datos

17 tablas, definidas en el ER del SDD §6. Nombres de tablas y columnas en
**inglés** y `snake_case`; clases Java en inglés; mensajes al usuario en
**español** (RF-030).

- Identidad: `users`, `roles`, `user_roles`, `profiles`
- Catálogos: `categories`, `project_types`
- Geografía: `departments`, `municipalities` (con `latitude`, `longitude`)
- Núcleo: `projects`, `project_authors`
- Ciclo de vida: `project_status_history`, `project_observations`,
  `project_reviews`, `project_analyses`
- Archivos y avisos: `attachments`, `publication_consents`, `notifications`

Decisiones obligatorias (SDD §6.3):

- Eliminación lógica siempre (`active` / estado `archivado`).
- `created_at` / `updated_at` en toda tabla, vía `@EntityListeners(AuditingEntityListener.class)`.
- `project_analyses.result_json` es `JSONB`.
- Índices en: todas las FK, `projects(status)`, `projects(municipality_id)`,
  `projects(category_id)`, `users(email)`.
- Toda migración es un archivo Flyway nuevo. **Jamás** editar una migración ya
  aplicada.

---

## 7. API REST

- Base `/api/v1`. Recursos en plural, kebab-case.
- Verbos correctos y códigos correctos: 200, 201 + `Location`, 204, 400, 401,
  403, 404, 409 (conflicto de estado), 422 (validación de negocio).
- Cuerpo de error uniforme en todo el sistema:
  `{ "timestamp", "status", "error", "message", "path", "errors": [...] }`
  con `message` en español y comprensible (RF-030).
- Listados: `?page=&size=&sort=` devolviendo `Page`, nunca una lista cruda.
- Fechas en ISO-8601 UTC.
- OpenAPI (springdoc) habilitado; cada endpoint documentado con su rol.

---

## 8. Calidad de código

Nivel senior. El código se entrega a un cliente y lo mantendrá otro equipo.

- **SOLID**, en particular: una clase una responsabilidad; depender de
  abstracciones en las fronteras (almacenamiento, correo).
- **Comentarios: solo los estrictamente necesarios.** Un comentario que
  repite lo que el código ya dice es ruido y debe borrarse. Se comenta el
  *porqué* de una decisión no obvia, una regla de negocio con su código
  (`// RN-004: …`) o una advertencia. Prohibidos los comentarios de relleno
  tipo `// getter de nombre` o `// constructor`. Javadoc solo en servicios
  públicos con contrato no evidente.
- Sin código muerto, sin `TODO` sin dueño, sin `System.out.println`, sin
  `printStackTrace`. Logging con SLF4J y nivel adecuado.
- Nombres explícitos en inglés para el código; nada de `data`, `info`, `mgr`,
  `util1`, `process()`.
- Transacciones: `@Transactional` en el servicio, nunca en el controlador ni
  en el repositorio. `readOnly = true` en las lecturas.
- Sin consultas N+1: usar `@EntityGraph` o `join fetch` donde corresponda.
- Excepciones de dominio propias, no `RuntimeException` genérica.
- Inyección por constructor, campos `final`. Nunca `@Autowired` en campo.

### Una sola fuente de verdad por dato

Cuando dos sitios responden a la misma pregunta por caminos distintos, un día
divergen, y el fallo aparece en pantalla mucho después de haberse escrito.

- Un dato se lee **de un solo sitio**. Si una pantalla nueva necesita algo que
  la frontera existente no expone, **se amplía esa frontera**; no se abre una
  consulta paralela ni se copia la regla en el navegador.
- Marcado o lógica repetidos en dos pantallas se extraen a un componente
  compartido en cuanto se detecta la segunda copia, no «cuando haya tiempo».
- Ya ocurrió: la ubicación de un proyecto se leía de `projects.municipality_id`
  en la lista y de `project_locations` en el mapa. La misma pantalla afirmaba
  dos cosas distintas. La ubicación se lee de `project_locations` —a través de
  `territorial_project_location_read`— y `municipality_id` es solo el municipio
  principal de la ficha.

### Pruebas

- Prueba unitaria para toda regla de negocio no trivial (máquina de estados,
  propiedad de recursos, validación de archivos).
- Prueba de integración con **Testcontainers** (Postgres real, no H2 — H2 no
  reproduce el comportamiento de Postgres y da falsos verdes).
- Prueba de seguridad por endpoint sensible: anónimo → 401, rol equivocado →
  403, dueño equivocado → 404.
- El build debe pasar en verde. Nunca entregar con pruebas rojas o ignoradas.

---

## 9. Fuera de alcance del MVP — no implementar

Detección de plagio, marketplace, agenda, app móvil, constructor dinámico de
formularios, firma digital, reportes avanzados/BI, notificaciones multicanal,
versionamiento avanzado, módulo de tesis y convocatorias.

Si una tarea parece requerir algo de esta lista, deténte y pregunta.

> **Cambio del 15-ago-2026.** **IA/análisis automático y pagos salen de esta
> lista**: dejan de estar fuera de alcance y pasan a ser una fase entera con su
> propio documento, **`MONETIZACION_Y_MOTORES.md`**. Ahí están el catálogo de
> planes, los créditos por proyecto, los motores de IA, la cola de prioridad de
> validación, la asignación exclusiva de revisiones y el protocolo de blindaje
> de la pasarela. **Léelo antes de tocar cualquiera de esas piezas.**

---

## 10. Cómo trabajar

### Antes de empezar cualquier tarea, y sin excepción

1. `git pull origin main` — se trabaja en paralelo sobre el mismo repositorio.
2. **Lee `ESTADO_DEL_PROYECTO.md`.** Es la fuente de verdad de qué está hecho,
   qué falta y qué deuda quedó abierta. Puede haber cambiado desde tu última
   sesión, y lo que ahí diga manda sobre lo que recuerdes.
3. Lee `AGENTS.md` (este archivo) y, si vas a tocar interfaz, `DISENO.md`.

### Al cerrar cualquier bloque de trabajo

**Actualiza `ESTADO_DEL_PROYECTO.md` antes del commit.** No es opcional ni es
un extra: sin eso, quien retome el proyecto —otra persona, otro chat, tú mismo
en una semana— trabaja a ciegas o reconstruye lo que ya existía.

Qué se actualiza:

- Lo que pasó a estar hecho, con el número real de pruebas en verde.
- Lo que sigue faltando.
- La **deuda abierta**: lo que quedó a medias, roto o pendiente de decidir. Si
  no hay ninguna, se dice explícitamente.
- Cualquier decisión nueva que no deba volver a discutirse.

Escribe solo lo que **verificaste ejecutando**. Un estado que afirma más de lo
que hay es peor que no tenerlo: hace que el siguiente confíe y se estrelle.


- **Lo que no exista, instálalo.** Si falta el JDK 21, Maven, un cliente de
  Postgres, una imagen de Docker o cualquier herramienta necesaria,
  descárgala e instálala tú mismo. No te detengas a pedir permiso por una
  dependencia de tooling.
- **Lo que no sepas, investígalo en la web antes de escribir código.**
  Verifica la versión estable vigente de cada dependencia (Spring Boot,
  AWS SDK v2, Flyway, Testcontainers, imágenes de Postgres y MinIO) en su
  documentación oficial. No uses versiones de memoria: pueden estar obsoletas
  o tener CVE conocidos. Ante una duda de API o de configuración, consulta la
  documentación oficial, no supongas.
- Antes de escribir, lee el código existente y respeta sus convenciones.
- Cambios pequeños y coherentes. Un commit por unidad lógica, mensaje en
  imperativo y en español.
- Al terminar una tarea, reporta con honestidad: qué quedó hecho, qué no, qué
  pruebas corriste y cuál fue el resultado real. **Si algo falla, dilo con la
  salida del error.** No declares terminado lo que no verificaste.
- No inventes campos, endpoints ni reglas que no estén en los documentos.
  Si falta información, pregunta antes de asumir.

---

## 11. Frontend: las dos skills, siempre

En **todo** desarrollo de interfaz —pantallas nuevas, rediseños, correcciones de
bugs visuales— se invocan **`frontend-design` y `ui-ux-pro-max` a la vez**, y se
toma **la mejor decisión de cada una para este proyecto**. No es «una u otra
según el caso», ni promediarlas: cuando discrepen, se elige de forma explícita y
se escribe por qué.

El listón es **por encima de un frontend designer senior**, no a su altura.

Las decisiones de diseño se escriben como **criterio reutilizable**, nunca como
parche puntual. El sistema se va a rediseñar entero: un criterio sobrevive al
rediseño y se reaplica al aspecto nuevo; un parche atado a los píxeles actuales
hay que volver a discutirlo. Lo ya aprobado no se rehace, se traduce.

El detalle está en `DISENO.md`, sección 0. Aplica a cualquiera que toque el
frontend, en este chat o en otro.
