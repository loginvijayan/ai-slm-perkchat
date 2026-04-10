package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable audit record of every chat turn.
 * The {@code auditHash} field contains a SHA-256 HMAC chained from the previous turn,
 * providing tamper-evident conversation history.
 */
@Entity
@Table(
    name = "conversations",
    schema = "chatbot",
    indexes = {
        @Index(name = "idx_conv_tenant_id",  columnList = "tenant_id"),
        @Index(name = "idx_conv_session_id", columnList = "session_id"),
        @Index(name = "idx_conv_user_id",    columnList = "user_id"),
        @Index(name = "idx_conv_timestamp",  columnList = "timestamp DESC"),
    }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Conversation {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false, foreignKey = @ForeignKey(name = "fk_conv_tenant"))
    private Tenant tenant;

    @Column(name = "session_id", nullable = false, length = 255)
    private String sessionId;

    @Column(name = "user_id", nullable = false, length = 255)
    private String userId;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "response", columnDefinition = "TEXT")
    private String response;

    /**
     * JSONB metadata: intent detected, vector docs used, latency, model version, etc.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    /**
     * HMAC-SHA256 hash of (previousHash + tenant_id + session_id + user_id + message + response).
     * Chains each turn to the previous, providing tamper-evidence.
     */
    @Column(name = "audit_hash", nullable = false, length = 512)
    private String auditHash;

    @CreationTimestamp
    @Column(name = "timestamp", nullable = false, updatable = false)
    private OffsetDateTime timestamp;
}
