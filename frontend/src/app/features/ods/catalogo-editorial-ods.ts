/**
 * Lo que la guía cuenta de cada ODS.
 *
 * <p><strong>Por qué vive en el frontend.</strong> `GET /api/v1/ods` devuelve
 * exactamente tres campos —número, nombre y color— y ninguno explica nada. El
 * material educativo no existe en el servidor, así que o se escribe aquí o la
 * guía es una lista de diecisiete títulos, que es justo lo que un autor ya tiene
 * en el selector y no le sirvió para elegir.
 *
 * <p>El nombre y el color <strong>no se copian aquí</strong>: llegan de la API,
 * que es su fuente. Este catálogo solo aporta el texto, y se cruza por número.
 *
 * <p>Cada ficha está escrita desde el lado del autor —qué tendría que tener su
 * proyecto para aportar a este objetivo—, no desde la definición de Naciones
 * Unidas. La definición ya está publicada en mil sitios; lo que no está es la
 * traducción a un proyecto de inversión pública del Caribe colombiano.
 */

/**
 * Cuánto acierta la clasificación automática en este objetivo.
 *
 * <p>Sale de la investigación recogida en `MOTOR_DE_ANALISIS.md` §7: la
 * precisión de las herramientas de clasificación automática de ODS **varía
 * mucho según el objetivo** —es razonable en el 3, 4, 7 y 14, y notablemente
 * baja en el 1, 2, 10 y 12—. No es un detalle académico: es lo que esta
 * pantalla puede prometer del análisis de pago y lo que no.
 */
export type PrecisionAutomatica = 'razonable' | 'baja' | 'sin_medir';

export interface FichaEditorialOds {
  readonly numero: number;
  /** Qué persigue el objetivo, en una frase y sin lenguaje de organismo. */
  readonly queBusca: string;
  /** Cómo se traduce a un proyecto de inversión. */
  readonly enUnProyecto: string;
  /** Un caso concreto, reconocible en el Caribe colombiano. */
  readonly ejemplo: string;
  /** Señales de que un proyecto aporta aquí de verdad y no de oídas. */
  readonly senales: readonly string[];
  readonly precisionAutomatica: PrecisionAutomatica;
}

