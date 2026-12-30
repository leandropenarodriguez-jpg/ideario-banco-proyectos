package com.ideario.banco.valuechain.repository;

import com.ideario.banco.valuechain.domain.CadenaDeValor;
import com.ideario.banco.valuechain.domain.DatosDeCadenaParaRevision;
import com.ideario.banco.valuechain.domain.TipoDeIndicador;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lee y reemplaza la cadena de valor entera.
 *
 * <p>SQL explícito y no JPA: la cadena se escribe completa y se lee completa,
 * nunca se actualiza un producto suelto. El seguimiento de cambios de un ORM no
 * compraría nada aquí y obligaría a mantener seis entidades con sus relaciones
 * perezosas, que es justo la clase de estructura que después nadie se atreve a
 * tocar.
 *
 * <p><strong>El borrado va en orden inverso a la dependencia</strong> —
 * indicadores, actividades, productos, objetivos, causas hijas, causas padre—
 * porque en este esquema ninguna clave foránea borra en cascada. Es regla del
 * repositorio y aquí se agradece: el orden queda a la vista en el código en vez
 * de escondido en el motor de la base, donde nadie lo revisa hasta que borra
 * algo que no debía.
 */
@Repository
public class CadenaDeValorRepository {

    private static final String LECTURA_PARA_REVISION = """
            WITH proyecto_solicitado(id) AS (VALUES (?::BIGINT))
            SELECT clase, id, nombre, causa_padre_id, causa_id, objetivo_id,
                   producto_id, actividad_id, tipo_indicador, unidad,
                   linea_base, meta, profundidad, position
            FROM (
                SELECT 1 AS orden_de_clase, 'causa' AS clase, causa.id,
                       causa.position, causa.description AS nombre,
                       causa.depth AS profundidad,
                       causa.parent_id AS causa_padre_id,
                       NULL::BIGINT AS causa_id,
                       NULL::BIGINT AS objetivo_id,
                       NULL::BIGINT AS producto_id,
                       NULL::BIGINT AS actividad_id,
                       NULL::VARCHAR AS tipo_indicador,
                       NULL::VARCHAR AS unidad,
                       NULL::NUMERIC AS linea_base,
                       NULL::NUMERIC AS meta
                FROM project_problem_causes causa
                WHERE causa.project_id = (SELECT id FROM proyecto_solicitado)

                UNION ALL

                SELECT 2, 'objetivo', objetivo.id, objetivo.position,
                       objetivo.description, 0::SMALLINT, NULL::BIGINT, objetivo.cause_id,
                       NULL::BIGINT, NULL::BIGINT, NULL::BIGINT,
                       NULL::VARCHAR, NULL::VARCHAR, NULL::NUMERIC, NULL::NUMERIC
                FROM project_specific_objectives objetivo
                WHERE objetivo.project_id = (SELECT id FROM proyecto_solicitado)

                UNION ALL

                SELECT 3, 'producto', producto.id, producto.position,
                       producto.name, 0::SMALLINT, NULL::BIGINT, NULL::BIGINT,
                       producto.specific_objective_id, NULL::BIGINT, NULL::BIGINT,
                       NULL::VARCHAR, NULL::VARCHAR, NULL::NUMERIC, NULL::NUMERIC
                FROM project_products producto
                WHERE producto.project_id = (SELECT id FROM proyecto_solicitado)

                UNION ALL

                SELECT 4, 'actividad', actividad.id, actividad.position,
                       actividad.name, 0::SMALLINT, NULL::BIGINT, NULL::BIGINT, NULL::BIGINT,
                       actividad.product_id, NULL::BIGINT,
                       NULL::VARCHAR, NULL::VARCHAR, NULL::NUMERIC, NULL::NUMERIC
                FROM project_activities actividad
                WHERE actividad.project_id = (SELECT id FROM proyecto_solicitado)

                UNION ALL

                SELECT 5, 'indicador', indicador.id, indicador.position,
                       indicador.name, 0::SMALLINT, NULL::BIGINT, NULL::BIGINT, NULL::BIGINT,
                       indicador.product_id, indicador.activity_id,
                       indicador.indicator_type, indicador.measurement_unit,
                       indicador.baseline, indicador.target
                FROM project_indicators indicador
                WHERE indicador.project_id = (SELECT id FROM proyecto_solicitado)
            ) elemento
            ORDER BY orden_de_clase, profundidad, position, id
            """;

