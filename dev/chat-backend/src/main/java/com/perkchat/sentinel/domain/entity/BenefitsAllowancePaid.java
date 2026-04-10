package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "benefits_allowance_paid", schema = "chatbot")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BenefitsAllowancePaid {

    @Id @GeneratedValue @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "user_id",             nullable = false, length = 255) private String userId;
    @Column(name = "allowance_type",      nullable = false, length = 100) private String allowanceType; // Gym/Internet/Travel...
    @Column(name = "amount",              nullable = false, precision = 15, scale = 2) private BigDecimal amount;
    @Column(name = "payout_cycle",        nullable = false, length = 50)  @Builder.Default private String payoutCycle = "Monthly";
    @Column(name = "last_processed_date")                                 private LocalDate lastProcessedDate;
    @Column(name = "created_at",          updatable = false)              private OffsetDateTime createdAt;
}