export const CATALOGO_EDITORIAL: readonly FichaEditorialOds[] = [
  {
    numero: 1,
    queBusca:
      'Que nadie viva por debajo del mínimo para cubrir lo básico, y que quien ' +
      'es más vulnerable tenga con qué sostenerse cuando algo sale mal.',
    enUnProyecto:
      'Aporta aquí un proyecto que suba el ingreso de un hogar, le abra acceso a ' +
      'un servicio básico o le dé una red cuando llega una inundación o se pierde ' +
      'una cosecha.',
    ejemplo:
      'Un programa de generación de ingresos para mujeres cabeza de hogar en un ' +
      'barrio de Santa Marta.',
    senales: [
      'Mide ingreso, gasto o acceso a un servicio básico de los hogares.',
      'La población objetivo está identificada por su condición de pobreza, no solo por el territorio.',
    ],
    precisionAutomatica: 'baja',
  },
  {
    numero: 2,
    queBusca:
      'Que haya comida suficiente y nutritiva todo el año, y que quien la ' +
      'produce pueda vivir de ello.',
    enUnProyecto:
      'Aporta aquí lo que mejora la producción de alimentos, la nutrición de una ' +
      'población concreta o la cadena que lleva la comida del campo a la mesa.',
    ejemplo: 'Un banco de semillas nativas con pequeños productores de la Sierra Nevada.',
    senales: [
      'Habla de producción de alimentos, seguridad alimentaria o nutrición.',
      'La meta se mide en rendimiento, disponibilidad o estado nutricional.',
    ],
    precisionAutomatica: 'baja',
  },
  {
    numero: 3,
    queBusca:
      'Vivir sanos: menos enfermedad evitable, atención al alcance de quien la ' +
      'necesita y salud mental que también cuente.',
    enUnProyecto:
      'Aporta aquí lo que previene una enfermedad, acerca la atención a quien no ' +
      'la tiene cerca o mejora la salud mental de una comunidad.',
    ejemplo: 'Tamizaje de hipertensión con brigadas rurales en el Magdalena.',
    senales: [
      'Interviene sobre una enfermedad, un riesgo sanitario o el acceso a atención.',
      'Los indicadores son de cobertura, incidencia o mortalidad.',
    ],
    precisionAutomatica: 'razonable',
  },
  {
    numero: 4,
    queBusca:
      'Que todo el mundo aprenda de verdad, a lo largo de la vida, y que el ' +
      'bolsillo no decida hasta dónde se llega.',
    enUnProyecto:
      'Aporta aquí lo que mejora cómo se enseña, quién llega a estudiar o qué se ' +
      'aprende, incluida la formación técnica y la de los docentes.',
    ejemplo: 'Un laboratorio itinerante de ciencias para colegios rurales de Ciénaga.',
    senales: [
      'Hay estudiantes, docentes o contenidos de por medio.',
      'Se mide en cobertura, permanencia o aprendizaje, no solo en talleres dictados.',
    ],
    precisionAutomatica: 'razonable',
  },
  {
    numero: 5,
    queBusca:
      'Que ser mujer o niña no reste oportunidades: ni en la casa, ni en el ' +
      'trabajo, ni en las decisiones que las afectan.',
    enUnProyecto:
      'Aporta aquí lo que cierra una brecha concreta (acceso a un recurso, a un ' +
      'cargo o a un ingreso) o lo que responde ante las violencias.',
    ejemplo: 'Una escuela de liderazgo para mujeres de juntas de acción comunal.',
    senales: [
      'La brecha entre hombres y mujeres está medida, no supuesta.',
      'El resultado cambia quién decide o quién accede, no solo cuántas asisten.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 6,
    queBusca:
      'Agua potable y saneamiento para todos, y cuidado de la cuenca de donde ' + 'sale esa agua.',
    enUnProyecto:
      'Aporta aquí lo que lleva agua apta a una comunidad, trata lo que se ' +
      'devuelve al ambiente o protege la fuente que la surte.',
    ejemplo: 'Un acueducto veredal con planta compacta de potabilización.',
    senales: [
      'Hay captación, tratamiento, distribución o vertimiento de agua.',
      'Se mide en cobertura, calidad del agua o continuidad del servicio.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 7,
    queBusca: 'Energía para todos, que se pueda pagar y que no queme el planeta.',
    enUnProyecto:
      'Aporta aquí lo que lleva energía donde no llega, la vuelve renovable o ' +
      'consigue que rinda más.',
    ejemplo: 'Paneles solares para un centro de salud sin red en La Guajira.',
    senales: [
      'Hay generación, almacenamiento o eficiencia energética.',
      'La meta se mide en potencia instalada, cobertura o consumo evitado.',
    ],
    precisionAutomatica: 'razonable',
  },
  {
    numero: 8,
    queBusca: 'Empleo digno y una economía que crezca sin sostenerse en condiciones ' + 'indignas.',
    enUnProyecto:
      'Aporta aquí lo que crea empleo formal, mejora las condiciones de quien ya ' +
      'trabaja o hace viable un emprendimiento.',
    ejemplo: 'Una unidad productiva de queso costeño con formalización laboral.',
    senales: [
      'Se cuentan empleos, ingresos o formalización.',
      'La actividad económica sigue funcionando cuando el proyecto termina.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 9,
    queBusca:
      'Infraestructura que aguante, industria que no contamine e innovación que ' +
      'llegue a la gente.',
    enUnProyecto:
      'Aporta aquí una obra, una tecnología aplicada o una capacidad productiva ' +
      'o de investigación que antes no existía.',
    ejemplo: 'Un puente peatonal que conecta dos veredas separadas por un caño.',
    senales: [
      'Hay obra física, tecnología o capacidad de investigación.',
      'El resultado es un bien que queda y que alguien tendrá que mantener.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 10,
    queBusca:
      'Que la distancia entre quien más tiene y quien menos deje de crecer, ' +
      'dentro del país y entre países.',
    enUnProyecto:
      'Aporta aquí lo que atiende específicamente a un grupo excluido: por ' +
      'ingreso, por origen étnico, por discapacidad, por condición migratoria.',
    ejemplo: 'Rutas de atención para población migrante en Barranquilla.',
    senales: [
      'La población objetivo está definida por una exclusión concreta.',
      'Se compara la situación del grupo con la del resto, no solo consigo misma.',
    ],
    precisionAutomatica: 'baja',
  },
  {
    numero: 11,
    queBusca:
      'Que vivir en una ciudad o en un pueblo sea seguro y asequible, y no a ' +
      'costa de lo que lo rodea.',
    enUnProyecto:
      'Aporta aquí lo que mejora vivienda, movilidad, espacio público, ' +
      'patrimonio o gestión del riesgo en un asentamiento.',
    ejemplo: 'Recuperación de un parque de barrio con drenaje sostenible.',
    senales: [
      'Interviene el espacio donde vive la gente.',
      'Hay riesgo, movilidad, vivienda o espacio público de por medio.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 12,
    queBusca:
      'Producir y consumir sin desperdiciar ni envenenar: menos residuos y más ' +
      'aprovechamiento de lo que ya existe.',
    enUnProyecto:
      'Aporta aquí lo que reduce residuos, los aprovecha, alarga la vida de un ' +
      'producto o cambia un hábito de consumo.',
    ejemplo: 'Compostaje comunitario de residuos de una plaza de mercado.',
    senales: [
      'Se mide en residuos evitados, aprovechados o materiales recuperados.',
      'Cambia un proceso o un hábito, no solo informa sobre él.',
    ],
    precisionAutomatica: 'baja',
  },
  {
    numero: 13,
    queBusca: 'Frenar el cambio climático y prepararse para lo que ya llegó.',
    enUnProyecto:
      'Aporta aquí lo que reduce emisiones o lo que prepara a una comunidad para ' +
      'inundaciones, sequías o calor extremo.',
    ejemplo: 'Un sistema de alerta temprana por inundación en la ribera del río.',
    senales: [
      'Hay mitigación (menos emisiones) o adaptación (menos daño).',
      'El riesgo climático está caracterizado, no mencionado de paso.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 14,
    queBusca:
      'Mares y costas vivos: menos contaminación, pesca que no agote y ' +
      'ecosistemas marinos que puedan recuperarse.',
    enUnProyecto:
      'Aporta aquí lo que cuida manglares, arrecifes, playas o la pesca ' + 'artesanal.',
    ejemplo: 'Restauración de manglar en la Ciénaga Grande de Santa Marta.',
    senales: [
      'El ecosistema intervenido es marino o costero.',
      'Se mide en área recuperada, especies o volumen de pesca.',
    ],
    precisionAutomatica: 'razonable',
  },
  {
    numero: 15,
    queBusca: 'Bosques, suelos y especies de tierra firme que sigan existiendo.',
    enUnProyecto:
      'Aporta aquí lo que restaura un ecosistema terrestre, frena la erosión o ' +
      'protege una especie.',
    ejemplo: 'Reforestación con especies nativas en la cuenca alta del río.',
    senales: [
      'El ecosistema es terrestre: bosque, suelo, humedal continental.',
      'Se mide en hectáreas, cobertura vegetal o especies.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 16,
    queBusca: 'Instituciones que funcionen y rindan cuentas, y convivencia sin ' + 'violencia.',
    enUnProyecto:
      'Aporta aquí lo que mejora la gestión pública, la participación ciudadana, ' +
      'el acceso a la justicia o la convivencia.',
    ejemplo: 'Una veeduría ciudadana para el seguimiento de obras municipales.',
    senales: [
      'Hay una institución, un trámite o un mecanismo de participación de por medio.',
      'Se mide en transparencia, acceso o reducción de conflictos.',
    ],
    precisionAutomatica: 'sin_medir',
  },
  {
    numero: 17,
    queBusca:
      'Que gobiernos, universidades, empresas y comunidades trabajen juntos, ' +
      'con datos y recursos que se compartan de verdad.',
    enUnProyecto:
      'Aporta aquí lo que crea una alianza formal, transfiere capacidades o abre ' +
      'datos que antes no se compartían.',
    ejemplo:
      'Un convenio entre la universidad y la alcaldía para abrir los datos de ' +
      'inversión municipal.',
    senales: [
      'Hay más de una organización con compromisos escritos.',
      'El proyecto deja capacidad o datos instalados fuera de sí mismo.',
    ],
    precisionAutomatica: 'sin_medir',
  },
];

/** La ficha editorial de un ODS, o nula si el catálogo creciera. */
export function fichaEditorialDe(numero: number): FichaEditorialOds | null {
  return CATALOGO_EDITORIAL.find((ficha) => ficha.numero === numero) ?? null;
}

/**
 * El aviso que acompaña a un objetivo donde la clasificación automática acierta
 * menos. Se dice **antes** de vender el análisis, no después de cobrarlo.
 */
export function avisoDePrecision(precision: PrecisionAutomatica): string | null {
  return precision === 'baja'
    ? 'En este objetivo las herramientas automáticas aciertan menos, así que el ' +
        'análisis será más prudente y te dirá cuándo no está seguro.'
    : null;
}
