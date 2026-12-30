package com.ideario.banco.user.repository;

import com.ideario.banco.user.domain.AccountAuditLogEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountAuditLogRepository extends JpaRepository<AccountAuditLogEntity, Long> {

    List<AccountAuditLogEntity> findByTargetUserIdOrderByIdDesc(Long targetUserId);
}
