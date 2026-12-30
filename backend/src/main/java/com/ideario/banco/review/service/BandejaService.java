package com.ideario.banco.review.service;

import com.ideario.banco.review.repository.BandejaRepository;
import com.ideario.banco.review.repository.FilaDeBandeja;
import com.ideario.banco.review.repository.FiltroDeBandeja;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.user.service.CuentaService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cola de trabajo pendiente de decisión (UC-03). */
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
     */
    @Transactional
    public Page<FilaDeBandeja> pendientes(
            Long administradorId, FiltroDeBandeja filtro, Pageable paginacion) {
        if (!cuentaService.bloquearAdministradorVigente(administradorId)) {
            throw new DomainAccessDeniedException(
                    "La cuenta no tiene permiso administrativo vigente");
        }
        List<FilaDeBandeja> filas = bandejaRepository.pendientes(
                filtro, paginacion.getPageSize(), paginacion.getOffset());
        return new PageImpl<>(filas, paginacion, bandejaRepository.total(filtro));
    }
}
