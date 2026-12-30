package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.FaseDelAnalisis;

/**
 * Por dónde va el trabajo, para quien lo está haciendo.
 *
 * <p>Existe para que {@link AnalizadorDeProyecto} pueda decir en qué bloque va
 * <strong>sin conocer la entidad del análisis</strong>. El orquestador sabe de
 * bloques y de modelos; que además supiera de filas y de transacciones lo haría
 * dependiente del almacenamiento y volvería imposible probarlo sin base de datos.
 *
 * <p>La implementación real escribe en su propia transacción, así que cada aviso
 * es visible de inmediato para quien consulte. La de {@link #NINGUNO} no hace
 * nada: los caminos que no tienen análisis detrás —las pruebas del orquestador,
 * por ejemplo— no deberían tener que inventarse uno.
 */
public interface ProgresoDeAnalisis {

    /** No anota nada. Para los caminos sin análisis detrás. */
    ProgresoDeAnalisis NINGUNO = new ProgresoDeAnalisis() {
        @Override
        public void fase(FaseDelAnalisis fase, int total) {
            // Sin destino donde anotar.
        }

        @Override
        public void avanzar(int hechas) {
            // Sin destino donde anotar.
        }
    };

    /** Entra en una fase y declara cuántas unidades tiene. */
    void fase(FaseDelAnalisis fase, int total);

    /**
     * Anota cuántas unidades van hechas.
     *
     * <p>Absoluto y no incremental: quien llama sabe por qué unidad va, y un
     * contador incremental se descuadraría en cuanto un reintento repitiera una.
     */
    void avanzar(int hechas);
}
