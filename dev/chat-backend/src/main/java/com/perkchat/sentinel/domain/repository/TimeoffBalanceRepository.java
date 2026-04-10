package com.perkchat.sentinel.domain.repository;

import com.perkchat.sentinel.domain.entity.TimeoffBalance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TimeoffBalanceRepository extends JpaRepository<TimeoffBalance, UUID> {
    List<TimeoffBalance> findByTenantIdAndUserId(UUID tenantId, String userId);
}
