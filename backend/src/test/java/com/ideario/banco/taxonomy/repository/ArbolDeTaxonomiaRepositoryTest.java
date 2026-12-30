package com.ideario.banco.taxonomy.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.support.IntegracionApiTest;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.postgresql.Driver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

/**
 * El árbol completo debe resolverse sin N+1. No se verifica «a ojo»: se cuenta
 * cada {@code prepareStatement} contra una conexión propia al mismo Postgres.
 */
class ArbolDeTaxonomiaRepositoryTest extends IntegracionApiTest {

    @Test
    void elArbolCompletoSeResuelveEnUnaSolaSentencia() {
        datos.limpiar();
        sembrarUnArbolMinimo();

        ContadorDeSentencias contador = new ContadorDeSentencias();
        ArbolDeTaxonomiaRepository repositorio =
                new ArbolDeTaxonomiaRepository(new JdbcTemplate(contador));

        List<ArbolDeTaxonomiaRepository.FilaDelArbol> filas = repositorio.filas(false);

        assertThat(filas).hasSize(3);
        assertThat(contador.sentenciasPreparadas.get()).isEqualTo(1);
    }

    private void sembrarUnArbolMinimo() {
        Long municipioId = jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = '47001'", Long.class);
        Long universidadId = jdbcTemplate.queryForObject("""
                INSERT INTO universities (municipality_id, name, acronym)
                VALUES (?, 'Universidad del Magdalena', 'UNIMAGDALENA') RETURNING id
                """, Long.class, municipioId);
        Long facultadId = jdbcTemplate.queryForObject("""
                INSERT INTO faculties (university_id, name, code)
                VALUES (?, 'Facultad de Ingeniería', 'ING') RETURNING id
                """, Long.class, universidadId);
        Long asignaturaId = jdbcTemplate.queryForObject("""
                INSERT INTO subjects (faculty_id, name, code)
                VALUES (?, 'Proyecto de Grado I', 'ING-401') RETURNING id
                """, Long.class, facultadId);
        jdbcTemplate.update("""
                INSERT INTO academic_groups (subject_id, name, code, term)
                VALUES (?, 'Grupo 1', 'G1', '2026-1'), (?, 'Grupo 2', 'G2', '2026-1'),
                       (?, 'Grupo 1', 'G1', '2025-2')
                """, asignaturaId, asignaturaId, asignaturaId);
    }

    /** Fuente de datos propia que cuenta las sentencias preparadas. */
    private static final class ContadorDeSentencias extends DelegatingDataSource {

        private final AtomicInteger sentenciasPreparadas = new AtomicInteger();

        private ContadorDeSentencias() {
            super(new SimpleDriverDataSource(
                    new Driver(), POSTGRES.getJdbcUrl(),
                    POSTGRES.getUsername(), POSTGRES.getPassword()));
        }

        @Override
        public Connection getConnection() throws java.sql.SQLException {
            Connection real = super.getConnection();
            return (Connection) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] {Connection.class},
                    (objeto, metodo, argumentos) -> {
                        if ("prepareStatement".equals(metodo.getName())) {
                            sentenciasPreparadas.incrementAndGet();
                        }
                        return metodo.invoke(real, argumentos);
                    });
        }
    }
}