    private final JdbcTemplate jdbcTemplate;

    public CadenaDeValorRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public CadenaDeValor leerDe(Long proyectoId) {
        List<Map<String, Object>> causas = jdbcTemplate.queryForList("""
                SELECT id, parent_id, description FROM project_problem_causes
                WHERE project_id = ? ORDER BY depth, position, id
                """, proyectoId);
        List<Map<String, Object>> efectos = jdbcTemplate.queryForList("""
                SELECT id, parent_id, description FROM project_problem_effects
                WHERE project_id = ? ORDER BY depth, position, id
                """, proyectoId);
        List<Map<String, Object>> objetivos = jdbcTemplate.queryForList("""
                SELECT id, cause_id, description FROM project_specific_objectives
                WHERE project_id = ? ORDER BY position, id
                """, proyectoId);
        List<Map<String, Object>> productos = jdbcTemplate.queryForList("""
                SELECT id, specific_objective_id, name, description FROM project_products
                WHERE project_id = ? ORDER BY position, id
                """, proyectoId);
        List<Map<String, Object>> actividades = jdbcTemplate.queryForList("""
                SELECT id, product_id, name, description FROM project_activities
                WHERE project_id = ? ORDER BY position, id
                """, proyectoId);
        List<Map<String, Object>> indicadores = jdbcTemplate.queryForList("""
                SELECT indicator_type, product_id, activity_id, name, measurement_unit,
                       baseline, target, formula, verification_source,
                       is_cumulative, is_main
                FROM project_indicators
                WHERE project_id = ? ORDER BY position, id
                """, proyectoId);

        // Al salir se vuelve a la referencia por índice, que es la forma que
        // entiende el dominio: los identificadores de base no salen del
        // repositorio, así que un cliente no puede citarlos ni depender de ellos.
        Map<Long, Integer> indiceDeCausa = indexar(causas);
        Map<Long, Integer> indiceDeEfecto = indexar(efectos);
        Map<Long, Integer> indiceDeObjetivo = indexar(objetivos);
        Map<Long, Integer> indiceDeProducto = indexar(productos);
        Map<Long, Integer> indiceDeActividad = indexar(actividades);

        return new CadenaDeValor(
                causas.stream().map(fila -> new CadenaDeValor.Causa(
                        (String) fila.get("description"),
                        indiceDeCausa.get(idOpcional(fila.get("parent_id"))))).toList(),
                efectos.stream().map(fila -> new CadenaDeValor.Efecto(
                        (String) fila.get("description"),
                        indiceDeEfecto.get(idOpcional(fila.get("parent_id"))))).toList(),
                objetivos.stream().map(fila -> new CadenaDeValor.ObjetivoEspecifico(
                        (String) fila.get("description"),
                        indiceDeCausa.get(idOpcional(fila.get("cause_id"))))).toList(),
                productos.stream().map(fila -> new CadenaDeValor.Producto(
                        (String) fila.get("name"),
                        (String) fila.get("description"),
                        indiceDeObjetivo.get(idOpcional(
                                fila.get("specific_objective_id"))))).toList(),
                actividades.stream().map(fila -> new CadenaDeValor.Actividad(
                        (String) fila.get("name"),
                        (String) fila.get("description"),
                        indiceDeProducto.get(idOpcional(fila.get("product_id"))))).toList(),
                indicadores.stream().map(fila -> indicadorDe(
                        fila, indiceDeProducto, indiceDeActividad)).toList());
    }

