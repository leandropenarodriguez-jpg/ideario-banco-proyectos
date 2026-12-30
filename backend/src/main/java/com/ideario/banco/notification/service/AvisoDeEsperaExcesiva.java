package com.ideario.banco.notification.service;

import com.ideario.banco.notification.domain.TipoNotificacion;
import com.ideario.banco.notification.repository.UserNotificationRepository;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.service.CuentaService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Avisa al administrador de lo que lleva parado demasiado (bloque 2.C).
 *
 * <p>Es el único aviso del bloque que <strong>no</strong> puede salir de una
 * transición: nadie hace nada, y precisamente por eso hay que avisar. Que el
 * tiempo pase no es un evento, así que hace falta algo que mire el reloj.
 *
 * <p>El plazo son 15 días desde el <em>primer envío</em>, el mismo número con el
 * que la bandeja pinta un proyecto como parado. Que la campana y la pantalla
 * usen umbrales distintos sería peor que no tener aviso: el administrador vería
 * en rojo cosas de las que nunca le avisaron, y al revés.
 *
 * <p><strong>Se avisa una sola vez por proyecto.</strong> La tarea corre a
 * diario, y repetir el aviso cada mañana mientras el proyecto siga parado es la
 * forma más rápida de que se deje de mirar la campana. El «ya avisado» se
 * resuelve en la consulta, no en memoria.
 *
 * <p>Con más de una instancia, todas ejecutarían la tarea. Hoy el despliegue
 * previsto es un contenedor único —el mismo supuesto que {@code ControlDeTasa}—
 * y lo peor que pasaría es un aviso duplicado, no uno perdido; si algún día hay
 * réplicas, esto necesita un cerrojo compartido.
 */
@Component
public class AvisoDeEsperaExcesiva {

    private static final Logger LOGGER = LoggerFactory.getLogger(AvisoDeEsperaExcesiva.class);

    private final UserNotificationRepository notificacionRepository;
    private final NotificacionesDelUsuarioService notificaciones;
    private final CuentaService cuentaService;
    private final Duration plazo;

    public AvisoDeEsperaExcesiva(
            UserNotificationRepository notificacionRepository,
            NotificacionesDelUsuarioService notificaciones,
            CuentaService cuentaService,
            @Value("${app.notificaciones.dias-de-espera-excesiva:15}") int diasDePlazo) {
        this.notificacionRepository = notificacionRepository;
        this.notificaciones = notificaciones;
        this.cuentaService = cuentaService;
        this.plazo = Duration.ofDays(diasDePlazo);
    }

    /**
     * A primera hora, que es cuando el administrador abre la bandeja. De
     * madrugada el aviso llegaría con el resto de la noche por delante y se
     * habría leído antes de que a nadie le sirviera.
     */
    @Scheduled(cron = "${app.notificaciones.cron-espera-excesiva:0 0 7 * * *}")
    @Transactional
    public void revisarLaCola() {
        int avisados = avisarDeLoParado(Instant.now());
        if (avisados > 0) {
            LOGGER.info("Avisado al administrador de {} proyectos parados más de {} días.",
                    avisados, plazo.toDays());
        }
    }

    /**
     * El trabajo, con el instante inyectado.
     *
     * <p>Separado del disparador para poder comprobarlo sin esperar a las siete
     * de la mañana ni a que pasen quince días.
     *
     * @return cuántos proyectos se avisaron
     */
    @Transactional
    public int avisarDeLoParado(Instant ahora) {
        List<Long> parados = notificacionRepository.idsParadosDesdeAntesDe(ahora.minus(plazo));
        if (parados.isEmpty()) {
            return 0;
        }

        List<Long> administradores = cuentaService.idsConRol(RoleName.ADMINISTRADOR);
        for (Long proyectoId : parados) {
            notificaciones.avisarSobreProyecto(
                    administradores, TipoNotificacion.ESPERA_EXCESIVA, proyectoId);
        }
        return parados.size();
    }
}
