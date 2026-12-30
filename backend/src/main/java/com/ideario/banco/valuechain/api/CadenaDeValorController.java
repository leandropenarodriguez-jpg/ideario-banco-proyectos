package com.ideario.banco.valuechain.api;

import com.ideario.banco.shared.error.SolicitudInvalidaException;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import com.ideario.banco.valuechain.api.DtosDeCadenaDeValor.CadenaRequest;
import com.ideario.banco.valuechain.api.DtosDeCadenaDeValor.CadenaResponse;
import com.ideario.banco.valuechain.domain.CadenaDeValor;
import com.ideario.banco.valuechain.service.CadenaDeValorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * La cadena de valor de un proyecto.
 *
 * <p><strong>Se reemplaza entera, no elemento a elemento.</strong> Con endpoints
 * granulares existe el estado intermedio en que un producto ya no tiene objetivo
 * padre porque el autor lo borró y todavía no ha guardado el siguiente, y ese
 * estado no significa nada: no se puede ni pintar ni verificar. Con un reemplazo
 * transaccional, o está la cadena nueva entera o sigue estando la anterior.
 *
 * <p>Proyecto ajeno responde <strong>404, nunca 403</strong>.
 */
@Tag(name = "Cadena de valor")
@RestController
public class CadenaDeValorController {

    private final CadenaDeValorService cadenas;

    public CadenaDeValorController(CadenaDeValorService cadenas) {
        this.cadenas = cadenas;
    }

    @Operation(summary = "La cadena de valor MGA del proyecto: causas, efectos, "
            + "objetivos, productos, actividades e indicadores.")
    @GetMapping("/api/v1/proyectos/{id}/cadena-de-valor")
    public CadenaResponse consultar(@PathVariable Long id) {
        return CadenaResponse.de(cadenas.leer(id, UsuarioAutenticado.idActual()));
    }

    /**
     * Sustituye la cadena entera.
     *
     * <p>Un cuerpo con referencias rotas —un producto que cuelga de un objetivo
     * que no viene en el envío— se rechaza <strong>completo y antes de tocar la
     * base</strong>. Escribir la mitad y fallar dejaría al autor con un proyecto
     * en un estado que él no pidió y que no sabría deshacer.
     */
    @Operation(summary = "Reemplaza la cadena de valor completa. Solo el autor, y "
            + "solo mientras el proyecto sea editable.")
    @PutMapping("/api/v1/proyectos/{id}/cadena-de-valor")
    public CadenaResponse reemplazar(
            @PathVariable Long id, @Valid @RequestBody CadenaRequest peticion) {

        return CadenaResponse.de(cadenas.reemplazar(
                id, UsuarioAutenticado.idActual(), aDominio(peticion)));
    }

    /**
     * Las invariantes del dominio hablan en el idioma del autor —«el producto 3
     * cuelga de un objetivo que no existe»—, así que su mensaje se conserva tal
     * cual. Traducirlo a un «solicitud inválida» genérico obligaría a quien lo
     * recibe a adivinar qué fila mirar entre doscientas.
     */
    private static CadenaDeValor aDominio(CadenaRequest peticion) {
        try {
            return peticion.aDominio();
        } catch (IllegalArgumentException noEncaja) {
            throw new SolicitudInvalidaException(noEncaja.getMessage());
        }
    }
}
