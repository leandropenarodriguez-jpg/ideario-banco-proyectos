package com.ideario.banco.shared.storage;

import java.io.InputStream;

/**
 * Puerto hacia el almacenamiento de objetos (SDD §5.6).
 *
 * <p>La aplicación depende de esta abstracción y no del SDK: migrar de MinIO a
 * S3, R2 o B2 debe ser un cambio de endpoint y credenciales, nunca de código.
 */
public interface AlmacenamientoObjetos {

    /**
     * @param clave clave interna aleatoria del objeto; nunca el nombre que
     *              escribió el usuario (AGENTS.md §4)
     */
    void guardar(String clave, byte[] contenido, String contentType);

    boolean existe(String clave);

    /**
     * Flujo del objeto para servirlo sin cargarlo entero en memoria. El
     * llamador cierra el flujo.
     *
     * <p>Es lo que permite la descarga autenticada del bloque 1.D: no se emiten
     * URL firmadas, porque una que se filtre evade el control de propiedad.
     */
    InputStream abrir(String clave);

    /**
     * Borra el objeto. Solo se usa para compensar una transacción fallida
     * después de haber escrito el binario; el borrado de un adjunto vivo es
     * lógico (RN-007) y no toca el almacenamiento.
     */
    void eliminar(String clave);
}
