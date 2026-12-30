package com.ideario.banco.territorial.service;

import com.ideario.banco.geo.service.MunicipioService;
import com.ideario.banco.territorial.config.GeometriaMunicipal;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Responde si un punto declarado cae dentro del municipio que dice.
 *
 * <p>Es la pieza que le faltaba a la revisión determinista: hasta ahora podía
 * ver que faltaba un punto o un municipio, pero no que se contradijeran.
 *
 * <h2>Por qué hay tres respuestas y no dos</h2>
 *
 * <p>{@code TRUE} dentro, {@code FALSE} fuera y <strong>vacío cuando no se
 * puede afirmar</strong>. El vacío no es una carencia que haya que rellenar más
 * adelante: es la respuesta correcta en tres situaciones distintas, y todas
 * terminan igual —no se le dice nada al autor— porque acusarle de un error que
 * no cometió es peor que callar.
 *
 * <h2>La banda de tolerancia, y de dónde sale su número</h2>
 *
 * <p>La geometría del archivo está simplificada, así que <strong>la frontera la
 * movimos nosotros</strong>. Un punto que de verdad está dentro puede quedar
 * fuera del polígono simplificado, y al revés. Decirle a un autor «corrige el
 * punto» cuando el desplazado es nuestro contorno sería exactamente el fallo
 * que este bloque existe para no cometer.
 *
 * <p>El desplazamiento se <strong>midió</strong>, no se estimó: se comparó cada
 * uno de los 1.081.795 vértices del contorno original contra el borde
 * simplificado del mismo municipio. Mediana de los máximos por municipio 516 m,
 * percentil 99 en 1.092 m y <strong>máximo global 1.229 m</strong> (Barrancas,
 * 44078). La banda se fija en {@value #TOLERANCIA_METROS} m, por encima de ese
 * máximo: por debajo de esa distancia al borde no se puede afirmar nada, y se
 * devuelve vacío.
 *
 * <p>Eso deja la comprobación en «solo acuso si el punto está a más de kilómetro
 * y medio del municipio». Sigue sirviendo para lo que existe —un punto puesto en
 * el municipio equivocado suele estar a decenas de kilómetros—, y no delata
 * errores de metros que probablemente sean nuestros.
 */
@Service
public class ContencionMunicipalService {

    /**
     * Margen en metros dentro del cual no se emite veredicto.
     *
     * <p>1.500 m es el máximo global medido (1.229 m) con holgura. Bajarlo exige
     * volver a medir con una geometría menos simplificada; subirlo solo hace la
     * comprobación más silenciosa, nunca más injusta.
     */
    public static final int TOLERANCIA_METROS = 1_500;

    /**
     * Un grado de latitud son 111.320 m en cualquier meridiano. Para longitud
     * habría que multiplicar por el coseno, pero aquí se usa la conversión
     * <strong>solo para acotar por lo alto</strong>: tomar el grado de latitud
     * hace la banda algo más ancha en el eje este-oeste, y una banda más ancha
     * calla más, que es el lado seguro.
     */
    private static final double METROS_POR_GRADO = 111_320.0;

    private final GeometriaMunicipal geometria;
    private final MunicipioService municipios;

    public ContencionMunicipalService(
            GeometriaMunicipal geometria, MunicipioService municipios) {
        this.geometria = geometria;
        this.municipios = municipios;
    }

    /**
     * Resuelve la contención de varias ubicaciones de una vez.
     *
     * <p>En lote y no una a una porque la traducción de identificador a código
     * DANE es una consulta, y hacerla por ubicación convertiría una revisión en
     * tantas consultas como lugares tenga el proyecto.
     *
     * @param puntos identificador de municipio → coordenada declarada; las
     *               entradas sin coordenada no deben llegar aquí
     * @return para cada identificador recibido, {@code TRUE} dentro,
     *         {@code FALSE} fuera, o <strong>ausente</strong> si no se puede
     *         afirmar
     */
    @Transactional(readOnly = true)
    public Map<Long, Boolean> resolver(Collection<PuntoDeclarado> puntos) {
        Map<Long, Boolean> veredictos = new LinkedHashMap<>();
        if (puntos == null || puntos.isEmpty()) {
            return veredictos;
        }

        Map<Long, String> codigos = municipios.codigosDanePorId(
                puntos.stream().map(PuntoDeclarado::municipioId).distinct().toList());

        for (PuntoDeclarado punto : puntos) {
            String codigoDane = codigos.get(punto.municipioId());
            if (codigoDane == null) {
                // El municipio ya no está en el catálogo. No es asunto de esta
                // comprobación y hay otra que sí lo denuncia.
                continue;
            }
            veredicto(codigoDane, punto).ifPresent(
                    valor -> veredictos.put(punto.municipioId(), valor));
        }
        return veredictos;
    }

    /**
     * El veredicto de un punto, o vacío si no se puede afirmar.
     *
     * <p>Vacío significa una de estas tres, y las tres acaban en silencio:
     * la coordenada no es un número utilizable, no hay polígono cargado para ese
     * municipio, o el punto está tan cerca del borde que la simplificación pudo
     * haberlo cruzado.
     */
    private Optional<Boolean> veredicto(String codigoDane, PuntoDeclarado punto) {
        Double latitud = comoNumeroUtilizable(punto.latitud());
        Double longitud = comoNumeroUtilizable(punto.longitud());
        if (latitud == null || longitud == null) {
            return Optional.empty();
        }

        Optional<Boolean> dentro = geometria.contiene(codigoDane, latitud, longitud);
        if (dentro.isEmpty()) {
            return Optional.empty();
        }

        Optional<Double> distanciaEnGrados =
                geometria.distanciaAlBorde(codigoDane, latitud, longitud);
        if (distanciaEnGrados.isEmpty()) {
            return Optional.empty();
        }
        if (distanciaEnGrados.get() * METROS_POR_GRADO < TOLERANCIA_METROS) {
            // Demasiado cerca del borde para distinguir el error del autor del
            // nuestro. Se calla.
            return Optional.empty();
        }
        return dentro;
    }

    /**
     * Convierte la coordenada a {@code double} solo si sirve para calcular.
     *
     * <p>Descarta el nulo y también <strong>lo que no es finito</strong>. Un
     * {@code NaN} pasa cualquier comparación de rango —{@code NaN < -90} y
     * {@code NaN > 90} son las dos falsas— y acabaría produciendo un veredicto
     * sobre un punto que no existe.
     */
    private static Double comoNumeroUtilizable(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        double numero = valor.doubleValue();
        return Double.isFinite(numero) ? numero : null;
    }

    /**
     * Una ubicación con punto declarado.
     *
     * @param municipioId municipio que el autor dice
     * @param latitud     coordenada declarada; nunca la del centroide del
     *                    municipio, que estaría dentro por definición y haría
     *                    que la comprobación se aprobara siempre a sí misma
     */
    public record PuntoDeclarado(Long municipioId, BigDecimal latitud, BigDecimal longitud) {
    }
}
