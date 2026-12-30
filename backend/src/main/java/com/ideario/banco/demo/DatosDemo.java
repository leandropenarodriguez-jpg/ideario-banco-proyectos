package com.ideario.banco.demo;

import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;

/**
 * Catálogo de datos de demostración del Caribe colombiano.
 *
 * <p>Los municipios se referencian por código DIVIPOLA. El catálogo territorial
 * carga los 197 municipios del Caribe; los cuatro códigos principales siguen
 * siendo las sedes de los autores y las coberturas de prueba usan otros códigos
 * del mismo catálogo.
 */
final class DatosDemo {

    static final String CORREO_ADMINISTRADOR = "adriana.castro@unimagdalena.edu.co";
    static final String NOMBRE_ADMINISTRADOR = "Adriana Castro";
    static final String CONSENT_VERSION = "tratamiento-datos-v1";

    /**
     * Propietarios del software además del administrador de demostración: entre
     * los tres suman la figura de nivel superior. Datos genéricos a propósito;
     * los correos definitivos se fijan en producción con el script del README.
     */
    record PropietarioDemo(String nombre, String correo) {
    }

    static final List<PropietarioDemo> PROPIETARIOS = List.of(
            new PropietarioDemo("Propietario Uno", "propietario.uno@ideario.co"),
            new PropietarioDemo("Propietario Dos", "propietario.dos@ideario.co"));

    /**
     * Administrador <strong>sin</strong> la marca de nivel superior. Existe para
     * poder comprobar la diferencia: sin él, los tres administradores sembrados
     * son propietarios y no hay forma de ver qué deja de verse sin la marca.
     */
    static final String CORREO_ADMINISTRADOR_NORMAL = "camilo.mendoza@unimagdalena.edu.co";
    static final String NOMBRE_ADMINISTRADOR_NORMAL = "Camilo Mendoza";

    static final String BARRANQUILLA = "08001";
    static final String VALLEDUPAR = "20001";
    static final String RIOHACHA = "44001";
    static final String SANTA_MARTA = "47001";

    private DatosDemo() {
    }

    record Autor(
            String nombre,
            String correo,
            RoleName rol,
            String institucion,
            String programa,
            String municipio,
            boolean cuentaPendiente) {
    }

    record Proyecto(
            String titulo,
            String claveCategoria,
            String tipo,
            String municipio,
            int indiceAutor,
            ProjectStatus estadoFinal,
            String problema,
            String metodologia,
            List<String> palabrasClave) {
    }

    /**
     * Lugar explícito de una cobertura de demostración.
     *
     * <p>La coordenada es <strong>opcional a propósito</strong> y sirve para que
     * el perfil demo ejercite los dos caminos de la vista de lectura: con punto
     * propio la gota se ancla ahí, y sin él cae en el centro oficial del
     * municipio. Un demo en el que todas las ubicaciones tuvieran punto no
     * enseñaría nunca el segundo caso, que es el de los proyectos que ya
     * existían antes de que el campo se pudiera capturar.
     *
     * <p>Los puntos que lleva son de centros poblados reales, verificados uno a
     * uno contra el gazetteer de OpenStreetMap (ODbL) exigiendo que la entrada
     * fuera de clase {@code place}. Los que no resolvieron a un poblado —una
     * devolvió el cabo en vez del caserío, otra una carretera y otra nada— se
     * dejaron <strong>sin coordenada</strong> en lugar de aproximarlas: un punto
     * inventado en el demo que ve el cliente es peor que la agregación honesta.
     */
    record LugarDemo(
            String municipio,
            String centroPoblado,
            String resguardo,
            Double latitud,
            Double longitud) {

        LugarDemo(String municipio, String centroPoblado) {
            this(municipio, centroPoblado, null, null, null);
        }

        LugarDemo(String municipio, String centroPoblado, String resguardo) {
            this(municipio, centroPoblado, resguardo, null, null);
        }

        LugarDemo(String municipio, String centroPoblado, double latitud, double longitud) {
            this(municipio, centroPoblado, null, latitud, longitud);
        }

        boolean tieneCoordenada() {
            return latitud != null && longitud != null;
        }
    }

