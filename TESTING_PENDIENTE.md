# Testing pendiente

**Aquí va todo lo que queda por probar.** No es un registro de lo hecho: es la
lista que se somete a la fase de testing cuando la plataforma esté avanzada.

> **Regla para cualquier chat.** Al cerrar un bloque, **añade aquí lo que no
> pudiste comprobar** y lo que habrá que someter a los agentes. No lo dejes solo
> en `ESTADO_DEL_PROYECTO.md`: allí se cuenta lo hecho, aquí se acumula lo que
> falta por verificar. Si algo se prueba y pasa, se tacha con la fecha y la
> evidencia, no se borra.

## Cómo será esa fase

Agentes integrados en el código, probando con **muchos proyectos reales** —no
con dos de ejemplo—, buscando fallos y comprobando que los motores entregan **el
nivel premium que justifica el cobro**. Cada agente entrega un **reporte de lo
que hizo el motor**, y con eso se mejora lo que haga falta. Además: pruebas
manuales, muchos flujos y mucha carga simultánea.

---

## Pendiente de comprobar

### Comprobaciones que exigen sesión iniciada

Se acumulan porque el agente no introduce contraseñas.

- [ ] **Copiar la contraseña en el registro, en un navegador normal.** El botón
      nuevo usa `navigator.clipboard`, y esa API se deniega si el documento no
      tiene el foco. En el navegador automatizado `document.hasFocus()` da
      siempre `false`, así que **solo se pudo probar el camino de respaldo**
      —al fallar, revela el campo para copiar a mano; comprobado el 20-ago—.
      Falta el camino bueno: que copie de verdad, que aparezca «Contraseña
      copiada» y que el icono vuelva a su forma a los tres segundos.

- [ ] **`/autor/panel` con cuenta de estudiante y de profesor.** La bandeja de
      borradores sin insignia de estado, con «Paso N de M» y «Guardado hace…».
      Pesa porque el refactor de la barra de filtros tocó una pantalla aprobada.
- [ ] **Reanudar un borrador de punta a punta**: crear, avanzar hasta «Punto en
      el mapa», salir, volver a entrar y comprobar que abre ahí. Es el cruce
      entre el paso guardado y el paso nuevo del mapa, que es donde una fusión
      se rompe sin avisar.
- [ ] **El mapa territorial con sesión de administrador.** Las cifras verificadas
      el 15-ago son del alcance público (9 proyectos); con los 41 visibles el
      patrón debería ser el mismo, pero no está medido.

### Mapa

- [ ] **La banda municipal (zoom ≥ 13) dibujada en pantalla.** La corrección de
      la gota agrupada está probada por pruebas unitarias y medida por API, pero
      no vista pintada.
- [ ] **Las cifras con datos reales**, no sembrados. Hoy 8 de los 40 proyectos
      ubicables están en 4 municipios cada uno, lo que exagera la diferencia
      entre «Ubicables» y «Ubicaciones».
- [ ] **Comportamiento con muchas ubicaciones por proyecto** y con muchos
      proyectos en el mismo punto.

### Motor de análisis — abierto por la auditoría M0 (15-ago-2026)

Detalle y evidencia en `AUDITORIA_MOTOR_ANALISIS.md`.

- [ ] **Una respuesta de un proveedor de verdad.** Toda la suite corre contra
      `MotorDeAnalisisDeterminista`; que el adaptador lea bien el `usage` está
      probado contra una respuesta fabricada por nosotros. Hasta que no haya
      clave configurada, el coste real no está verificado de punta a punta.
- [ ] **Un proveedor que no devuelva `usage`.** Hoy se registra cero en silencio
      (`.asInt(0)`). Con créditos de por medio eso es un análisis gratis por
      accidente. Decidir política en M6 y probarla.
- [ ] **Análisis colgado en `en_proceso` tras matar la JVM.** Razonado sobre el
      código, no reproducido: hay que matar el proceso con un análisis en vuelo
      y comprobar que el proyecto queda bloqueado para siempre —`lanzar` rechaza
      con 409 y nada barre la fila—. Se arregla en M5; la prueba se escribe
      antes.
