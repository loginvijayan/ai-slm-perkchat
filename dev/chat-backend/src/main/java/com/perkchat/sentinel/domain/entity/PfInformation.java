package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "pf_information", schema = "chatbot",
       uniqueConstraints = @UniqueConstraint(name = "uk_pf_uan", columnNames = "uan_number"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PfInformation {

    @Id @GeneratedValue @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "user_id",                  nullable = false, length = 255) private String userId;
    @Column(name = "uan_number",                               length = 100)  private String uanNumber;
    @Column(name = "pf_account_number",                        length = 100)  private String pfAccountNumber;
    @Column(name = "employee_contribution",    nullable = false, precision = 15, scale = 2) @Builder.Default private BigDecimal employeeContribution = BigDecimal.ZERO;
    @Column(name = "employer_contribution",    nullable = false, precision = 15, scale = 2) @Builder.Default private BigDecimal employerContribution = BigDecimal.ZERO;
    @Column(name = "vpf_contribution",         nullable = false, precision = 15, scale = 2) @Builder.Default private BigDecimal vpfContribution = BigDecimal.ZERO;
    @Column(name = "pension_fund_contribution",nullable = false, precision = 15, scale = 2) @Builder.Default private BigDecimal pensionFundContribution = BigDecimal.ZERO;
    @Column(name = "last_update_date")                                         private LocalDate lastUpdateDate;
    @Column(name = "nominee_name",             length = 255)                   private String nomineeName;
    @Column(name = "created_at",               updatable = false)              private OffsetDateTime createdAt;

    /** Mirrors the DB computed column. */
    @Transient
    public BigDecimal getTotalBalance() {
        return employeeContribution.add(employerContribution).add(vpfContribution);
    }
}