    record CoberturaDemo(String tituloDelProyecto, List<LugarDemo> lugares) {
    }

    /**
     * Los ocho proyectos publicados se reparten en 32 lugares comunitarios del
     * territorio Caribe. Todos los autores pertenecen a la Universidad del
     * Magdalena y desarrollan sus proyectos de intervención en distintas
     * comunidades de la región.
     */
    static final List<CoberturaDemo> COBERTURAS_TERRITORIALES = List.of(
            new CoberturaDemo(
                    "Monitoreo comunitario de la calidad del agua en la Ciénaga Grande de Santa Marta",
                    List.of(
                            new LugarDemo("47001", "Bonda", 11.234343, -74.124786),
                            new LugarDemo("47189", "Sevillano"),
                            new LugarDemo("47745", "Nueva Venecia", 10.828585, -74.574704),
                            new LugarDemo("47570", "Tasajera"))),
            new CoberturaDemo(
                    "Plataforma de alerta temprana por inundación para el suroccidente de Barranquilla",
                    List.of(
                            new LugarDemo("08001", "Juan Mina", 10.956355, -74.892644),
                            new LugarDemo("08758", "Soledad"),
                            new LugarDemo("08433", "Caracolí", 10.859853, -74.837328),
                            new LugarDemo("08296", "Palua"))),
            new CoberturaDemo(
                    "Rescate de la memoria oral wayuu en las rancherías del sur de Riohacha",
                    List.of(
                            new LugarDemo(
                                    "44001", "Camarones", "Alta y Media Guajira",
                                    11.423416, -73.065752),
                            new LugarDemo("44560", "Mayapo", "Alta y Media Guajira"),
                            new LugarDemo("44847", "Cabo de la Vela", "Alta y Media Guajira"),
                            new LugarDemo("44430", "Carraipía", "Alta y Media Guajira"))),
            new CoberturaDemo(
                    "Manejo integrado de la mosca blanca en cultivos de algodón del Cesar",
                    List.of(
                            new LugarDemo("20001", "Valencia de Jesús", 10.302179, -73.394782),
                            new LugarDemo("20013", "Casacará", 9.833878, -73.261076),
                            new LugarDemo("20621", "San José de Oriente"),
                            new LugarDemo("20750", "Media Luna"))),
            new CoberturaDemo(
                    "Tamizaje de hipertensión arterial en barrios periféricos de Santa Marta",
                    List.of(
                            new LugarDemo("47001", "Minca", 11.142762, -74.116930),
                            new LugarDemo("47053", "Buenos Aires"),
                            new LugarDemo("47288", "Santa Rosa"),
                            new LugarDemo("47980", "Orihueca", 10.838994, -74.167660))),
            new CoberturaDemo(
                    "Aprovechamiento de residuos de plátano para bioplásticos en el Atlántico",
                    List.of(
                            new LugarDemo("08001", "La Playa"),
                            new LugarDemo("08078", "Pital de Megua", 10.842194, -74.918360),
                            new LugarDemo("08638", "Cascajal"),
                            new LugarDemo("08573", "Salgar"))),
            new CoberturaDemo(
                    "Huertas escolares como estrategia de seguridad alimentaria en La Guajira",
                    List.of(
                            new LugarDemo("44001", "Tigreras", "Alta y Media Guajira"),
                            new LugarDemo("44090", "Palomino"),
                            new LugarDemo("44035", "Ware Waren", "Alta y Media Guajira"),
                            new LugarDemo("44378", "El Cerro"))),
            new CoberturaDemo(
                    "Modelo de gestión para mipymes de confección en Valledupar",
                    List.of(
                            new LugarDemo("20001", "Patillal"),
                            new LugarDemo("20060", "Loma Colorada"),
                            new LugarDemo("20238", "Caracolicito"),
                            new LugarDemo("20570", "Nabusímake", "Arhuaco"))));

