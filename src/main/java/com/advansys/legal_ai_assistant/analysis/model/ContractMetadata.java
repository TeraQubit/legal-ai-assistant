package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * Extracted metadata from a contract.
 */
public record ContractMetadata(
    List<Party> parties,
    LocalDate effectiveDate,
    LocalDate expirationDate,
    List<MonetaryValue> monetaryValues
) implements Serializable {
}
