package com.ideario.banco.review.service;

import com.ideario.banco.review.repository.BandejaRepository;
import com.ideario.banco.review.repository.FilaDeBandeja;
import com.ideario.banco.review.repository.FiltroDeBandeja;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.service.CuentaAutenticable;
import com.ideario.banco.user.service.CuentaService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cola de trabajo pendiente de decisión (UC-03), para administrador o profesor tutor. */
@Service
public class BandejaService {

    private final BandejaRepository bandejaRepository;
    private final CuentaService cuentaService;

    public BandejaService(BandejaRepository bandejaRepository, CuentaService cuentaService) {
        this.bandejaRepository = bandejaRepository;
        this.cuentaService = cuentaService;
    }

    /**
     * El total se cuenta aparte en la misma transacción: sin él el frontend
     * no puede paginar, y contar en memoria exigiría traer la cola entera. La
     * transacción conserva el bloqueo compartido de la cuenta para que una
     * retirada de rol no se cruce con la lectura autorizada.
     *
     * <p>Un administrador vigente ve toda la cola; un profesor vigente ve
     * únicamente los proyectos enviados o en revisión de sus estudiantes
     * asignados ({@code tutor_id = actorId}).
     */
    @Transactional
    public Page<FilaDeBandeja> pendientes(
            Long actorId, FiltroDeBandeja filtro, Pageable paginacion) {
        CuentaAutenticable cuenta = cuentaService.buscarPorId(actorId)
                .filter(CuentaAutenticable::puedeAutenticarse)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "La cuenta no tiene acceso vigente"));

        FiltroDeBandeja filtroEfectivo;
        if (cuenta.rol() == RoleName.ADMINISTRADOR) {
            if (!cuentaService.bloquearAdministradorVigente(actorId)) {
                throw new DomainAccessDeniedException(
                        "La cuenta no tiene permiso administrativo vigente");
            }
            filtroEfectivo = filtro.conTutor(null);
        } else if (cuenta.rol() == RoleName.PROFESOR) {
            if (!cuentaService.bloquearProfesorVigente(actorId)) {
                throw new DomainAccessDeniedException(
                        "La cuenta no tiene permiso docente vigente");
            }
            filtroEfectivo = filtro.conTutor(actorId);
        } else {
            throw new DomainAccessDeniedException(
                    "La cuenta no tiene permiso para consultar la bandeja de revisión");
        }

        List<FilaDeBandeja> filas = bandejaRepository.pendientes(
                filtroEfectivo, paginacion.getPageSize(), paginacion.getOffset());
        return new PageImpl<>(filas, paginacion, bandejaRepository.total(filtroEfectivo));
    }
}