    static final List<Autor> AUTORES = List.of(
            new Autor("Laura Meza", "laura.meza@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Ingeniería Ambiental", SANTA_MARTA, false),
            new Autor("Camilo Barros", "camilo.barros@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Ingeniería de Sistemas", SANTA_MARTA, false),
            new Autor("Yuliana Cantillo", "yuliana.cantillo@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Antropología", SANTA_MARTA, false),
            new Autor("Andrés Pumarejo", "andres.pumarejo@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Ingeniería Agronómica", SANTA_MARTA, false),
            new Autor("Daniela Ospino", "daniela.ospino@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Enfermería", SANTA_MARTA, false),
            new Autor("Jhon Movilla", "jhon.movilla@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Ingeniería Industrial", SANTA_MARTA, false),
            new Autor("Keila Epiayú", "keila.epiayu@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Licenciatura en Ciencias Naturales", SANTA_MARTA, false),
            new Autor("Sebastián Daza", "sebastian.daza@unimagdalena.edu.co", RoleName.ESTUDIANTE,
                    "Universidad del Magdalena", "Administración de Empresas", SANTA_MARTA, false),
            new Autor("Marta Villalba", "marta.villalba@unimagdalena.edu.co", RoleName.PROFESOR,
                    "Universidad del Magdalena", "Biología Marina", SANTA_MARTA, false),
            new Autor("Rafael Zuleta", "rafael.zuleta@unimagdalena.edu.co", RoleName.PROFESOR,
                    "Universidad del Magdalena", "Ingeniería Ambiental y Sanitaria", SANTA_MARTA, false),
            new Autor("Norelis Brito", "norelis.brito@unimagdalena.edu.co", RoleName.PROFESOR,
                    "Universidad del Magdalena", "Antropología", SANTA_MARTA, true),
            new Autor("Hernán Maestre", "hernan.maestre@unimagdalena.edu.co", RoleName.PROFESOR,
                    "Universidad del Magdalena", "Ingeniería Agronómica", SANTA_MARTA, true));