- [ ] **Avalancha de análisis simultáneos.** El ejecutor es el compartido de la
      aplicación: 8 hilos y cola sin fondo. Comprobar qué pasa con 200 análisis
      a la vez, y que el rechazo se vea en vez de acumularse callando.
- [ ] **Efecto halo entre dimensiones.** Confirmada la condición que lo produce
      (una llamada para las seis), no medida su magnitud. Exige el conjunto de
      oro de M6.
- [ ] **Cita que existe pero no sostiene la afirmación.** El verificador
      comprueba que el puntero resuelva, no que el fragmento respalde. Un
      hallazgo que cite `metodologia` diciendo lo contrario de lo que dice el
      campo pasa entero. Prueba adversaria a escribir en M6.

### Derecho de uso — abierto por M1 (15-ago-2026)

- [ ] **Nada se ha cobrado de verdad.** La pasarela es simulada y guarda su
      estado en memoria; el camino real —firma del webhook, notificaciones
      repetidas y desordenadas, reembolsos— no se ha ejercido nunca. Es M11 y
      su protocolo entero.
- [ ] **Los precios son provisionales.** 29 900 / 79 900 COP y 1 000 COP por
      crédito son marcadores de posición para que el sistema funcione; los fija
      el cliente y hay que cambiarlos antes de cobrar a nadie.
- [ ] **Tres ejecuciones incluidas es una propuesta razonada, no un dato.**
      Habrá que ver con uso real si es el número correcto.
- [ ] **Que un fallo del proveedor devuelva la ejecución está probado llamando
      a la devolución**, no provocando una caída real del proveedor a mitad de
      un análisis. Exige clave configurada.
- [ ] **La suscripción vencida no la marca nadie.** La puerta la ignora
      mirando el reloj, que es lo correcto, pero la fila se queda en «activa»
      para siempre. Falta la barrida que las marque, y va con la de M5.
- [ ] **Nada de esto se ha visto en pantalla**: el frontend de planes y compra
      es M2, de Ana.

### Cadena de valor MGA — abierto por M4.A (15-ago-2026)

- [ ] **La migración de objetivos existentes no se ha ejercido sobre datos
      reales.** Las pruebas corren sobre una base recién truncada, así que la
      sentencia de la V30 se ejecutó sobre cero filas; lo que está probado es
      la sentencia, no la conversión histórica. **Antes de desplegar hay que
      correrla contra una copia de la base real y contar** que salen tantas
      filas como entradas había.
- [ ] **`projects.specific_objectives` sigue existiendo.** No se borra en la
      misma migración que crea su reemplazo, para no quedarse sin red. Queda
      una migración posterior que la retire cuando la nueva forma lleve tiempo
      en uso, y hasta entonces **hay dos verdades** sobre los objetivos.
- [ ] **Nadie puede rellenar la cadena todavía.** El paso del asistente es de
      Ana y va después; hasta que exista, el endpoint solo se puede ejercer con
      peticiones a mano.
- [ ] **No se ha probado con un proyecto MGA real completo.** Los tres
      analizados (Queso Costeño, Ecommerce, Cambio climático) deberían cargarse
      enteros para ver si los topes, las longitudes y el modelo aguantan lo que
      trae un proyecto de verdad.
- [ ] **La numeración MGA (causa 1.1, producto 1.1.1) no se guarda**: se deriva
      de la posición. Si un evaluador necesita ver la numeración original del
      formulario del autor, hay que revisarlo.

### Panel de tarifas y compra simulada — abierto por M2 (17-ago-2026)

Frontend de Ana Karina. Detalle en `ESTADO_DEL_PROYECTO.md`.

