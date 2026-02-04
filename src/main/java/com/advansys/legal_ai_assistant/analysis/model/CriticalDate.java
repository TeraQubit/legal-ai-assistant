package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Critical date extracted from a contract.
 */
public record CriticalDate(
    LocalDate date,
    String description,
    int daysUntil,
    boolean requiresAction
) implements Serializable {
}
