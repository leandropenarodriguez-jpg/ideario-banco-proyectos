package com.ideario.banco.project.service;

import com.ideario.banco.project.domain.FichaProyecto;
import com.ideario.banco.project.domain.PasoDeBorrador;
import com.ideario.banco.project.domain.UbicacionDeProyecto;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Todo lo que un autor manda en un guardado, en una sola pieza.
 *
 * <p>Está extraído porque la firma del servicio había llegado a seis parámetros
 * sueltos con dos {@code Long} y un {@code boolean} pegados: invertir el grupo y
 * el proyecto al llamar compilaba sin una queja. Con el registro, cada dato
 * tiene nombre en el sitio donde se construye y el compilador vuelve a servir
 * para algo.
 *
 * <p>La identidad —quién guarda y qué proyecto— <strong>no</strong> entra aquí.
 * No es carga útil del cliente sino la autorización de la llamada, y mezclarla
 * con lo que llega por el cuerpo de la petición es la manera de acabar
 * confiando en un identificador que mandó el navegador.
 *
 * @param ficha                contenido editable
 * @param grupoId              procedencia académica; nulo deja la que hubiera
 * @param actualizadoEl        versión que el cliente dice haber leído, para el
 *                             control de concurrencia; obligatorio
 * @param autorizaPublicacion  consentimiento de la sección F
 * @param paso                 marcador de lectura; nulo no mueve el guardado
 * @param ubicaciones          lugares donde se aplica; nulo deja los que
 *                             hubiera, la lista vacía los quita
 */
public record EdicionDeFicha(
        FichaProyecto ficha,
        Long grupoId,
        Instant actualizadoEl,
        boolean autorizaPublicacion,
        PasoDeBorrador paso,
        List<UbicacionDeProyecto> ubicaciones,
        Long tutorId) {

    public EdicionDeFicha {
        Objects.requireNonNull(ficha, "ficha");
        ubicaciones = ubicaciones == null ? null : List.copyOf(ubicaciones);
    }

    public EdicionDeFicha(
            FichaProyecto ficha,
            Long grupoId,
            Instant actualizadoEl,
            boolean autorizaPublicacion,
            PasoDeBorrador paso,
            List<UbicacionDeProyecto> ubicaciones) {
        this(ficha, grupoId, actualizadoEl, autorizaPublicacion, paso, ubicaciones, null);
    }
}
