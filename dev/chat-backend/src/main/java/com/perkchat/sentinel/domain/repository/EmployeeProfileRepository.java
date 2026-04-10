package com.perkchat.sentinel.domain.repository;

import com.perkchat.sentinel.domain.entity.EmployeeProfile;
import com.perkchat.sentinel.domain.entity.EmployeeProfileId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EmployeeProfileRepository extends JpaRepository<EmployeeProfile, EmployeeProfileId> {
    Optional<EmployeeProfile> findByUserIdAndTenantId(String userId, UUID tenantId);
}
