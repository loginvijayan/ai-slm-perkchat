package com.perkchat.sentinel.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
interface IngestionLogRepository extends JpaRepository<IngestionLogEntry, UUID> {
    boolean existsByTenantIdAndFileHash(UUID tenantId, String fileHash);
}