    /**
     * Obtiene en un viaje todos los escalares que necesita una revisión.
     *
     * <p>Reconstruye los mismos índices que {@link #leerDe(Long)}. Esos son los
     * localizadores que el cliente ya recibe; los IDs internos desaparecerían
     * en el siguiente reemplazo de la cadena y no serían navegables.
     */
    public DatosDeCadenaParaRevision leerParaRevision(Long proyectoId) {
        List<FilaDeRevision> filas = jdbcTemplate.query(
                LECTURA_PARA_REVISION,
                sentencia -> sentencia.setLong(1, proyectoId),
                CadenaDeValorRepository::filaDeRevision);

        List<FilaDeRevision> causas = deClase(filas, "causa");
        List<FilaDeRevision> objetivos = deClase(filas, "objetivo");
        List<FilaDeRevision> productos = deClase(filas, "producto");
        List<FilaDeRevision> actividades = deClase(filas, "actividad");
        List<FilaDeRevision> indicadores = deClase(filas, "indicador");
        Map<Long, Integer> indiceDeCausa = indexarFilas(causas);
        Map<Long, Integer> indiceDeObjetivo = indexarFilas(objetivos);
        Map<Long, Integer> indiceDeProducto = indexarFilas(productos);
        Map<Long, Integer> indiceDeActividad = indexarFilas(actividades);

        return new DatosDeCadenaParaRevision(
                porIndice(causas, (indice, fila) -> new DatosDeCadenaParaRevision.Causa(
                        indice, fila.nombre(), indiceDeCausa.get(fila.causaPadreId()))),
                porIndice(objetivos, (indice, fila) -> new DatosDeCadenaParaRevision.Objetivo(
                        indice, fila.nombre(), indiceDeCausa.get(fila.causaId()))),
                porIndice(productos, (indice, fila) -> new DatosDeCadenaParaRevision.Producto(
                        indice, fila.nombre(), indiceDeObjetivo.get(fila.objetivoId()))),
                porIndice(actividades, (indice, fila) -> new DatosDeCadenaParaRevision.Actividad(
                        indice, fila.nombre(), indiceDeProducto.get(fila.productoId()))),
                porIndice(indicadores, (indice, fila) -> new DatosDeCadenaParaRevision.Indicador(
                        indice,
                        fila.tipoDeIndicador(),
                        fila.nombre(),
                        indiceDeProducto.get(fila.productoId()),
                        indiceDeActividad.get(fila.actividadId()),
                        fila.unidad(),
                        fila.lineaBase(),
                        fila.meta())));
    }

    private static FilaDeRevision filaDeRevision(ResultSet fila, int numero) throws SQLException {
        String tipo = fila.getString("tipo_indicador");
        return new FilaDeRevision(
                fila.getString("clase"),
                fila.getLong("id"),
                fila.getString("nombre"),
                idOpcional(fila, "causa_padre_id"),
                idOpcional(fila, "causa_id"),
                idOpcional(fila, "objetivo_id"),
                idOpcional(fila, "producto_id"),
                idOpcional(fila, "actividad_id"),
                tipo == null ? null : TipoDeIndicador.desdeValorPersistido(tipo),
                fila.getString("unidad"),
                fila.getBigDecimal("linea_base"),
                fila.getBigDecimal("meta"));
    }

    private static List<FilaDeRevision> deClase(
            List<FilaDeRevision> filas, String clase) {
        return filas.stream().filter(fila -> fila.clase().equals(clase)).toList();
    }

    private static Map<Long, Integer> indexarFilas(List<FilaDeRevision> filas) {
        Map<Long, Integer> indices = new HashMap<>();
        for (int indice = 0; indice < filas.size(); indice++) {
            indices.put(filas.get(indice).id(), indice);
        }
        return indices;
    }

    private static <T> List<T> porIndice(
            List<FilaDeRevision> filas, FabricaIndexada<T> fabrica) {
        List<T> resultado = new ArrayList<>(filas.size());
        for (int indice = 0; indice < filas.size(); indice++) {
            resultado.add(fabrica.crear(indice, filas.get(indice)));
        }
        return List.copyOf(resultado);
    }

    private static Long idOpcional(ResultSet fila, String columna) throws SQLException {
        long valor = fila.getLong(columna);
        return fila.wasNull() ? null : valor;
    }

    private record FilaDeRevision(
            String clase,
            Long id,
            String nombre,
            Long causaPadreId,
            Long causaId,
            Long objetivoId,
            Long productoId,
            Long actividadId,
            TipoDeIndicador tipoDeIndicador,
            String unidad,
            BigDecimal lineaBase,
            BigDecimal meta) {
    }

    @FunctionalInterface
    private interface FabricaIndexada<T> {
        T crear(int indice, FilaDeRevision fila);
    }

