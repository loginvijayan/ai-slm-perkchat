package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Composite PK: (user_id, tenant_id) — one employee record per tenant.
 */
@Entity
@Table(name = "employee_profiles", schema = "chatbot",
       indexes = {
           @Index(name = "idx_emp_dept",    columnList = "department"),
           @Index(name = "idx_emp_manager", columnList = "reporting_manager_id"),
       })
@IdClass(EmployeeProfileId.class)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeProfile {

    @Id
    @Column(name = "user_id", nullable = false, length = 255)
    private String userId;

    @Id
    @Column(name = "tenant_id", nullable = false)
    private java.util.UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "department",          nullable = false, length = 255) private String department;
    @Column(name = "designation",         nullable = false, length = 255) private String designation;
    @Column(name = "joining_date",        nullable = false)               private LocalDate joiningDate;
    @Column(name = "reporting_manager_id",               length = 255)   private String reportingManagerId;
    @Column(name = "insurance_id",                       length = 255)   private String insuranceId;
    @Column(name = "email",                              length = 512)   private String email;
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default private String status = "active";
    @Column(name = "created_at", updatable = false)  private OffsetDateTime createdAt;
    @Column(name = "updated_at")                     private OffsetDateTime updatedAt;
}
