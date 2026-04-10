package com.perkchat.sentinel.domain.repository;

import com.perkchat.sentinel.domain.entity.PfInformation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PfInformationRepository extends JpaRepository<PfInformation, UUID> {
    Optional<PfInformation> findByTenantIdAndUserId(UUID tenantId, String userId);
}
