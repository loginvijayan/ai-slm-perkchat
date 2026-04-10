package com.perkchat.sentinel.chat;

import lombok.Builder;
import lombok.Getter;

import java.util.Map;

/**
 * Result of the intent detection phase.
 * If intent is NONE, only vector search is used.
 */
@Getter
@Builder
public class IntentResult {

    public enum Intent {
        PAYROLL,        // "salary", "payslip", "net pay", "gross"
        LEAVE,          // "leave", "time off", "vacation", "sick days"
        BENEFITS,       // "benefits", "insurance", "coverage", "medical"
        ALLOWANCE,      // "allowance", "gym", "internet", "travel"
        PF,             // "PF", "provident fund", "UAN", "EPFO"
        EMPLOYEE,       // "profile", "department", "manager", "designation"
        NONE            // Unstructured — vector search only
    }

    private final Intent             intent;
    /** Structured data fetched from the relational DB, serialized for the prompt. */
    private final Map<String, Object> relationalData;

    public boolean hasRelationalData() {
        return relationalData != null && !relationalData.isEmpty();
    }
}
