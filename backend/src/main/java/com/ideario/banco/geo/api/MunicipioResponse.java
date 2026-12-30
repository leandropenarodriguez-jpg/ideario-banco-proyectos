package com.ideario.banco.geo.api;

import com.ideario.banco.geo.domain.MunicipalityEntity;
import java.math.BigDecimal;

/**
 * Municipio para catálogos y selectores.
 *
 * <p>Lleva el centroide DANE porque el paso del mapa lo necesita para encuadrar
 * la vista sobre el municipio elegido antes de que el autor coloque su punto.
 * Sin él, el autor abriría el mapa sobre el país entero y tendría que buscar su
 * territorio a mano cada vez. No es un dato sensible —es la posición oficial de
 * una cabecera municipal, publicada por el DANE— y ya viajaba en las respuestas
 * del mapa territorial.
 *
 * <p><strong>Siempre viene</strong>. La columna es {@code NOT NULL} desde la V1
 * y la entidad lo declara igual, porque todo municipio del DIVIPOLA tiene
 * cabecera y el DANE publica su coordenada. Este javadoc decía lo contrario
 * —«el catálogo admite municipios sin coordenada»— y era falso: había código
 * escribiendo guardas que no se disparaban nunca y, del otro lado,
 * {@code RellenoDelIndiceHexagonal} desreferenciando sin comprobar. Si algún día
 * se relaja la columna, hay que revisar ese oyente de arranque antes: un nulo
 * ahí no degrada nada, tumba el arranque entero.
 */
public record MunicipioResponse(
        String id, String nombre, String codigoDane, BigDecimal latitud, BigDecimal longitud) {

    public static MunicipioResponse de(MunicipalityEntity municipio) {
        return new MunicipioResponse(
                String.valueOf(municipio.getId()),
                municipio.getName(),
                municipio.getDaneCode(),
                municipio.getLatitude(),
                municipio.getLongitude());
    }
}
