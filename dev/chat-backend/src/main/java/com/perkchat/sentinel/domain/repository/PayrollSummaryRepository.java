package com.perkchat.sentinel.domain.repository;

import com.perkchat.sentinel.domain.entity.PayrollSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PayrollSummaryRepository extends JpaRepository<PayrollSummary, UUID> {
    Optional<PayrollSummary> findTopByTenantIdAndUserIdOrderByLastPayDateDesc(UUID tenantId, String userId);
}
