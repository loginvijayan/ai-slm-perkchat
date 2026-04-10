package com.perkchat.sentinel.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "timeoff_balances", schema = "chatbot",
       uniqueConstraints = @UniqueConstraint(name = "uk_timeoff_user_leave",
           columnNames = {"user_id", "leave_type", "tenant_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TimeoffBalance {

    @Id @GeneratedValue @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "user_id",        nullable = false, length = 255) private String userId;
    @Column(name = "leave_type",     nullable = false, length = 50)  private String leaveType;   // Annual/Sick/Maternity...
    @Column(name = "total_entitled", nullable = false)               private Integer totalEntitled;
    @Column(name = "consumed",       nullable = false)               private Integer consumed;
    @Column(name = "updated_at",     nullable = false)               private OffsetDateTime updatedAt;

    /** Derived field — mirrors the database computed column. */
    @Transient
    public int getRemaining() {
        return (totalEntitled != null && consumed != null) ? totalEntitled - consumed : 0;
    }
}
