package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Monetary value extracted from a contract.
 */
public record MonetaryValue(
    BigDecimal amount,
    String currency,
    String context
) implements Serializable {
}
