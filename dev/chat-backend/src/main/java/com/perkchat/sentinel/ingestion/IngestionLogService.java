package com.perkchat.sentinel.ingestion;

import com.perkchat.sentinel.domain.entity.Tenant;
import com.perkchat.sentinel.domain.repository.TenantRepository;
import jakarta.persistence.*;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Records the result of each document ingestion attempt in chatbot.ingestion_log.
 * Provides idempotency by checking if a file (by SHA-256 checksum) has already been processed.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IngestionLogService {

    private final IngestionLogRepository repository;

    public boolean isAlreadyProcessed(UUID tenantId, String fileHash) {
        return repository.existsByTenantIdAndFileHash(tenantId, fileHash);
    }

    @Transactional
    public void markProcessed(UUID tenantId, String filePath, String fileHash) {
        var entry = IngestionLogEntry.builder()
                .tenantId(tenantId)
                .filePath(filePath)
                .fileHash(fileHash)
                .status("processed")
                .processedAt(OffsetDateTime.now())
                .build();
        repository.save(entry);
    }

    @Transactional
    public void markFailed(UUID tenantId, String filePath, String fileHash, String error) {
        var entry = IngestionLogEntry.builder()
                .tenantId(tenantId)
                .filePath(filePath)
                .fileHash(fileHash)
                .status("failed")
                .errorMessage(error)
                .processedAt(OffsetDateTime.now())
                .build();
        repository.save(entry);
    }
}

// ── Inline Entity ──────────────────────────────────────────────────────────────

@Entity
@Table(name = "ingestion_log", schema = "chatbot",
       uniqueConstraints = @UniqueConstraint(name = "uk_ingestion_tenant_file",
               columnNames = {"tenant_id", "file_hash"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class IngestionLogEntry {

    @Id @GeneratedValue @UuidGenerator
    @Column(updatable = false, nullable = false)
    UUID id;

    @Column(name = "tenant_id", nullable = false) UUID    tenantId;
    @Column(name = "file_path", nullable = false) String  filePath;
    @Column(name = "file_hash", nullable = false) String  fileHash;
    @Column(name = "status",    nullable = false) String  status;
    @Column(name = "processed_at", nullable = false) OffsetDateTime processedAt;
    @Column(name = "error_message", columnDefinition = "TEXT") String errorMessage;
}
