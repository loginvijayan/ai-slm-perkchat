package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_summaries", schema = "chatbot",
       indexes = @Index(name = "idx_payroll_pay_date", columnList = "last_pay_date DESC"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayrollSummary {

    @Id @GeneratedValue @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "user_id",               nullable = false, length = 255) private String userId;
    @Column(name = "last_pay_date",         nullable = false)               private LocalDate lastPayDate;
    @Column(name = "gross_salary",          nullable = false, precision = 15, scale = 2) private BigDecimal grossSalary;
    @Column(name = "net_pay",               nullable = false, precision = 15, scale = 2) private BigDecimal netPay;
    @Column(name = "tax_declarations_link", length = 2048)                  private String taxDeclarationsLink;
    @Column(name = "created_at",            updatable = false)              private OffsetDateTime createdAt;
}