- [ ] **Nada de esto se ha visto contra el backend real.** No había backend
      levantado al cerrar el bloque, así que las pantallas se miraron contra un
      servidor de prueba con las formas exactas de los DTO
      (`RespuestasDeDerechos.java`). Hay que repetir el recorrido entero
      —tarifas, mi plan, compra, habilitación— con el backend en marcha y una
      cuenta real.
- [ ] **Los errores del servidor están leídos, no provocados**: el 400 sin
      `Idempotency-Key`, el 404 de proyecto ajeno, el 422 de comprar `free` y el
      409 de un cobro ya confirmado. Comprobar que el mensaje que llega se lee
      bien en pantalla, que para eso pasa por `mensajeDeError`.
- [ ] **La idempotencia está probada en el cliente, no en el cobro.** Lo probado
      es que la clave no cambia entre reintentos. Falta la otra mitad: que dos
      envíos con la misma clave **abonen una sola vez**, contra el servidor.
- [ ] **No hay captura de pantalla de ninguna de las tres.** La comprobación
      visual fue por DOM y estilos calculados; falta mirarlas con los ojos, y en
      particular la comparativa a 375 px y el diálogo de compra en móvil.
- [ ] **La compra entera con teclado**, sin ratón, incluido el atrapado de foco
      del diálogo y el regreso del foco al cerrarlo. Y con lector de pantalla:
      las regiones `aria-live` que anuncian los cuatro momentos del pago no se
      han oído nunca.
- [ ] **El caso «cuenta sin tarifa»** (`plan: null`, todo el nivel 0 denegado)
      solo se vio en su rama de plantilla. Con una cuenta recién registrada de
      verdad hay que comprobar que la pantalla se entiende y no parece rota.
- [ ] **Una capacidad nueva en el catálogo del servidor.** El diccionario del
      frontend degrada a «Otras funciones» con la clave cruda; está probado en
      unitaria, no ejercido con el backend devolviendo una clave que el front no
      conozca.
- [ ] **Cerrar el diálogo con un cobro abierto y volver a comprar.** Debe ser un
      intento nuevo con clave nueva, y no debe quedar nada concedido por el
      cobro abandonado. Solo está razonado sobre el ciclo de vida del componente.

Y dos que son de backend y limitan lo que la pantalla puede decir:

- [x] ~~**Nadie tiene la tarifa `free`.**~~ **RESUELTO el 17-ago en la auditoría
      de M4.B.** No era deuda: era la función rota en el caso por defecto. Se
      comprobó que nadie inserta en `account_subscriptions` salvo el sembrador
      de demo, así que toda cuenta real recién registrada abría la revisión y no
      veía nada. **La puerta trata «sin suscripción» como `free`**, porque
      *free* nunca fue un contrato sino la ausencia de uno. Evidencia:
      `unaCuentaSinSuscripcionRecibeLasCapacidadesGratuitas`,
      `laTarifaGratuitaNoAbreLoQueSeCobra` y
      `cancelarUnPlanDePagoDejaLaCuentaEnGratuitaYNoEnElVacio`.
- [ ] **El precio en créditos no se puede enseñar a quien no tiene saldo.** La
      puerta solo devuelve `requiere_creditos` cuando el saldo ya alcanza; por
      debajo responde `sin_derecho`, sin número, y `/planes` no publica ni el
      coste en créditos de cada capacidad ni el precio del crédito. Hasta que se
      exponga, un autor con cero créditos no puede saber cuánto le costaría.

### Guía de los ODS — abierto por M3 (17-ago-2026)

Frontend de Ana Karina. Detalle en `ESTADO_DEL_PROYECTO.md`.

- [ ] **`colorDeTexto` falla la AA en cuatro ODS, y sigue en producción.** La
      fórmula de brillo YIQ que usan `selector-ods` y `panel-indicadores-ods`
      elige blanco sobre los ODS 3, 5, 9 y 15, y ahí da 3,30 · 3,60 · 2,87 ·
      2,32 a uno. La guía ya usa `shared/formato/contraste.ts`, que mide como
      manda WCAG 2.2; **falta cambiar esas dos pantallas**, que están aprobadas
      y por eso no se tocaron. Es una línea en cada una.
