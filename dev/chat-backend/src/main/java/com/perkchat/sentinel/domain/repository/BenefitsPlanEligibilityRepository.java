package com.perkchat.sentinel.domain.repository;

import com.perkchat.sentinel.domain.entity.BenefitsPlanEligibility;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BenefitsPlanEligibilityRepository extends JpaRepository<BenefitsPlanEligibility, UUID> {
    List<BenefitsPlanEligibility> findByTenantIdAndStatus(UUID tenantId, String status);
    List<BenefitsPlanEligibility> findByTenantIdAndGradeLevel(UUID tenantId, String gradeLevel);
}
