package com.advansys.legal_ai_assistant.dto;

import java.time.Instant;
import java.util.List;

public record BilingualSummaryResponse(
    String documentId,
    LanguageCode outputLanguage,
    DocumentType documentType,
    double classificationConfidence,
    String bannerMessage,
    List<Party> parties,
    String effectiveDate,
    String terminationDate,
    String termDescription,
    List<MonetaryAmount> monetaryAmounts,
    String governingLaw,
    List<String> keyObligations,
    List<NotableClause> notableClauses,
    String markdown,
    String disclaimer,
    Instant generatedAt
) {
}
