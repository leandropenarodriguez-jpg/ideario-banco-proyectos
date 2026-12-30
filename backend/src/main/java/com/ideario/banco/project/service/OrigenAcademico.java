package com.ideario.banco.project.service;

/**
 * De dónde sale el proyecto, en los cuatro niveles de la taxonomía académica.
 *
 * <p>No es lo mismo que la zona. La zona dice <em>dónde se aplica</em> el
 * proyecto —sale del municipio que declara su ficha— y el origen dice <em>de qué
 * grupo académico salió</em>, subiendo por asignatura, facultad y entidad. Un
 * proyecto de la Universidad del Magdalena puede aplicarse en La Guajira, y los
 * dos anclajes son ciertos a la vez. Confundirlos haría que el filtro de zona
 * dejara de encontrar proyectos que sí se aplican allí.
 *
 * <p><strong>Por qué agrupado y no cuatro campos sueltos en el filtro.</strong>
 * Serían cuatro {@code Long} seguidos junto a los que ya hay, y el compilador no
 * distingue un identificador de facultad de uno de categoría. Agrupados, cruzar
 * dos exige equivocarse dentro de este registro, donde los nombres están a la
 * vista.
 *
 * <p><strong>Sobre combinar niveles.</strong> El cliente manda solo el nivel más
 * fino que eligió, igual que con la zona. Si mandara varios, se aplican todos
 * como condiciones que se suman: una facultad que no cuelga de la entidad
 * indicada devuelve cero proyectos, que es la respuesta correcta a una pregunta
 * imposible, y no un error del servidor.
 *
 * @param entidadId    universidad o entidad asociada al proyecto
 * @param facultadId   facultad dentro de esa entidad
 * @param asignaturaId asignatura dentro de esa facultad
 * @param grupoId      grupo concreto, el nivel al que se ancla el proyecto
 */
public record OrigenAcademico(Long entidadId, Long facultadId, Long asignaturaId, Long grupoId) {

    private static final OrigenAcademico CUALQUIERA = new OrigenAcademico(null, null, null, null);

    /** Sin recorte académico. */
    public static OrigenAcademico cualquiera() {
        return CUALQUIERA;
    }

    public boolean vacio() {
        return entidadId == null && facultadId == null && asignaturaId == null && grupoId == null;
    }
}
