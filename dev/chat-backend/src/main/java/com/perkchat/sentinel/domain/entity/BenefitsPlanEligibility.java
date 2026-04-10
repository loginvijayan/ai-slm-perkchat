package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "benefits_plans_eligibility", schema = "chatbot",
       indexes = @Index(name = "idx_benefits_grade", columnList = "grade_level"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BenefitsPlanEligibility {

    @Id @GeneratedValue @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "plan_name",    nullable = false, length = 255) private String planName;
    @Column(name = "grade_level",  nullable = false, length = 100) private String gradeLevel;
    @Column(name = "min_tenure_months", nullable = false)          private Integer minTenureMonths;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "coverage_details", columnDefinition = "jsonb")
    private Map<String, Object> coverageDetails;

    @Column(name = "status", nullable = false, length = 50) @Builder.Default private String status = "active";
    @Column(name = "created_at", updatable = false)  private OffsetDateTime createdAt;
    @Column(name = "updated_at")                     private OffsetDateTime updatedAt;
}
