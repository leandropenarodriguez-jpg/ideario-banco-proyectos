# Proyectos reales: qué le falta a la plataforma

Análisis de tres proyectos reales entregados el 12-ago-2026, leídos completos:

| Proyecto | BPIN | Págs. | Territorio |
|---|---|---|---|
| Queso Costeño | 2020000100116 | 51 | Magdalena, Córdoba, La Guajira (27 municipios) |
| Ecommerce hortofrutícola | 2020000100768 | 47 | Magdalena (10 municipios) |
| Cambio climático | 2022000100019 | 41 | Magdalena y La Guajira (6 municipios) |

Los tres son **MGA** (Metodología General Ajustada, DNP). No es un formato libre: es
el formulario oficial con el que se presenta cualquier proyecto de inversión pública
en Colombia. Esto es una ventaja y conviene decirlo antes que nada: **la estructura
es fija y conocida**, así que lo que se modele sirve para todos los que vengan, no
solo para estos tres.

Los dos archivos «Cambio climático» entregados son **el mismo fichero** (mismo
MD5 `64c50f0c…`). Se analiza uno.

## 0 · La decisión de fondo: qué NO vamos a copiar

MGA tiene ~25 secciones. La tentación es replicarlas. Sería un error, y es la
primera decisión que hay que tomar conscientemente.

**Ideario no es una herramienta de formulación, es un banco.** No aprueba
presupuestos ni evalúa rentabilidad ex-ante: cataloga, publica, cruza y —en fase 2—
analiza. Por eso el criterio para admitir un campo es uno solo:

> **¿La plataforma va a buscar, filtrar, mapear, agregar o analizar ese dato?**
> Si no, se queda dentro del archivo adjunto.

Con ese filtro, lo que **no** entra como dato estructurado:

- Flujo económico por periodo, VPN, TIR, RCB, CAE, costo por beneficiario.
- Depreciación de activos, valor de salvamento, Razón Precio Cuenta (RPC).
- Oferta / demanda / déficit por año del estudio de necesidades.
- Costos desglosados por insumo y periodo (mano de obra, maquinaria, transporte…).

Son evaluación financiera para decidir si el Estado pone el dinero. Mantener ese
modelo vivo en nuestra base significa mantenerlo *actualizado*, y nadie lo va a
hacer. **Se quedan en el PDF.** La IA los leerá de ahí cuando llegue su fase.

Única excepción: **tres cifras de titular** (costo total, VPN, TIR) como campos de
solo lectura. Son las que la gente pregunta primero y no obligan a modelar nada.

---

## 1 · Los tres huecos estructurales

No son campos que falten. Es que **el modelo actual dice algo falso** sobre lo que
es un proyecto. Estos tres van antes que cualquier otra cosa.

### 1.1 Un proyecto NO está en un municipio

```sql
-- projects, hoy
municipality_id BIGINT   -- uno. singular.
```

Queso Costeño se ejecuta en **27 municipios de 3 departamentos**. Ecommerce, en 10.
Cambio climático, en 6 de 2 departamentos. **Ninguno de los tres proyectos reales
cabe en el modelo actual.**

Consecuencias medibles hoy. Las tres consultas territoriales del backend agregan
sobre esa columna única, así que las tres arrastran el error:

| Dónde | Qué pasa |
|---|---|
| `MapaTerritorialRepository` | El mapa pinta **un** punto donde hay veintisiete, y el conteo de «municipios con datos» sale bajo |
| `ConsultaTerritorialSql` | El **filtro de Zona** deja fuera un proyecto que sí ocurre en el municipio elegido |
| `IndicadoresOdsRepository` | Los indicadores de ODS por municipio atribuyen el proyecto entero a uno solo |

Además, MGA distingue dos localizaciones que no son la misma:

| | Qué es | Ejemplo (Queso Costeño) |
|---|---|---|
| **Población afectada** | Dónde está el problema | 3.644.748 personas, Caribe |
| **Población objetivo** | A quién interviene el proyecto | 41.440 personas |