    static final List<Proyecto> PROYECTOS = List.of(
            new Proyecto("Monitoreo comunitario de la calidad del agua en la Ciénaga Grande de Santa Marta",
                    "ambiente", "investigación", SANTA_MARTA, 0, ProjectStatus.PUBLICADO,
                    "Las comunidades palafíticas carecen de datos propios sobre salinidad y oxígeno disuelto, "
                            + "y dependen de mediciones esporádicas que llegan tarde para decidir sobre la pesca.",
                    "Instalación de doce estaciones de medición operadas por pescadores capacitados, con registro "
                            + "quincenal y validación cruzada en laboratorio universitario.",
                    List.of("ciénaga", "calidad del agua", "monitoreo comunitario", "pesca artesanal")),
            new Proyecto("Plataforma de alerta temprana por inundación para el suroccidente de Barranquilla",
                    "ing", "innovación", BARRANQUILLA, 1, ProjectStatus.PUBLICADO,
                    "Los arroyos de Barranquilla causan muertes cada temporada de lluvias y los avisos actuales "
                            + "llegan por radio cuando la creciente ya bajó.",
                    "Red de sensores de nivel de bajo costo conectados por LoRaWAN, con modelo de umbral calibrado "
                            + "sobre el histórico del IDEAM y difusión por mensajería instantánea.",
                    List.of("arroyos", "alerta temprana", "IoT", "gestión del riesgo")),
            new Proyecto("Rescate de la memoria oral wayuu en las rancherías del sur de Riohacha",
                    "sociales", "investigación", RIOHACHA, 2, ProjectStatus.PUBLICADO,
                    "La transmisión oral de los relatos de origen se está perdiendo con el fallecimiento de los "
                            + "mayores y no existe registro sistemático en wayuunaiki.",
                    "Entrevistas semiestructuradas con veinticinco autoridades tradicionales, transcripción "
                            + "bilingüe y devolución del material a las comunidades participantes.",
                    List.of("wayuu", "memoria oral", "wayuunaiki", "patrimonio inmaterial")),
            new Proyecto("Manejo integrado de la mosca blanca en cultivos de algodón del Cesar",
                    "agro", "investigación", VALLEDUPAR, 3, ProjectStatus.PUBLICADO,
                    "El control químico intensivo elevó la resistencia de la plaga y encareció el costo por "
                            + "hectárea sin reducir las pérdidas.",
                    "Ensayo en parcelas divididas con tres tratamientos biológicos y uno convencional durante dos "
                            + "ciclos productivos, midiendo incidencia y rendimiento.",
                    List.of("algodón", "mosca blanca", "control biológico", "Cesar")),
            new Proyecto("Tamizaje de hipertensión arterial en barrios periféricos de Santa Marta",
                    "salud", "institucional", SANTA_MARTA, 4, ProjectStatus.PUBLICADO,
                    "Buena parte de la población adulta de los barrios de ladera desconoce su condición "
                            + "hipertensiva y llega al sistema de salud en fase de complicación.",
                    "Jornadas de tamizaje casa a casa con estudiantes de enfermería, derivación efectiva a la IPS "
                            + "de referencia y seguimiento telefónico a los tres meses.",
                    List.of("hipertensión", "atención primaria", "tamizaje", "salud pública")),
            new Proyecto("Aprovechamiento de residuos de plátano para bioplásticos en el Atlántico",
                    "ing", "emprendimiento", BARRANQUILLA, 5, ProjectStatus.PUBLICADO,
                    "El raquis del plátano se descarta en las plazas de mercado y genera un pasivo ambiental que "
                            + "los municipios pagan como basura ordinaria.",
                    "Caracterización fisicoquímica del residuo y obtención de películas por casting, evaluando "
                            + "resistencia a la tracción y biodegradabilidad en suelo.",
                    List.of("bioplástico", "economía circular", "plátano", "residuos")),
            new Proyecto("Huertas escolares como estrategia de seguridad alimentaria en La Guajira",
                    "edu", "aula", RIOHACHA, 6, ProjectStatus.PUBLICADO,
                    "La desnutrición infantil sigue siendo crítica y los programas de alimentación escolar se "
                            + "interrumpen durante los períodos de vacaciones.",
                    "Implementación de huertas en seis instituciones educativas con riego por goteo y "
                            + "acompañamiento pedagógico, midiendo variación en la dieta reportada.",
                    List.of("seguridad alimentaria", "huerta escolar", "La Guajira", "nutrición")),
            new Proyecto("Modelo de gestión para mipymes de confección en Valledupar",
                    "sociales", "emprendimiento", VALLEDUPAR, 7, ProjectStatus.PUBLICADO,
                    "Los talleres de confección operan sin costeo formal y fijan precios por debajo del punto de "
                            + "equilibrio sin saberlo.",
                    "Diagnóstico en veinte talleres, diseño de una herramienta de costeo simplificada y pilotaje "
                            + "durante un semestre con medición de margen.",
                    List.of("mipymes", "costeo", "confección", "productividad")),

            new Proyecto("Corredores biológicos urbanos para la avifauna de la ronda del río Magdalena",
                    "ambiente", "investigación", SANTA_MARTA, 8, ProjectStatus.APROBADO,
                    "La expansión urbana fragmentó los relictos de bosque seco y redujo la conectividad para las "
                            + "especies de aves residentes.",
                    "Muestreo por puntos de conteo en doce sitios y análisis de conectividad con métricas de "
                            + "paisaje sobre imágenes satelitales.",
                    List.of("avifauna", "bosque seco", "conectividad", "urbanismo")),
            new Proyecto("Recuperación de suelos salinizados mediante enmiendas orgánicas en el Cesar",
                    "agro", "investigación", VALLEDUPAR, 11, ProjectStatus.APROBADO,
                    "El riego prolongado con agua de baja calidad salinizó suelos productivos y redujo el "
                            + "rendimiento por hectárea de forma sostenida.",
                    "Parcelas experimentales con tres dosis de enmienda orgánica y medición de conductividad "
                            + "eléctrica y materia orgánica durante dieciocho meses.",
                    List.of("salinización", "suelos", "enmiendas", "agricultura")),
            new Proyecto("Detección temprana de deserción escolar con analítica de datos en el Atlántico",
                    "edu", "innovación", BARRANQUILLA, 9, ProjectStatus.APROBADO,
                    "Las instituciones identifican la deserción cuando el estudiante ya se retiró y no alcanzan a "
                            + "intervenir a tiempo.",
                    "Construcción de un modelo de riesgo sobre variables de asistencia y desempeño, validado con "
                            + "cohortes históricas de cuatro colegios oficiales.",
                    List.of("deserción escolar", "analítica", "educación", "predicción")),
            new Proyecto("Turismo comunitario y conservación en la Sierra Nevada de Santa Marta",
                    "sociales", "institucional", SANTA_MARTA, 0, ProjectStatus.APROBADO,
                    "El crecimiento del turismo presiona ecosistemas frágiles sin que las comunidades receptoras "
                            + "capturen una parte proporcional del ingreso.",
                    "Cartografía social participativa en tres veredas y diseño de un protocolo de capacidad de "
                            + "carga concertado con las autoridades indígenas.",
                    List.of("turismo comunitario", "Sierra Nevada", "conservación", "gobernanza")),
            new Proyecto("Prototipo de desalinizador solar para comunidades dispersas de La Guajira",
                    "ing", "innovación", RIOHACHA, 6, ProjectStatus.APROBADO,
                    "Las rancherías dependen de carrotanques irregulares y el agua de los jagüeyes presenta "
                            + "salinidad por encima de lo potable.",
                    "Diseño y construcción de un destilador solar de doble pendiente, con medición de "
                            + "productividad diaria y calidad del agua obtenida.",
                    List.of("desalinización", "energía solar", "agua potable", "La Guajira")),

            new Proyecto("Vigilancia entomológica del dengue en comunas del norte de Barranquilla",
                    "salud", "investigación", BARRANQUILLA, 5, ProjectStatus.EN_REVISION,
                    "Los brotes de dengue se atienden de forma reactiva y no existe línea base de índices "
                            + "larvarios por comuna.",
                    "Muestreo entomológico mensual en trescientas viviendas con cálculo de índice de Breteau y "
                            + "correlación con reportes de casos del SIVIGILA.",
                    List.of("dengue", "vigilancia", "Aedes", "salud pública")),
            new Proyecto("Formación docente en pensamiento computacional sin conectividad",
                    "edu", "aula", VALLEDUPAR, 7, ProjectStatus.EN_REVISION,
                    "Las instituciones rurales no tienen internet estable y los programas de formación digital "
                            + "asumen conectividad permanente.",
                    "Diseño de secuencias didácticas desconectadas y formación de treinta docentes, con "
                            + "evaluación antes y después mediante rúbrica de competencias.",
                    List.of("pensamiento computacional", "ruralidad", "formación docente", "TIC")),
            new Proyecto("Caracterización de microplásticos en playas del Parque Tayrona",
                    "ambiente", "investigación", SANTA_MARTA, 8, ProjectStatus.EN_REVISION,
                    "No hay datos publicados sobre la concentración de microplásticos en las playas del área "
                            + "protegida pese a la alta afluencia de visitantes.",
                    "Muestreo estratificado de sedimento en seis playas, separación por densidad e "
                            + "identificación por espectroscopía infrarroja.",
                    List.of("microplásticos", "Tayrona", "contaminación", "playas")),
            new Proyecto("Trazabilidad de café de la Sierra mediante registro digital de lotes",
                    "ing", "emprendimiento", SANTA_MARTA, 1, ProjectStatus.EN_REVISION,
                    "Los caficultores no pueden demostrar el origen exacto de sus lotes y pierden acceso a "
                            + "mercados de especialidad que lo exigen.",
                    "Desarrollo de una aplicación de registro por lote con sincronización diferida y prueba "
                            + "piloto en dos asociaciones de productores.",
                    List.of("café", "trazabilidad", "cadena de valor", "Sierra Nevada")),

            new Proyecto("Banco de germoplasma de frutales nativos del Caribe seco",
                    "agro", "investigación", VALLEDUPAR, 3, ProjectStatus.ENVIADO,
                    "Especies frutales adaptadas a la sequía se están perdiendo por reemplazo con variedades "
                            + "comerciales menos resistentes.",
                    "Colecta en veinte localidades, caracterización morfológica y establecimiento de una "
                            + "colección viva en el campus universitario.",
                    List.of("germoplasma", "frutales nativos", "Caribe seco", "conservación")),
            new Proyecto("Rediseño del sistema de rutas de recolección de residuos en Riohacha",
                    "ing", "institucional", RIOHACHA, 2, ProjectStatus.ENVIADO,
                    "Las rutas actuales se definieron hace una década y no cubren los asentamientos que "
                            + "crecieron en la periferia.",
                    "Levantamiento de puntos críticos con georreferenciación y optimización de rutas mediante "
                            + "un modelo de ruteo capacitado.",
                    List.of("residuos sólidos", "ruteo", "logística urbana", "Riohacha")),
            new Proyecto("Salud mental y permanencia académica en primer semestre",
                    "salud", "investigación", BARRANQUILLA, 9, ProjectStatus.ENVIADO,
                    "La tasa de retiro en primer semestre se mantiene alta y los servicios de bienestar no "
                            + "identifican a los estudiantes en riesgo.",
                    "Aplicación de instrumentos validados de ansiedad y depresión a una cohorte completa, con "
                            + "seguimiento de matrícula al semestre siguiente.",
                    List.of("salud mental", "permanencia", "educación superior", "bienestar")),
            new Proyecto("Energía fotovoltaica para centros de salud rurales del Magdalena",
                    "ing", "innovación", SANTA_MARTA, 4, ProjectStatus.ENVIADO,
                    "Los cortes de energía interrumpen la cadena de frío de vacunas en puestos de salud "
                            + "alejados de la cabecera municipal.",
                    "Dimensionamiento de sistemas fotovoltaicos aislados para cuatro puestos de salud y "
                            + "evaluación de costo por año de vida útil.",
                    List.of("fotovoltaica", "cadena de frío", "salud rural", "energía")),
            new Proyecto("Lectura crítica y oralidad en comunidades afrodescendientes del Atlántico",
                    "edu", "aula", BARRANQUILLA, 5, ProjectStatus.ENVIADO,
                    "Las pruebas estandarizadas muestran rezago en comprensión lectora sin considerar las "
                            + "prácticas orales propias del territorio.",
                    "Intervención pedagógica de un semestre articulando repertorio oral local con estrategias "
                            + "de comprensión, evaluada con pre y postest.",
                    List.of("lectura crítica", "oralidad", "afrodescendiente", "pedagogía")),

            new Proyecto("Inventario de emisiones vehiculares en el área metropolitana de Barranquilla",
                    "ambiente", "investigación", BARRANQUILLA, 1, ProjectStatus.DEVUELTO,
                    "No existe un inventario actualizado de emisiones que permita priorizar medidas de calidad "
                            + "del aire en el área metropolitana.",
                    "Aforo vehicular en veinte puntos y estimación de emisiones con factores ajustados al "
                            + "parque automotor local.",
                    List.of("calidad del aire", "emisiones", "movilidad", "Barranquilla")),
            new Proyecto("Prácticas de crianza y desarrollo infantil temprano en Valledupar",
                    "sociales", "investigación", VALLEDUPAR, 7, ProjectStatus.DEVUELTO,
                    "Los programas de primera infancia se diseñan sin evidencia local sobre las prácticas de "
                            + "crianza predominantes en los barrios receptores.",
                    "Encuesta a cuatrocientos cuidadores y grupos focales en cinco barrios, con análisis mixto "
                            + "de resultados.",
                    List.of("primera infancia", "crianza", "desarrollo infantil", "política pública")),
            new Proyecto("Reutilización de aguas grises en instituciones educativas de La Guajira",
                    "ing", "innovación", RIOHACHA, 10, ProjectStatus.DEVUELTO,
                    "Los colegios suspenden actividades cuando falla el suministro y no aprovechan el agua ya "
                            + "utilizada en lavamanos.",
                    "Diseño de un sistema de tratamiento primario y evaluación de calidad del efluente para "
                            + "riego de zonas verdes.",
                    List.of("aguas grises", "reutilización", "saneamiento", "colegios")),
            new Proyecto("Diagnóstico del hato bovino doble propósito en el sur del Cesar",
                    "agro", "investigación", VALLEDUPAR, 11, ProjectStatus.DEVUELTO,
                    "Los indicadores reproductivos del hato regional se desconocen y las decisiones de manejo "
                            + "se toman por costumbre.",
                    "Caracterización de treinta fincas con registro de intervalo entre partos y condición "
                            + "corporal durante un año.",
                    List.of("ganadería", "doble propósito", "reproducción", "Cesar")),
            new Proyecto("Accesibilidad web de los portales públicos del Caribe colombiano",
                    "ing", "investigación", SANTA_MARTA, 0, ProjectStatus.DEVUELTO,
                    "Las personas con discapacidad visual no pueden completar trámites en línea en la mayoría "
                            + "de portales municipales de la región.",
                    "Auditoría automatizada y manual de treinta portales según WCAG 2.2 nivel AA, con pruebas "
                            + "de usuario asistidas por lector de pantalla.",
                    List.of("accesibilidad", "WCAG", "gobierno digital", "inclusión")),

            new Proyecto("Aplicación móvil para reservas turísticas en el centro histórico",
                    "ing", "emprendimiento", SANTA_MARTA, 1, ProjectStatus.RECHAZADO,
                    "Los operadores turísticos pequeños dependen de plataformas internacionales que retienen "
                            + "comisiones altas.",
                    "Desarrollo de una aplicación de reservas con pasarela de pago local y prueba con diez "
                            + "operadores.",
                    List.of("turismo", "aplicación móvil", "reservas", "comisiones")),
            new Proyecto("Estudio de mercado para una franquicia de comidas rápidas",
                    "sociales", "emprendimiento", BARRANQUILLA, 5, ProjectStatus.RECHAZADO,
                    "El emprendedor requiere estimar la demanda potencial antes de comprometer capital en la "
                            + "apertura del punto de venta.",
                    "Encuesta por cuotas a trescientos consumidores y análisis de competencia en un radio de "
                            + "un kilómetro.",
                    List.of("estudio de mercado", "franquicia", "demanda", "consumo")),
            new Proyecto("Comparación de navegadores web para uso académico",
                    "ing", "aula", VALLEDUPAR, 7, ProjectStatus.RECHAZADO,
                    "Los estudiantes reportan lentitud al consultar las plataformas institucionales desde los "
                            + "equipos de las salas de cómputo.",
                    "Medición de tiempos de carga en cuatro navegadores sobre la misma configuración de "
                            + "hardware.",
                    List.of("navegadores", "rendimiento", "salas de cómputo", "comparación")),
            new Proyecto("Propuesta de rediseño del logotipo institucional",
                    "sociales", "institucional", RIOHACHA, 2, ProjectStatus.RECHAZADO,
                    "La identidad visual vigente se percibe desactualizada frente a otras instituciones de la "
                            + "región.",
                    "Grupos focales con estudiantes y egresados y elaboración de tres propuestas gráficas "
                            + "sometidas a votación.",
                    List.of("identidad visual", "logotipo", "comunicación", "institucional")),

            new Proyecto("Sistema de riego inteligente para cultivos de mango en el Magdalena",
                    "agro", "innovación", SANTA_MARTA, 3, ProjectStatus.BORRADOR,
                    "El riego se programa por calendario fijo y desperdicia agua en temporada de lluvias "
                            + "intermitentes.",
                    "Instalación de sensores de humedad de suelo con control automático de válvulas y medición "
                            + "de consumo por hectárea.",
                    List.of("riego", "mango", "sensores", "eficiencia hídrica")),
            new Proyecto("Observatorio de violencia basada en género en el distrito de Riohacha",
                    "sociales", "institucional", RIOHACHA, 10, ProjectStatus.BORRADOR,
                    "Las cifras de violencia de género están dispersas entre varias entidades y no permiten "
                            + "seguimiento consolidado.",
                    "Diseño de un protocolo de consolidación interinstitucional y tablero de indicadores "
                            + "trimestral.",
                    List.of("violencia de género", "observatorio", "indicadores", "interinstitucional")),
            new Proyecto("Bioprospección de hongos endófitos en manglares del Caribe",
                    "ambiente", "investigación", BARRANQUILLA, 9, ProjectStatus.BORRADOR,
                    "La diversidad microbiana asociada a los manglares regionales está poco documentada pese a "
                            + "su potencial biotecnológico.",
                    "Aislamiento de cepas a partir de tejido vegetal y tamizaje de actividad antimicrobiana "
                            + "in vitro.",
                    List.of("manglares", "hongos endófitos", "bioprospección", "biotecnología")),
            new Proyecto("Evaluación del programa de alimentación escolar en el Cesar",
                    "edu", "institucional", VALLEDUPAR, 11, ProjectStatus.BORRADOR,
                    "No se ha evaluado si la ración entregada corresponde con los requerimientos nutricionales "
                            + "declarados en los lineamientos.",
                    "Análisis bromatológico de muestras y contraste con los lineamientos técnicos vigentes en "
                            + "quince instituciones.",
                    List.of("alimentación escolar", "evaluación", "nutrición", "política pública")),
            new Proyecto("Telemedicina para control prenatal en zonas rurales del Magdalena",
                    "salud", "innovación", SANTA_MARTA, 4, ProjectStatus.BORRADOR,
                    "Las gestantes de zonas dispersas abandonan los controles por el costo y el tiempo del "
                            + "desplazamiento a la cabecera.",
                    "Pilotaje de consultas remotas asistidas por auxiliar de enfermería en tres corregimientos, "
                            + "midiendo adherencia al esquema de controles.",
                    List.of("telemedicina", "control prenatal", "ruralidad", "salud materna")),

            new Proyecto("Caracterización de la pesca artesanal en la Bahía de Santa Marta",
                    "ambiente", "investigación", SANTA_MARTA, 8, ProjectStatus.ARCHIVADO,
                    "No existe registro sistemático del esfuerzo pesquero ni de las especies desembarcadas en "
                            + "la bahía.",
                    "Registro diario de desembarcos durante seis meses con identificación taxonómica y "
                            + "medición de tallas.",
                    List.of("pesca artesanal", "desembarcos", "bahía", "recursos marinos")),
            new Proyecto("Inclusión laboral de población migrante en el Atlántico",
                    "sociales", "investigación", BARRANQUILLA, 5, ProjectStatus.ARCHIVADO,
                    "Las rutas de empleabilidad existentes no consideran las barreras de convalidación de "
                            + "títulos que enfrenta la población migrante.",
                    "Entrevistas a sesenta personas migrantes y a doce empleadores, con análisis temático de "
                            + "barreras y facilitadores.",
                    List.of("migración", "empleabilidad", "inclusión laboral", "convalidación")),
            new Proyecto("Compostaje de residuos de plaza de mercado en Valledupar",
                    "ambiente", "aula", VALLEDUPAR, 7, ProjectStatus.ARCHIVADO,
                    "La plaza de mercado genera varias toneladas diarias de residuos orgánicos que van "
                            + "íntegramente al relleno sanitario.",
                    "Montaje de una pila de compostaje con seguimiento de temperatura y relación "
                            + "carbono-nitrógeno durante doce semanas.",
                    List.of("compostaje", "residuos orgánicos", "plaza de mercado", "relleno sanitario")));
}
