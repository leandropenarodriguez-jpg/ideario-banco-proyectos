package com.ideario.banco.dashboard.service;

import com.ideario.banco.project.domain.ProjectStatus;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Textos y orden de presentación del panel (RF-030: mensajes en español). */
final class EtiquetasDelResumen {

    /**
     * Orden del ciclo de vida, no el de declaración del enum ni el alfabético:
     * es el que dibuja la barra de flujo del panel, y por eso `publicado` va
     * inmediatamente después de `aprobado` y antes de `rechazado`.
     */
    static final List<ProjectStatus> ORDEN_DE_ESTADOS = List.of(
            ProjectStatus.BORRADOR,
            ProjectStatus.ENVIADO,
            ProjectStatus.EN_REVISION,
            ProjectStatus.DEVUELTO,
            ProjectStatus.APROBADO,
            ProjectStatus.PUBLICADO,
            ProjectStatus.RECHAZADO,
            ProjectStatus.ARCHIVADO);

    private static final Map<ProjectStatus, String> ETIQUETA_DE_ESTADO = new EnumMap<>(ProjectStatus.class);

    /** Fijas y no dependientes del locale de la JVM, que varía por máquina. */
    private static final String[] MES_CORTO = {
        "ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"
    };

    private static final String[] MES_LARGO = {
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
    };

    static {
        ETIQUETA_DE_ESTADO.put(ProjectStatus.BORRADOR, "Borrador");
        ETIQUETA_DE_ESTADO.put(ProjectStatus.ENVIADO, "Enviado");
        ETIQUETA_DE_ESTADO.put(ProjectStatus.EN_REVISION, "En revisión");
        ETIQUETA_DE_ESTADO.put(ProjectStatus.DEVUELTO, "Devuelto");
        ETIQUETA_DE_ESTADO.put(ProjectStatus.APROBADO, "Aprobado");
        ETIQUETA_DE_ESTADO.put(ProjectStatus.PUBLICADO, "Publicado");
        ETIQUETA_DE_ESTADO.put(ProjectStatus.RECHAZADO, "Rechazado");
        ETIQUETA_DE_ESTADO.put(ProjectStatus.ARCHIVADO, "Archivado");
    }

    private EtiquetasDelResumen() {
    }

    static String de(ProjectStatus estado) {
        return ETIQUETA_DE_ESTADO.get(estado);
    }

    static String mesCorto(LocalDate mes) {
        return MES_CORTO[mes.getMonthValue() - 1];
    }

    static String mesLargo(LocalDate mes) {
        return MES_LARGO[mes.getMonthValue() - 1];
    }
}
