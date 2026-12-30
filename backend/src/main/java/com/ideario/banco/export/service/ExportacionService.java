package com.ideario.banco.export.service;

import com.ideario.banco.export.repository.ExportacionRepository;
import com.ideario.banco.export.repository.ExportacionRepository.FilaExportable;
import com.ideario.banco.export.repository.FiltroDeExportacion;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exportación del listado de administración a CSV (RF-025). */
@Service
public class ExportacionService {

    /**
     * Excel en español no interpreta UTF-8 sin marca de orden de bytes: sin
     * ella, «Ingeniería» se abre corrupto y el cliente concluye, con razón, que
     * la exportación está rota.
     */
    private static final byte[] MARCA_DE_ORDEN = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    /** Por el mismo motivo el separador es `;`: es el que espera esa configuración regional. */
    private static final char SEPARADOR = ';';

    private static final int FILAS_POR_PAGINA = 500;

    private static final List<String> CABECERA = List.of(
            "Código", "Título", "Estado", "Categoría", "Tipo", "Departamento", "Municipio",
            "Universidad", "Facultad", "Grupo", "Autor principal", "Año", "Creado", "Recibido");

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);

    private final ExportacionRepository exportacionRepository;
    private final JdbcTemplate jdbcTemplate;

    public ExportacionService(
            ExportacionRepository exportacionRepository, JdbcTemplate jdbcTemplate) {
        this.exportacionRepository = exportacionRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Escribe el CSV directamente en la respuesta, página a página.
     *
     * @return cuántas filas se exportaron, para dejarlo en el registro
     */
    public int escribir(OutputStream salida, FiltroDeExportacion filtro) throws IOException {
        salida.write(MARCA_DE_ORDEN);

        // El Writer no se cierra aquí: cerrarlo cerraría la respuesta antes de
        // que el contenedor termine de servirla. Se vacía y se deja.
        Writer escritor = new BufferedWriter(new OutputStreamWriter(salida, StandardCharsets.UTF_8));
        escribirFila(escritor, CABECERA);

        int exportadas = 0;
        List<FilaExportable> pagina;
        do {
            pagina = exportacionRepository.pagina(filtro, FILAS_POR_PAGINA, exportadas);
            for (FilaExportable fila : pagina) {
                escribirFila(escritor, comoColumnas(fila));
            }
            exportadas += pagina.size();
            escritor.flush();
        } while (pagina.size() == FILAS_POR_PAGINA);

        escritor.flush();
        return exportadas;
    }

    /**
     * Una exportación es un volcado de datos personales: queda constancia de
     * quién la pidió, con qué filtros y cuántas filas se llevó.
     */
    @Transactional
    public void registrar(Long administradorId, FiltroDeExportacion filtro, int filas) {
        jdbcTemplate.update("""
                INSERT INTO export_audit_log (actor_id, action, detail, row_count)
                VALUES (?, 'exportacion_csv', ?, ?)
                """, administradorId, filtro.descripcion(), filas);
    }

    private static List<String> comoColumnas(FilaExportable fila) {
        return java.util.Arrays.asList(
                fila.codigo(),
                fila.titulo(),
                fila.estado(),
                fila.categoria(),
                fila.tipo(),
                fila.departamento(),
                fila.municipio(),
                fila.universidad(),
                fila.facultad(),
                fila.grupo(),
                fila.autor(),
                fila.ano() == null ? null : String.valueOf(fila.ano()),
                fecha(fila.creadoEl()),
                fecha(fila.recibidoEl()));
    }

    private static void escribirFila(Writer escritor, List<String> columnas) throws IOException {
        StringBuilder linea = new StringBuilder();
        for (int i = 0; i < columnas.size(); i++) {
            if (i > 0) {
                linea.append(SEPARADOR);
            }
            linea.append(CampoCsv.escapar(columnas.get(i)));
        }
        escritor.write(linea.append("\r\n").toString());
    }

    private static String fecha(Instant instante) {
        return instante == null ? "" : FECHA.format(instante);
    }
}
