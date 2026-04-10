package com.perkchat.sentinel.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.perkchat.sentinel.domain.entity.*;
import com.perkchat.sentinel.domain.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Module C — Intent Matcher
 *
 * <p>Classifies user messages using keyword/regex patterns.
 * On a match, fetches the corresponding structured data from PostgreSQL JPA repositories
 * and returns it as a {@link IntentResult} for hybrid prompt construction.
 *
 * <p>This runs <em>before</em> the vector search, so relational data is always
 * prioritized for transactional queries (salary, leave, PF) for accuracy.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IntentMatcherService {

    private final PayrollSummaryRepository          payrollRepo;
    private final TimeoffBalanceRepository          timeoffRepo;
    private final BenefitsPlanEligibilityRepository benefitsRepo;
    private final PfInformationRepository           pfRepo;
    private final EmployeeProfileRepository         employeeRepo;

    private final ObjectMapper objectMapper;

    // ── Intent keyword patterns ──────────────────────────────────────────────
    private static final Pattern PAYROLL_PATTERN  = Pattern.compile(
            "(?i)\\b(salary|payslip|net pay|gross|pay(ment)?|ctc|take.?home|payroll|income)\\b");
    private static final Pattern LEAVE_PATTERN    = Pattern.compile(
            "(?i)\\b(leave|time.?off|vacation|holiday|sick day|casual|annual leave|pl|cl|sl|maternity|paternity)\\b");
    private static final Pattern BENEFITS_PATTERN = Pattern.compile(
            "(?i)\\b(benefit|insurance|coverage|medical|health plan|dental|vision|plan)\\b");
    private static final Pattern ALLOWANCE_PATTERN = Pattern.compile(
            "(?i)\\b(allowance|gym|internet|travel|meal|phone|reimburse)\\b");
    private static final Pattern PF_PATTERN       = Pattern.compile(
            "(?i)\\b(pf|provident fund|uan|epfo|pension|employee contribution|employer contribution|vpf)\\b");
    private static final Pattern EMPLOYEE_PATTERN = Pattern.compile(
            "(?i)\\b(profile|department|manager|designation|reporting|joining date|my details)\\b");

    /**
     * Detect intent and fetch relational data for the given user message.
     *
     * @param message  The raw user message
     * @param tenantId Active tenant UUID
     * @param userId   Active user ID from JWT
     */
    public IntentResult detect(String message, UUID tenantId, String userId) {

        if (PAYROLL_PATTERN.matcher(message).find()) {
            return handlePayroll(tenantId, userId);
        }
        if (LEAVE_PATTERN.matcher(message).find()) {
            return handleLeave(tenantId, userId);
        }
        if (BENEFITS_PATTERN.matcher(message).find()) {
            return handleBenefits(tenantId, userId);
        }
        if (ALLOWANCE_PATTERN.matcher(message).find()) {
            return handleAllowance(tenantId, userId);
        }
        if (PF_PATTERN.matcher(message).find()) {
            return handlePf(tenantId, userId);
        }
        if (EMPLOYEE_PATTERN.matcher(message).find()) {
            return handleEmployee(tenantId, userId);
        }

        log.debug("[INTENT] No structured intent detected for message snippet: '{}'",
                message.length() > 60 ? message.substring(0, 60) + "…" : message);
        return IntentResult.builder().intent(IntentResult.Intent.NONE).relationalData(Map.of()).build();
    }

    // ── Intent Handlers ──────────────────────────────────────────────────────

    private IntentResult handlePayroll(UUID tenantId, String userId) {
        return payrollRepo.findTopByTenantIdAndUserIdOrderByLastPayDateDesc(tenantId, userId)
                .map(p -> {
                    log.debug("[INTENT] PAYROLL matched for user={}", userId);
                    Map<String, Object> data = Map.of(
                            "last_pay_date",          p.getLastPayDate().toString(),
                            "gross_salary",           p.getGrossSalary(),
                            "net_pay",                p.getNetPay(),
                            "tax_declarations_link",  Optional.ofNullable(p.getTaxDeclarationsLink()).orElse("N/A")
                    );
                    return IntentResult.builder().intent(IntentResult.Intent.PAYROLL).relationalData(data).build();
                })
                .orElseGet(() -> noData(IntentResult.Intent.PAYROLL));
    }

    private IntentResult handleLeave(UUID tenantId, String userId) {
        List<TimeoffBalance> balances = timeoffRepo.findByTenantIdAndUserId(tenantId, userId);
        if (balances.isEmpty()) return noData(IntentResult.Intent.LEAVE);

        Map<String, Object> data = new LinkedHashMap<>();
        balances.forEach(b -> data.put(b.getLeaveType(), Map.of(
                "entitled",  b.getTotalEntitled(),
                "consumed",  b.getConsumed(),
                "remaining", b.getRemaining()
        )));
        log.debug("[INTENT] LEAVE matched for user={}, {} types found", userId, balances.size());
        return IntentResult.builder().intent(IntentResult.Intent.LEAVE).relationalData(data).build();
    }

    private IntentResult handleBenefits(UUID tenantId, String userId) {
        // Fetch active plans for all grades — user-specific filtering can be added
        var plans = benefitsRepo.findByTenantIdAndStatus(tenantId, "active");
        if (plans.isEmpty()) return noData(IntentResult.Intent.BENEFITS);

        List<Map<String, Object>> planList = plans.stream().map(p -> Map.<String, Object>of(
                "plan_name",          p.getPlanName(),
                "grade_level",        p.getGradeLevel(),
                "min_tenure_months",  p.getMinTenureMonths(),
                "coverage",           Optional.ofNullable(p.getCoverageDetails()).orElse(Map.of())
        )).toList();

        return IntentResult.builder()
                .intent(IntentResult.Intent.BENEFITS)
                .relationalData(Map.of("active_plans", planList))
                .build();
    }

    private IntentResult handleAllowance(UUID tenantId, String userId) {
        // Handled via vector search as allowance data is typically in policy docs
        return noData(IntentResult.Intent.ALLOWANCE);
    }

    private IntentResult handlePf(UUID tenantId, String userId) {
        return pfRepo.findByTenantIdAndUserId(tenantId, userId)
                .map(pf -> {
                    Map<String, Object> data = Map.of(
                            "uan_number",                 Optional.ofNullable(pf.getUanNumber()).orElse("N/A"),
                            "pf_account_number",          Optional.ofNullable(pf.getPfAccountNumber()).orElse("N/A"),
                            "employee_contribution",      pf.getEmployeeContribution(),
                            "employer_contribution",      pf.getEmployerContribution(),
                            "vpf_contribution",           pf.getVpfContribution(),
                            "pension_fund_contribution",  pf.getPensionFundContribution(),
                            "total_balance",              pf.getTotalBalance(),
                            "nominee_name",               Optional.ofNullable(pf.getNomineeName()).orElse("N/A")
                    );
                    return IntentResult.builder().intent(IntentResult.Intent.PF).relationalData(data).build();
                })
                .orElseGet(() -> noData(IntentResult.Intent.PF));
    }

    private IntentResult handleEmployee(UUID tenantId, String userId) {
        return employeeRepo.findByUserIdAndTenantId(userId, tenantId)
                .map(ep -> {
                    Map<String, Object> data = Map.of(
                            "department",          ep.getDepartment(),
                            "designation",         ep.getDesignation(),
                            "joining_date",        ep.getJoiningDate().toString(),
                            "reporting_manager",   Optional.ofNullable(ep.getReportingManagerId()).orElse("N/A"),
                            "insurance_id",        Optional.ofNullable(ep.getInsuranceId()).orElse("N/A")
                    );
                    return IntentResult.builder().intent(IntentResult.Intent.EMPLOYEE).relationalData(data).build();
                })
                .orElseGet(() -> noData(IntentResult.Intent.EMPLOYEE));
    }

    private IntentResult noData(IntentResult.Intent intent) {
        log.debug("[INTENT] {} detected but no data found in DB.", intent);
        return IntentResult.builder().intent(intent).relationalData(Map.of()).build();
    }
}