- [ ] **La guía no se ha visto contra el backend real**, igual que M2: el
      catálogo llegó de un servidor de prueba con la forma de `RespuestasDeOds`.
- [ ] **El enlace «¿No estás seguro?» del formulario no se ha visto en
      pantalla**: exige sesión y un borrador abierto. Comprobar además que abrir
      la guía en otra pestaña no pierde la selección de ODS sin guardar, que es
      justo el motivo de que se abra aparte.
- [ ] **Nadie ha oído la pantalla con un lector.** El cambio de panel se anuncia
      por `aria-live` y el foco salta al panel, pero eso está comprobado en el
      DOM, no escuchado. Recorrerla también solo con tabulador.
- [ ] **El texto de las 17 fichas no lo ha revisado el cliente.** Está escrito
      en el frontend porque el servidor no sirve contenido educativo; quien
      manda sobre cómo se cuenta cada objetivo es Leandro.
- [ ] **Cuántos proyectos del banco aportan a cada ODS.** Sería un dato propio y
      valioso, pero `/ods/indicadores` no tiene agrupación global y sumar por
      municipio contaría dos veces un proyecto con dos ubicaciones. Hace falta
      un total por ODS en el backend antes de publicar esa cifra.
- [ ] **Los pictogramas de los ODS son metáforas propias de Ideario**, no la
      iconografía de Naciones Unidas. Si el cliente quiere los oficiales, hay
      que revisar la licencia de uso antes de incorporarlos.

### Revisión determinista — abierto por M4.B (16-ago-2026)

- [ ] **Punto dentro del municipio con geometría oficial.** Hoy el único
      GeoJSON del mapa trae país y ocho departamentos, no polígonos municipales.
      La revisión distingue «sin geometría» de «fuera», pero la segunda rama no
      puede alimentarse en producción hasta incorporar límites municipales
      oficiales y probar puntos de borde, islas, huecos y polígonos múltiples.
- [ ] **Calibrar `posible_duplicado` con un banco representativo.** La primera
      versión indexa con GIN las palabras distintas que devuelve
      `ideario_palabras_distintas(text)`, puntúa Jaccard en SQL y solo informa
      resultados con 25 % o más. Hay que medir precisión y cobertura sobre
      proyectos reales —incluidos títulos reordenados y los que solo comparten
      palabras frecuentes—, conservar un conjunto etiquetado y recalibrar ese
      umbral con evidencia antes de considerarlo definitivo.
- [ ] **Medir el plan SQL con volumen.** Ejecutar `EXPLAIN (ANALYZE, BUFFERS)`
      de la preselección de duplicados con al menos veinte mil publicados y
      probar la revisión concurrente de muchos guardados. La consulta usa el
      índice GIN de V31, calcula y ordena el porcentaje antes de limitar a
      cincuenta candidatos, pero aún no hay una medición de producción. La
      prueba concurrente debe confirmar además que `REPEATABLE_READ` conserva
      una sola fotografía entre ficha, cadena y candidatos.
- [x] ~~**Asignar `free` al registrar una cuenta.**~~ **RESUELTO el 17-ago**, y
      sin tocar el alta de usuarios ni migrar nada: se resolvió en la puerta.
      Hacerlo al registrarse habría dejado fuera a las cuentas que ya existen y
      habría exigido otra migración. Queda por comprobar el recorrido completo
      registro → primer proyecto → revisión **en pantalla**, que es de Ana.
- [ ] **Pantalla y navegación al elemento exacto.** Este bloque entrega solo el
      contrato backend; Ana debe consumir `elemento.tipo` e `identificador`,
      enseñar el recorte de hallazgos y llevar al campo, causa, producto,
      indicador o ubicación correspondiente. La cadena usa los mismos índices
      del contrato editable y las ubicaciones existentes usan `municipioId`;
      la prueba de interfaz debe demostrar que ambos localizadores llevan al
      control correcto después de volver a cargar la ficha.

