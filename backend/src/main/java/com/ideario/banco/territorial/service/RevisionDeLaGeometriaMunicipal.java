package com.ideario.banco.territorial.service;

import com.ideario.banco.territorial.config.GeometriaMunicipal;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Comprueba al arrancar que catálogo y geometría municipal digan lo mismo.
 *
 * <p>Hermana de {@link RevisionDeLaGeometriaTerritorial}, con dos diferencias
 * que salen de la escala: allí son ocho departamentos y aquí ciento noventa y
 * siete municipios.
 *
 * <p><strong>Mira en los dos sentidos.</strong> La revisión departamental solo
 * detecta «catálogo sin geometría»; un código que sobra en el archivo y no
 * existe en el catálogo pasa inadvertido, y son polígonos que viajan en el
 * empaquetado sin que nadie los use. Aquí se comprueban las dos direcciones.
 *
 * <p><strong>Y acota lo que registra.</strong> Un {@code String.join} de ciento
 * noventa y siete nombres produce una línea de log de decenas de kilobytes que
 * nadie lee y que en algunos recolectores se trunca por el medio. Se enumeran
 * unos pocos y se da el total.
 *
 * <p>Avisa, no revienta: un desajuste de datos deja la comprobación de
 * contención en silencio para esos municipios —que es su comportamiento seguro—,
 * y tumbar el arranque por eso sería peor que el problema. Lo que sí revienta es
 * el archivo ausente o corrupto, y eso lo hace {@link GeometriaMunicipal}, que
 * es un fallo de empaquetado.
 */
@Component
public class RevisionDeLaGeometriaMunicipal {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RevisionDeLaGeometriaMunicipal.class);

    /** Cuántos se nombran antes de pasar a contarlos. */
    private static final int MAXIMO_ENUMERADO = 10;

    private final JdbcTemplate jdbcTemplate;
    private final GeometriaMunicipal geometria;

    public RevisionDeLaGeometriaMunicipal(
            JdbcTemplate jdbcTemplate, GeometriaMunicipal geometria) {
        this.jdbcTemplate = jdbcTemplate;
        this.geometria = geometria;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void revisar() {
        List<String> catalogo = jdbcTemplate.queryForList(
                "SELECT dane_code FROM municipalities ORDER BY dane_code", String.class);
        Set<String> conGeometria = geometria.codigosConGeometria();

        List<String> sinGeometria = catalogo.stream()
                .filter(codigo -> !conGeometria.contains(codigo))
                .toList();
        List<String> sinCatalogo = conGeometria.stream()
                .filter(codigo -> !catalogo.contains(codigo))
                .sorted()
                .toList();

        if (!sinGeometria.isEmpty()) {
            LOGGER.error("{} municipios del catálogo no tienen polígono y no se les podrá"
                            + " comprobar la coherencia territorial: {}. Hay que regenerar"
                            + " territorial/municipios-caribe.geojson incluyéndolos.",
                    sinGeometria.size(), resumir(sinGeometria));
        }
        if (!sinCatalogo.isEmpty()) {
            LOGGER.warn("{} códigos del archivo de geometría no existen en el catálogo y"
                            + " viajan sin usarse: {}.",
                    sinCatalogo.size(), resumir(sinCatalogo));
        }
        if (sinGeometria.isEmpty() && sinCatalogo.isEmpty()) {
            LOGGER.info("Geometría municipal lista: {} municipios con polígono, "
                    + "coincidiendo exactamente con el catálogo.", geometria.cuantosMunicipios());
        }
    }

    private static String resumir(List<String> codigos) {
        if (codigos.size() <= MAXIMO_ENUMERADO) {
            return String.join(", ", codigos);
        }
        return String.join(", ", codigos.subList(0, MAXIMO_ENUMERADO))
                + " y " + (codigos.size() - MAXIMO_ENUMERADO) + " más";
    }
}