Y baja un nivel más de lo que tenemos: **centro poblado** y **resguardo**. El
resguardo no es decorativo aquí — Manaure, Uribia y Maicao son territorio wayúu, y
un banco de proyectos del Caribe que no puede decir «este proyecto toca resguardo»
pierde justo la información que lo haría útil para una convocatoria étnica.

> **Propuesta:** tabla `project_locations` (proyecto, municipio, centro poblado,
> resguardo, y si es zona de población afectada u objetivo). `municipality_id` se
> mantiene como *municipio principal* para no romper nada existente y se deriva de
> la nueva tabla.

### 1.2 Un proyecto NO sale de una sola entidad

Hoy: `group_id` → un grupo → una asignatura → una facultad → **una universidad**.

Queso Costeño lo ejecutan **tres universidades a la vez** (Magdalena, Córdoba, La
Guajira) y lo financian **ocho gobernaciones**. Ecommerce es Unimagdalena **+ Cámara
de Comercio de Santa Marta** — que no es una universidad y no cabe en la taxonomía
académica de ninguna manera.

Con el modelo actual ese proyecto aparece colgando de una sola entidad y las otras
desaparecen. El filtro «Entidad» que acabo de construir mentiría.

> **Propuesta:** `project_entities` (proyecto, entidad, rol: ejecutora / coejecutora /
> financiadora / beneficiaria). El `group_id` sigue siendo el ancla académica de
> quien lo sube; las demás entidades son participación, no propiedad.

### 1.3 No existe el dinero

$4.131.804.023,67 en Queso Costeño, con 11 fuentes de financiación. **Cero campos**
en la plataforma.

Para un banco de proyectos del Caribe cuyos proyectos vienen del Sistema General de
Regalías, el monto es probablemente el **primer criterio de filtro** que va a pedir
cualquiera, y desde luego el primero que va a querer Leandro en un tablero.

> **Propuesta mínima:** `total_cost NUMERIC(18,2)`, `currency`, `funding_source`
> (enum: regalías / propios / nación / cooperación / mixto), `execution_months`.
> Cuatro campos. El desglose por fuente y periodo, en el PDF.

---

## 2 · Campos que faltan y son baratos

Ordenados por valor / coste. Todos son columnas o tablas pequeñas.

| # | Campo MGA | Hoy | Por qué importa |
|---|---|---|---|
| 1 | **Código BPIN** | no existe | Es el identificador **oficial** del proyecto en Colombia. `PRY-2026-0024` es nuestro; el BPIN es el del país, y es la llave para cruzar con cualquier sistema del Estado. Los tres lo traen. |
| 2 | **Sector** | no existe | «Ciencia, tecnología e innovación». Taxonomía nacional, **ortogonal** a nuestras `categories`. No es lo mismo y no debe mezclarse. |
| 3 | **Formulador** | no existe | Quien redactó el proyecto. **No es quien lo sube a la plataforma.** En dos de los tres es Jean Rogelio Linero Cueto. |
| 4 | **Entidad ejecutora / proponente** | no existe | Ver §1.2. |
| 5 | **Población objetivo** (tipo + número + fuente) | no existe | Un entero que la plataforma puede sumar, mapear y comparar. De los campos nuevos, el de mayor rendimiento analítico por unidad de esfuerzo. |
| 6 | **Duración en meses** | solo `year` | 36 meses en Queso Costeño. `year` no dice cuánto dura. |
| 7 | **Indicadores** (nombre, unidad, meta, fórmula, fuente de verificación, acumulativo, principal) | no existe | **Sin esto no hay tablero posible.** Es literalmente el dato que un dashboard tipo Power BI grafica. Hoy no tenemos ninguno. |
| 8 | **Causas y efectos** (directas e indirectas) | un `problem_statement` de texto libre | El árbol de problemas. Estructurado se puede agrupar («cuántos proyectos atacan baja competitividad»); como párrafo, no. |
| 9 | **Objetivos específicos ↔ causa** | array de textos suelto | MGA ata cada objetivo a la causa que resuelve. Es la trazabilidad del proyecto. |
| 10 | **Participantes** (actor, entidad, posición, intereses, contribución) | no existe | «Cooperante / Beneficiario / Oponente». Es el mapa de actores. |
| 11 | **Riesgos** (nivel, tipo, probabilidad, impacto, mitigación) | no existe | Tabla cerrada y tabulable: probabilidad 1-5, impacto 1-5. |
| 12 | **Productos y actividades** (cadena de valor) | no existe | La descomposición del trabajo. Media entre proyecto e indicadores. |
| 13 | **Contribución a planes** (PND, departamental, municipal) | no existe | Los tres lo traen. Permite responder «qué proyectos aportan al plan de X». |