### Apartado de análisis — abierto por D1 (17-ago-2026)

Frontend de Ana Karina. Detalle en `ESTADO_DEL_PROYECTO.md`.

- [ ] **El arrastre con el ratón no se ha ejercido con un ratón.** La lógica del
      gesto —umbral, no empezar sobre algo pulsable, encaje al soltar— está
      probada en unitarias y el carril se desplaza en el navegador, pero nadie ha
      arrastrado. Probarlo además con trackpad y con dedo.
- [ ] **`prefers-reduced-motion` no se ha emulado.** El código lo consulta antes
      de pedir desplazamiento suave y el CSS lo respeta; está leído, no visto.
- [ ] **La fila se entrega con una sola pestaña**, porque D1 trae una página. La
      sincronía en los dos sentidos está probada con tres en unitarias; hay que
      volver a mirarla en pantalla cuando D3 traiga las demás, y medir entonces
      si el montaje de la visible y sus vecinas basta para que no dé tirones.
- [ ] **Nada se ha visto contra el backend real**, igual que M2 y M3: el resumen
      y la cola llegaron de un servidor de prueba con la forma de
      `ResumenDashboardResponse` y del catálogo.
- [ ] **No hay captura de pantalla** ni se ha oído con lector de pantalla, aunque
      los roles de pestañas y el anuncio del cambio de página están en el DOM.
- [ ] **La cola se reparte sobre los cien que devuelve una consulta.** Con más de
      cien esperando, el histograma habla de una parte —y lo dice—, pero habría
      que comprobar qué orden devuelve el catálogo para saber si los más viejos
      entran o se quedan fuera.
- [ ] **`/dashboard/resumen` no acepta parámetros y es solo de ADMINISTRADOR.**
      D2 lo rodea recalculando desde el catálogo cuando hay recorte, así que el
      tablero y el panel ya se filtran; lo que sigue faltando es que el servidor
      agregue sobre el recorte, para no medir los repartos sobre los cien que
      devuelve una consulta.

### Filtros y selección — abierto por D2 (17-ago-2026)

Frontend de Ana Karina. Detalle en `ESTADO_DEL_PROYECTO.md`.

**Lo que le falta al servidor**, que es lo que decide si el apartado se cierra:

- [ ] **`GET /proyectos` no acepta `tipoId`** y sus filas **no traen el tipo**, así
      que el eje de tipo no se puede recortar ni en el servidor ni en el cliente.
      Se entrega declarado y apagado con su motivo. Solo lo filtra
      `/publico/proyectos`, que enseña únicamente lo publicado. **Es lo primero
      que hay que pedirle a Codex**: es un parámetro y un campo en la fila.
- [ ] **Ningún listado acepta ODS**: las declaraciones se consultan una a una en
      `/proyectos/{id}/ods`. Mismo tratamiento, mismo bloqueo.
- [ ] **De las tres fechas solo se puede filtrar la de creación.** `cargadoDesde`
      compara contra `proyecto.created_at`; envío y publicación vienen en cada
      fila y no se pueden recortar.
- [ ] **El catálogo no filtra por una lista de identificadores**, así que la
      selección de proyectos se cruza sobre las filas recibidas. Con más de cien
      elegidos —o con los elegidos fuera de la ventana— la pantalla dice cuántos
      entran, pero lo suyo sería un `?id=` repetible.
- [ ] **Los repartos se miden sobre cien filas como mucho.** El total es exacto
      —`totalElements`— y la pantalla dice sobre cuántos está calculado, pero con
      un corpus real habrá que comprobar **qué orden devuelve el catálogo** para
      saber qué queda fuera de esa ventana.

**Lo que no se comprobó de la interfaz:**

- [ ] **Nada se ha visto contra el backend real.** El servidor de prueba sí
      filtra por estado, categoría, año, texto y fecha, así que los recortes son
      reales, pero las formas y los límites son los que se leyeron en el código
      de Codex, no los que devolvió su servicio.
