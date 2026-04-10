package com.perkchat.sentinel.domain.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Composite key class for {@link EmployeeProfile}.
 */
public class EmployeeProfileId implements Serializable {
    private String userId;
    private UUID   tenantId;

    public EmployeeProfileId() {}
    public EmployeeProfileId(String userId, UUID tenantId) {
        this.userId   = userId;
        this.tenantId = tenantId;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EmployeeProfileId that)) return false;
        return Objects.equals(userId, that.userId) && Objects.equals(tenantId, that.tenantId);
    }
    @Override public int hashCode() { return Objects.hash(userId, tenantId); }
}