**Ya lo tenemos y coincide:** título, resumen, planteamiento del problema,
justificación, objetivo general, objetivos específicos, metodología, impacto,
palabras clave, año, categoría, tipo, autores y ODS. La ficha actual no se queda
corta en la parte narrativa — se queda corta en lo **cuantificable y cruzable**,
que es justo lo que un banco necesita para filtrar y para el tablero.

---

## 3 · Adjuntos: lo que hay que corregir antes de subir proyectos reales

### 3.1 La lista blanca no admite lo que estos proyectos traen

`DetectorDeTipoReal` acepta hoy: **PDF, DOC, DOCX, JPG, PNG**. Nada más.

Excel queda fuera, y el encargo dice explícitamente que debe entrar.

**Además hay un fallo real, no solo una carencia:** un `.xls` (Excel 97-2003) es un
contenedor OLE2, exactamente igual que un `.doc`. El detector lo acepta y lo
**etiqueta como `application/msword`**. Se guardaría una hoja de cálculo diciendo que
es un documento de Word.

```java
// DetectorDeTipoReal.java:49-51 — un .xls entra por aquí
if (empiezaCon(contenido, FIRMA_OLE2)) {
    return Optional.of("application/msword");
}
```

No es un descuido que vaya a saltar solo: `DetectorDeTipoRealTest:24-27` **fija esa
conducta con una prueba**, así que seguirá ahí hasta que alguien la cambie a
propósito.

Lo mismo con OOXML: `.xlsx` y `.pptx` son ZIP como el `.docx`, y la comprobación
actual solo busca la carpeta `word/`, así que hoy se rechazan.

> **Hay que:** distinguir OLE2 por su directorio interno (`Workbook` → Excel,
> `WordDocument` → Word, `PowerPoint Document` → PPT) y OOXML por su carpeta
> (`xl/`, `ppt/`, `word/`). Es el mismo mecanismo que ya funciona, extendido.

### 3.2 El límite de 20 MB se queda corto

```sql
CONSTRAINT ck_attachments_size CHECK (size > 0 AND size <= 20971520)
```

Un MGA con sus anexos (planos, hojas de cálculo, evidencia fotográfica) pasa de 20 MB
sin esfuerzo. Hay que subirlo y decidir el techo real.

### 3.3 Sobre comprimir el proyecto: tres objeciones

La idea de empaquetar los archivos de un proyecto es correcta. Los detalles, no:

**a) RAR no se puede generar.** El formato es propietario: descomprimir es libre,
**comprimir no**, y no existe librería en Java que cree un RAR. **ZIP hace exactamente
lo mismo**, es nativo (`java.util.zip`) y el código ya lo usa para inspeccionar los
DOCX. Mismo resultado, sin bloqueo legal ni técnico.

**b) No guardarlo en la base de datos.** Ya hay **MinIO** corriendo y es donde viven
los adjuntos. Un blob de 200 MB en Postgres destroza copias de seguridad y memoria.

**c) — la importante — el comprimido no puede sustituir a los archivos sueltos.**
Si solo se guarda el paquete se pierden tres cosas que ya funcionan o están a punto:

- la **visibilidad por archivo** (público/privado) que se acaba de construir;
- la **extracción de texto por archivo** para la IA (`attachment_extracted_text` ya
  existe);
- **ver un PDF** sin bajarse el proyecto entero.

> **Propuesta:** los archivos se guardan sueltos, como ahora. El ZIP es una
> **comodidad derivada** («descargar todo»), generada al vuelo. Se cumple el objetivo
> —el proyecto va empaquetado y sin mezclarse— sin perder nada. Y la IA lee los
> archivos sueltos, que es más fácil que abrir un comprimido.

---

## 4 · «Categorías» → qué debería ser esa sección