- [ ] **No hay captura de pantalla** ni se ha oído con lector de pantalla.
- [ ] **El foco al cerrar el diálogo de confirmación no se siguió con el
      tabulador.** Usa la directiva compartida que ya está en los otros modales;
      está leída, no vista.
- [ ] **Las vistas guardadas no se han probado en dos navegadores.** Viven en
      `localStorage` y la pantalla lo dice; falta ver que quien lo lea lo
      entienda antes de perder una.
- [ ] **La barra de selección pegajosa en móvil se midió, no se arrastró.** A
      partir de 1024 px se pega al fondo para que no aparezca a seis mil píxeles;
      falta recorrer la lista con el dedo y ver si tapa algo que estorbe.
- [ ] **`panel-indicadores-ods` revienta con un 404 en `/ods`**: sale su estado
      de error y además lanza `Cannot read properties of undefined`. Es anterior
      a D2 y está en pantalla aprobada, así que **no se tocó**; consta aquí
      porque se vio.

### Monetización y motores (fases M1–M11)

Ver `MONETIZACION_Y_MOTORES.md`. Se va rellenando conforme se construyan.

- [ ] **Ninguna función de pago accesible sin derecho**, atacando el endpoint
      directamente y no la interfaz. Es la prueba que decide si el cobro
      significa algo.
- [ ] **Créditos**: que no se puedan gastar dos veces, ni en otro proyecto, ni
      quedar en negativo con peticiones simultáneas.
- [ ] **Suscripción caducada** deja de habilitar en la petición siguiente, no al
      recargar la pantalla.
- [ ] **El progreso del análisis es real**: que el porcentaje no avance cuando el
      motor no avanza.
- [ ] **Cola de prioridad**: los empates que describe el encargo —mismo plan y
      distinta antigüedad; más viejo con plan barato contra más nuevo premium—.
- [ ] **Que un `free` adelante cuando le toca.** Con los compromisos propuestos,
      un `free` debe adelantar a un `premium` recién llegado a partir de los 14
      días de espera. Es aritmética, así que se comprueba con reloj falso.
- [ ] **Atasco sostenido**: con todo vencido, el orden degenera en «el más
      vencido primero» y el premium pierde ventaja. Medir cuánto tarda en pasar
      y si hace falta el suelo de reparto que quedó sin implementar.
- [ ] **Asignación exclusiva**: dos administradores pulsando a la vez; el que
      pierde se entera **sin recargar**. Y con muchos administradores a la vez.
- [ ] **Soltar una revisión** la devuelve a la cola con su prioridad intacta.
- [ ] **Carga**: miles de administradores y muchísimas peticiones simultáneas.

### Pasarela real (fase M10)

- [ ] Todo el protocolo del §5 de `MONETIZACION_Y_MOTORES.md`, que tiene sus
      propias pasadas y no se cuenta como una casilla más de esta lista.
- [ ] **Pago real confirmado** antes de habilitar: comprobado con dinero real y
      una cuenta por nivel.

---

### Geometría municipal (18-ago-2026)

- [ ] **El recuento de puntos mal situados sobre datos REALES.** El que se hizo
      (0 de 10) salió de la base de demostración y no dice nada de producción.
- [ ] **Tiempo de arranque y memoria** con el archivo de 0,59 MB: `readAllBytes`
      y `readTree` mantienen las dos representaciones vivas a la vez, y después
      se preparan 197 geometrías. No se midió ninguna de las dos cosas.
- [ ] **La banda de 1.500 m contra casos reales.** Es consecuencia del máximo
      medido (1.229 m). Falta ver, con proyectos de verdad, cuántos errores
      auténticos caen dentro de la banda y se quedan sin avisar.
- [ ] **Las cajas envolventes de las piezas pequeñas** hacen la contención más
      permisiva en 52 sitios (Cartagena, San Andrés, Providencia). Falta
      comprobar que ningún punto de un municipio VECINO cae dentro de una de
      esas cajas y recibe un «dentro» que no le toca.