    /**
     * Sustituye la cadena entera.
     *
     * <p>Borra y vuelve a escribir en vez de intentar conciliar elemento a
     * elemento. Conciliar exigiría que el cliente mandara identificadores
     * estables, y con ellos llegaría la pregunta de qué hacer con uno que no
     * reconoce: o se ignora —y el autor pierde un cambio sin enterarse— o se
     * rechaza el envío entero por un identificador que él nunca vio.
     *
     * <p>Quien llama tiene que estar dentro de una transacción y haber tomado ya
     * el cerrojo del proyecto.
     */
    public void reemplazar(Long proyectoId, CadenaDeValor cadena) {
        borrarTodo(proyectoId);

        List<Long> idsDeCausas = insertarArbol(
                "project_problem_causes", proyectoId,
                cadena.causas().stream()
                        .map(causa -> new NodoDelArbol(
                                causa.descripcion(), causa.indiceDelPadre(),
                                causa.profundidad()))
                        .toList());

        insertarArbol("project_problem_effects", proyectoId,
                cadena.efectos().stream()
                        .map(efecto -> new NodoDelArbol(
                                efecto.descripcion(), efecto.indiceDelPadre(),
                                efecto.profundidad()))
                        .toList());

        List<Long> idsDeObjetivos = new ArrayList<>();
        for (int i = 0; i < cadena.objetivos().size(); i++) {
            CadenaDeValor.ObjetivoEspecifico objetivo = cadena.objetivos().get(i);
            idsDeObjetivos.add(jdbcTemplate.queryForObject("""
                    INSERT INTO project_specific_objectives
                        (project_id, cause_id, description, position)
                    VALUES (?, ?, ?, ?) RETURNING id
                    """, Long.class, proyectoId,
                    referencia(idsDeCausas, objetivo.indiceDeLaCausa()),
                    objetivo.descripcion(), (short) i));
        }

        List<Long> idsDeProductos = new ArrayList<>();
        for (int i = 0; i < cadena.productos().size(); i++) {
            CadenaDeValor.Producto producto = cadena.productos().get(i);
            idsDeProductos.add(jdbcTemplate.queryForObject("""
                    INSERT INTO project_products
                        (project_id, specific_objective_id, name, description, position)
                    VALUES (?, ?, ?, ?, ?) RETURNING id
                    """, Long.class, proyectoId,
                    idsDeObjetivos.get(producto.indiceDelObjetivo()),
                    producto.nombre(), producto.descripcion(), (short) i));
        }

        List<Long> idsDeActividades = new ArrayList<>();
        for (int i = 0; i < cadena.actividades().size(); i++) {
            CadenaDeValor.Actividad actividad = cadena.actividades().get(i);
            idsDeActividades.add(jdbcTemplate.queryForObject("""
                    INSERT INTO project_activities
                        (project_id, product_id, name, description, position)
                    VALUES (?, ?, ?, ?, ?) RETURNING id
                    """, Long.class, proyectoId,
                    idsDeProductos.get(actividad.indiceDelProducto()),
                    actividad.nombre(), actividad.descripcion(), (short) i));
        }

        for (int i = 0; i < cadena.indicadores().size(); i++) {
            CadenaDeValor.Indicador indicador = cadena.indicadores().get(i);
            boolean deProducto = indicador.tipo().cuelgaDeProducto();

            jdbcTemplate.update("""
                    INSERT INTO project_indicators
                        (project_id, product_id, activity_id, indicator_type, name,
                         measurement_unit, baseline, target, formula, verification_source,
                         is_cumulative, is_main, position)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, proyectoId,
                    deProducto ? idsDeProductos.get(indicador.indiceDelPadre()) : null,
                    deProducto ? null : idsDeActividades.get(indicador.indiceDelPadre()),
                    indicador.tipo().valorPersistido(), indicador.nombre(),
                    indicador.unidad(), indicador.lineaBase(), indicador.meta(),
                    indicador.formula(), indicador.fuenteDeVerificacion(),
                    indicador.acumulativo(), indicador.principal(), (short) i);
        }
    }

    /** Orden inverso a la dependencia. Ninguna clave foránea borra en cascada. */
    private void borrarTodo(Long proyectoId) {
        jdbcTemplate.update("DELETE FROM project_indicators WHERE project_id = ?", proyectoId);
        jdbcTemplate.update("DELETE FROM project_activities WHERE project_id = ?", proyectoId);
        jdbcTemplate.update("DELETE FROM project_products WHERE project_id = ?", proyectoId);
        jdbcTemplate.update(
                "DELETE FROM project_specific_objectives WHERE project_id = ?", proyectoId);
        // Las hijas antes que las padre, o la clave foránea del propio árbol lo
        // impide.
        jdbcTemplate.update(
                "DELETE FROM project_problem_causes WHERE project_id = ? AND depth = 2",
                proyectoId);
        jdbcTemplate.update(
                "DELETE FROM project_problem_causes WHERE project_id = ?", proyectoId);
        jdbcTemplate.update(
                "DELETE FROM project_problem_effects WHERE project_id = ? AND depth = 2",
                proyectoId);
        jdbcTemplate.update(
                "DELETE FROM project_problem_effects WHERE project_id = ?", proyectoId);
    }

    /**
     * Inserta un árbol de dos niveles: primero los padres, y solo entonces los
     * hijos, que ya pueden citar un identificador que existe.
     */
    private List<Long> insertarArbol(String tabla, Long proyectoId, List<NodoDelArbol> nodos) {
        Long[] ids = new Long[nodos.size()];
        String sql = "INSERT INTO " + tabla
                + " (project_id, parent_id, depth, description, position)"
                + " VALUES (?, ?, ?, ?, ?) RETURNING id";

        for (int nivel = 1; nivel <= 2; nivel++) {
            for (int i = 0; i < nodos.size(); i++) {
                NodoDelArbol nodo = nodos.get(i);
                if (nodo.profundidad() != nivel) {
                    continue;
                }
                ids[i] = jdbcTemplate.queryForObject(sql, Long.class,
                        proyectoId,
                        nodo.indiceDelPadre() == null ? null : ids[nodo.indiceDelPadre()],
                        nodo.profundidad(), nodo.descripcion(), (short) i);
            }
        }
        return List.of(ids);
    }

    private static Long referencia(List<Long> ids, Integer indice) {
        return indice == null ? null : ids.get(indice);
    }

    private static Long idOpcional(Object valor) {
        return valor == null ? null : ((Number) valor).longValue();
    }

    private static Map<Long, Integer> indexar(List<Map<String, Object>> filas) {
        Map<Long, Integer> porId = new HashMap<>();
        for (int i = 0; i < filas.size(); i++) {
            porId.put(((Number) filas.get(i).get("id")).longValue(), i);
        }
        return porId;
    }

    private static CadenaDeValor.Indicador indicadorDe(
            Map<String, Object> fila,
            Map<Long, Integer> indiceDeProducto,
            Map<Long, Integer> indiceDeActividad) {

        TipoDeIndicador tipo = TipoDeIndicador.desdeValorPersistido(
                (String) fila.get("indicator_type"));

        Integer padre = tipo.cuelgaDeProducto()
                ? indiceDeProducto.get(idOpcional(fila.get("product_id")))
                : indiceDeActividad.get(idOpcional(fila.get("activity_id")));

        return new CadenaDeValor.Indicador(
                tipo, padre,
                (String) fila.get("name"),
                (String) fila.get("measurement_unit"),
                (BigDecimal) fila.get("baseline"),
                (BigDecimal) fila.get("target"),
                (String) fila.get("formula"),
                (String) fila.get("verification_source"),
                Boolean.TRUE.equals(fila.get("is_cumulative")),
                Boolean.TRUE.equals(fila.get("is_main")));
    }

    /** Forma común de causas y efectos mientras se insertan. */
    private record NodoDelArbol(String descripcion, Integer indiceDelPadre, short profundidad) {
    }

    /**
     * Marca el proyecto como «ya declaró cadena», si no lo estaba.
     *
     * <p>Solo la primera vez: la fecha responde «¿este proyecto es anterior al
     * modelo?», no «¿cuándo se tocó por última vez?». Refrescarla en cada
     * guardado la convertiría en otra columna de auditoría, que ya existe.
     */
    public void marcarCadenaDeclarada(Long proyectoId) {
        jdbcTemplate.update("""
                UPDATE projects SET value_chain_declared_at = CURRENT_TIMESTAMP
                WHERE id = ? AND value_chain_declared_at IS NULL
                """, proyectoId);
    }
}
