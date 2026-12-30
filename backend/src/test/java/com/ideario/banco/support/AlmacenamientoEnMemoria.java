package com.ideario.banco.support;

import com.ideario.banco.shared.storage.AlmacenamientoObjetos;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Almacenamiento de objetos en memoria para las pruebas de API.
 *
 * <p>Evita levantar MinIO en cada clase: lo que se verifica aquí es el control
 * de acceso y el ciclo del adjunto, no el SDK de S3. El sembrador sí se prueba
 * contra un MinIO real, en {@code SembradorDeDatosDemoTest}.
 */
public class AlmacenamientoEnMemoria implements AlmacenamientoObjetos {

    private final Map<String, byte[]> objetos = new ConcurrentHashMap<>();

    @Override
    public void guardar(String clave, byte[] contenido, String contentType) {
        objetos.put(clave, contenido.clone());
    }

    @Override
    public boolean existe(String clave) {
        return objetos.containsKey(clave);
    }

    @Override
    public InputStream abrir(String clave) {
        byte[] contenido = objetos.get(clave);
        if (contenido == null) {
            throw new IllegalStateException("No existe el objeto " + clave);
        }
        return new ByteArrayInputStream(contenido);
    }

    @Override
    public void eliminar(String clave) {
        objetos.remove(clave);
    }

    public int cuantosObjetos() {
        return objetos.size();
    }

    public void vaciar() {
        objetos.clear();
    }
}