- [ ] **Un municipio del catálogo sin polígono**: el aviso de arranque está
      escrito pero no se ha provocado la situación.

### M5 · Fases y progreso del análisis (18-ago-2026, parcial)

- [ ] **La barrida contra la base real.** Solo se ha ejercido con dobles: falta
      dejar una fila en `en_proceso` con latido viejo y ver que la rescata y que
      el proyecto vuelve a poder analizarse.
- [ ] **El progreso no se llena todavía.** Las columnas y el puerto existen, pero
      ni la extracción ni la evaluación lo invocan. Hasta cablearlo, `fase` y
      `progreso` son siempre nulos.
- [ ] **La conexión retenida.** Con la extracción y las llamadas al proveedor
      dentro de la transacción del ejecutor, falta medir cuántos análisis
      simultáneos hacen falta para agotar HikariCP.
- [ ] **El bloqueo mutuo entre el ejecutor y la decisión automática** no se ha
      provocado; se dedujo leyendo el código y las propagaciones.
- [ ] **Más de una instancia**: todas ejecutarían la barrida. Queda fuera a
      propósito, pero conviene medir qué pasa si dos rescatan la misma fila.

### M5-bis · Progreso, SSE y transacciones (18-ago-2026)

- [ ] **El SSE no se ha visto contra un cliente real.** Están probados el
      registro y la retirada del emisor, no un navegador consumiendo el flujo:
      falta abrir `EventSource` contra un análisis en curso y ver llegar los
      avances, y comprobar que al terminar el flujo se cierra sin dejar la
      pestaña colgada.
- [ ] **Reconexión del cliente.** El emisor expira a los 30 minutos. Falta ver
      qué hace el navegador al reconectar y si conviene enviar `retry` o un
      identificador de último evento.
- [ ] **La conexión retenida se corrigió sin medirla.** Sacar la extracción de la
      transacción larga es correcto por razonamiento, pero **nadie midió**
      cuántos análisis simultáneos agotaban HikariCP antes ni cuántos aguanta
      ahora. Sin ese número no se puede afirmar que el problema esté resuelto,
      solo que la causa ya no está.
- [ ] **El bloqueo mutuo se dedujo, no se provocó.** Se leyeron las propagaciones
      y la clave foránea de `project_reviews` hacia `project_analyses`. Falta
      reproducirlo contra la base —o al menos comprobar que con `afterCommit` la
      decisión automática ocurre después del commit del ejecutor—.
- [ ] **Más de una instancia**: los emisores viven en memoria, así que un cliente
      conectado a una réplica no vería el progreso de un análisis que corre en
      otra. Queda fuera a propósito; medir qué se ve y qué no antes de escalar.
- [ ] **El progreso con un proveedor de verdad.** Todo corre contra el motor
      determinista: los tiempos entre avances no se parecen a los reales, y el
      relato en vivo que promete la pantalla depende de eso.

### Ejes nuevos del catálogo (18-ago-2026)

- [ ] **Nada de esto se ha visto en pantalla.** Se verificó por API y por pruebas
      de componente, no abriendo el tablero contra el backend real: falta elegir
      un tipo, un ODS y un rango de envío y ver que las cifras y las tarjetas
      cuadran con lo que devuelve el servidor.
- [ ] **Los tres ejes no están en el panel de control**, solo en el tablero de
      análisis y en el catálogo. Decidir si el panel los necesita.
- [ ] **El recorte por ODS con muchos proyectos.** El EXISTS sobre la
      declaración vigente no se ha medido con volumen; con veinte mil proyectos
      hay que mirar si necesita índice.
- [ ] **Un proyecto con declaración reemplazada** no debe salir por el ODS que
      retiró. Está escrito en el SQL y probado con una sola versión: falta el
      caso con dos versiones y comprobar que solo cuenta la vigente.

## Comprobado

*(Se va llenando con fecha y evidencia. Nada todavía.)*
