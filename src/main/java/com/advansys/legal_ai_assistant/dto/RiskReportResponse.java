package com.advansys.legal_ai_assistant.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record RiskReportResponse(
    String documentId,
    LanguageCode outputLanguage,
    DocumentType documentType,
    List<RiskFinding> findings,
    Map<String, Integer> summaryCounts,
    OverallAssessment overallAssessment,
    String overallAssessmentExplanation,
    String markdown,
    String disclaimer,
    Instant generatedAt
) {

    public static OverallAssessment deriveAssessment(List<RiskFinding> findings) {
        if (findings == null || findings.isEmpty()) {
            return OverallAssessment.LOW_RISK;
        }
        boolean hasHigh = findings.stream().anyMatch(f -> f.severity() == Severity.HIGH);
        if (hasHigh) return OverallAssessment.HIGH_RISK;
        boolean hasMedium = findings.stream().anyMatch(f -> f.severity() == Severity.MEDIUM);
        if (hasMedium) return OverallAssessment.MEDIUM_RISK;
        return OverallAssessment.LOW_RISK;
    }

    public static Map<String, Integer> computeCounts(List<RiskFinding> findings) {
        int high = 0, medium = 0, low = 0;
        if (findings != null) {
            for (RiskFinding f : findings) {
                switch (f.severity()) {
                    case HIGH -> high++;
                    case MEDIUM -> medium++;
                    case LOW -> low++;
                }
            }
        }
        int total = high + medium + low;
        return Map.of("high", high, "medium", medium, "low", low, "total", total);
    }
}
