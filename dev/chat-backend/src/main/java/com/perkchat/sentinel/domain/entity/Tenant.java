package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Represents an onboarded organization (tenant) in the multi-tenant chatbot system.
 * Each tenant has a unique API key and a dedicated directory for document ingestion.
 */
@Entity
@Table(
    name = "tenants",
    schema = "chatbot",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_tenants_name",    columnNames = "name"),
        @UniqueConstraint(name = "uk_tenants_api_key", columnNames = "api_key"),
    }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@ToString(exclude = "apiKey")  // Never log the API key
public class Tenant {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "api_key", nullable = false, length = 512)
    private String apiKey;

    @Column(name = "welcome_message", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String welcomeMessage = "Hello! How can I assist you today?";

    @Column(name = "directory_path", nullable = false, length = 1024)
    private String directoryPath;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
