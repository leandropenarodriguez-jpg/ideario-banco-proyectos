package com.ideario.banco;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.support.IntegracionApiTest;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Toda clave foránea del esquema debe estar cubierta por un índice cuya
 * primera columna sea esa clave (vale el índice propio, el UNIQUE compuesto o
 * la clave primaria). Sin esto, cada borrado o join por la FK escanea la tabla.
 */
class IndicesDeClavesForaneasTest extends IntegracionApiTest {

    @Test
    void todaClaveForaneaTieneUnIndiceQueEmpiezaPorElla() {
        List<Map<String, Object>> clavesForaneas = jdbcTemplate.queryForList("""
                SELECT restriccion.conrelid::regclass::text AS tabla,
                       atributo.attname AS columna
                FROM pg_constraint restriccion
                JOIN pg_attribute atributo
                  ON atributo.attrelid = restriccion.conrelid
                 AND atributo.attnum = restriccion.conkey[1]
                WHERE restriccion.contype = 'f'
                  AND restriccion.connamespace = 'public'::regnamespace
                """);

        Set<String> columnasIndexadas = new HashSet<>(jdbcTemplate.queryForList("""
                SELECT indice.indrelid::regclass::text || '.' || atributo.attname
                FROM pg_index indice
                JOIN pg_attribute atributo
                  ON atributo.attrelid = indice.indrelid
                 AND atributo.attnum = indice.indkey[0]
                """, String.class));

        assertThat(clavesForaneas).isNotEmpty();
        assertThat(clavesForaneas).allSatisfy(claveForanea ->
                assertThat(columnasIndexadas)
                        .as("FK sin índice: %s.%s", claveForanea.get("tabla"), claveForanea.get("columna"))
                        .contains(claveForanea.get("tabla") + "." + claveForanea.get("columna")));
    }
}