### El estado real

`/admin/categorias` apunta hoy a `SeccionPendiente`: **está vacía**. No hay nada
construido que renombrar ni que romper. La decisión es libre.

### El criterio (esto es lo que hay que fijar, no la lista)

La pregunta era cómo evitar que sea redundante con Proyectos. La respuesta no es
«otro tablero con más filtros». Es una distinción de **alcance**:

> **En Proyectos se actúa sobre _un_ proyecto.
> En esta sección se actúa sobre _el conjunto_ y sobre _las reglas_.**

Todo lo que tenga un proyecto dueño, va en Proyectos. Lo que no tenga dueño —o cuyo
dueño sea el banco entero— va aquí. Con ese criterio se decide solo cualquier caso
futuro, que era el problema de fondo.

### Qué gana su sitio con ese criterio

**1. El vocabulario del catálogo.** Categorías, tipos de proyecto, sectores. No
pertenecen a ningún proyecto: son las reglas con las que se clasifican todos. Es lo
que «Categorías» iba a ser, así que no se tira, se absorbe.

**2. Salud del banco — el que de verdad justifica la sección.** Lo que está mal en el
conjunto y **es imposible de ver proyecto a proyecto**:

- proyectos sin ubicación, sin categoría, sin ODS o sin ningún adjunto;
- parados en revisión más de N días;
- títulos duplicados o casi idénticos;
- entidades y grupos sin un solo proyecto.

Desde la ficha de un proyecto esto no se ve. Habría que abrir cuatrocientos. **Esta
es la respuesta a «qué amerita estar ahí».** No es un informe bonito: es una lista de
trabajo pendiente sobre la que se pulsa y se corrige.

**3. El tablero general.** Distinto del de un proyecto, no el mismo con filtro. El de
un proyecto responde *cómo va este*; el general responde *cómo va el banco*:
cobertura por municipio y por entidad, distribución por ODS y por sector, tiempo
medio hasta aprobación, evolución por periodo.

**4. La definición de los indicadores** que ese tablero mide, cuando existan (§2.7).
Decidir cuáles agregan y cómo es una regla del banco, no de un proyecto.

### Qué NO debe estar

- **Otra lista de proyectos con filtros.** Es Proyectos otra vez. Para llegar a un
  proyecto, se va a Proyectos.
- **Editar la ficha de un proyecto.** Se edita donde vive.

Sobre el acceso doble al tablero de un proyecto (desde Proyectos y desde aquí): no es
redundante mientras sea **el mismo destino** al que se llega por dos caminos. Sería
redundante si fueran dos pantallas distintas que hacen lo mismo, que es lo que hay que
evitar.

### El nombre

**«Control» tiene un problema concreto:** en la misma lista, tres renglones más
arriba, ya hay **«Panel de control»** (`shell.ts:66`). Dos entradas llamadas «Panel de
control» y «Control» juntas es la peor opción posible: nadie sabría cuál es cuál.

**Recomendación: «Banco».** Es la única palabra que nombra *el conjunto* frente a
*uno* —que es exactamente la distinción que justifica que la sección exista—, es el
nombre del propio producto y no choca con nada.

Si «Banco» resulta ambiguo en la barra lateral, la alternativa sin colisión es
**«Supervisión»**. Se descarta «Administración» porque ya es el título de un grupo del
menú.

---

## 5 · Orden propuesto

1. **Multi-localización** (§1.1) — bloquea el mapa, el filtro de Zona y toda
   estadística territorial. Ninguno de los tres proyectos reales entra sin esto.
2. **Adjuntos: tipos y tamaño** (§3.1, §3.2) — bloquea subir los archivos, y arregla
   de paso el fallo del `.xls`.
3. **Campos baratos de alto valor** (§2, filas 1-6) — BPIN, sector, formulador,
   entidad, población objetivo, duración.
4. **Multi-entidad** (§1.2) y **presupuesto** (§1.3).
5. **Indicadores** (§2.7) — habilita el tablero.
6. El resto de §2, según haga falta.

La sección «Banco» (§4) puede ir en paralelo: su parte de vocabulario no depende de
nada y su parte de salud del banco mejora sola según entren los campos.
