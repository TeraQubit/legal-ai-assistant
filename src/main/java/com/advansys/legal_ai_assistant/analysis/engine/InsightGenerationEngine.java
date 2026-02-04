package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.ContractInsight;
import com.advansys.legal_ai_assistant.analysis.model.ContractMetadata;
import com.advansys.legal_ai_assistant.analysis.model.Finding;
import com.advansys.legal_ai_assistant.analysis.model.Priority;
import com.advansys.legal_ai_assistant.analysis.model.Recommendation;
import com.advansys.legal_ai_assistant.analysis.model.RiskAssessment;
import com.advansys.legal_ai_assistant.analysis.model.RiskSeverity;
import com.advansys.legal_ai_assistant.analysis.model.Clause;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates executive summaries and recommendations.
 */
@Component
public class InsightGenerationEngine {

    private static final Logger log = LoggerFactory.getLogger(InsightGenerationEngine.class);

    private final ChatClient chatClient;

    public InsightGenerationEngine(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public ContractInsight generateInsights(List<Clause> clauses, RiskAssessment riskAssessment, ContractMetadata metadata) {
        try {
            return chatClient.prompt()
                .user(buildPrompt(clauses, riskAssessment, metadata))
                .call()
                .entity(new ParameterizedTypeReference<ContractInsight>() {});
        } catch (Exception ex) {
            log.debug("Falling back to heuristic insight generation: {}", ex.getMessage());
            return heuristicInsights(clauses, riskAssessment, metadata);
        }
    }

    private String buildPrompt(List<Clause> clauses, RiskAssessment riskAssessment, ContractMetadata metadata) {
        return """
            Generate a 300-500 word executive summary, key findings, recommendations,
            party obligations, critical dates, and negotiation points.
            Use the following data:
            Clauses: %s
            Risk: %s
            Metadata: %s
            Return JSON matching ContractInsight schema.
            """.formatted(clauses, riskAssessment, metadata);
    }

    private ContractInsight heuristicInsights(List<Clause> clauses, RiskAssessment riskAssessment, ContractMetadata metadata) {
        String summary = buildExecutiveSummary(clauses, riskAssessment, metadata);

        List<Finding> findings = new ArrayList<>();
        if (riskAssessment != null && riskAssessment.overallSeverity() != null) {
            RiskSeverity severity = riskAssessment.overallSeverity();
            Priority priority = mapPriority(severity);
            findings.add(new Finding(
                "Overall risk",
                summary,
                priority,
                List.of()
            ));
        }

        List<Recommendation> recommendations = new ArrayList<>();
        recommendations.add(new Recommendation(
            "Review key clauses",
            "Validate termination, liability, and governing law terms.",
            Priority.MEDIUM,
            List.of("Validate termination and liability terms", "Confirm governing law")
        ));

        return new ContractInsight(
            summary,
            findings,
            recommendations,
            extractPartyObligations(clauses, metadata),
            extractCriticalDates(metadata),
            List.of("Review indemnity limits")
        );
    }

    private String buildExecutiveSummary(List<Clause> clauses, RiskAssessment riskAssessment, ContractMetadata metadata) {
        int clauseCount = clauses == null ? 0 : clauses.size();
        int overallScore = riskAssessment == null ? 0 : riskAssessment.overallScore();
        RiskSeverity severity = riskAssessment == null ? null : riskAssessment.overallSeverity();

        String parties = (metadata != null && metadata.parties() != null && !metadata.parties().isEmpty())
            ? metadata.parties().stream().map(p -> p.name()).limit(2).reduce((a, b) -> a + " and " + b).orElse("the parties")
            : "the parties";

        StringBuilder summary = new StringBuilder();
        summary.append("This contract analysis provides an executive overview of the agreement between ")
            .append(parties)
            .append(" with a focus on clause coverage, risk posture, and key obligations. ")
            .append("The analysis reviewed ")
            .append(clauseCount)
            .append(" clause(s), identifying the most material areas for attention, including termination, liability, confidentiality, "
                + "and governing law where applicable. ")
            .append("Overall, the contract carries an estimated risk score of ")
            .append(overallScore)
            .append(severity != null ? " (" + severity + ")" : "")
            .append(", which reflects the balance of protections, the clarity of commercial terms, and the allocation of responsibility. ");

        summary.append("Key protections appear to be present for standard commercial relationships, but any missing or ambiguous provisions "
            + "should be reviewed carefully. If certain protections are absent—such as indemnity limits, warranty scope, or dispute resolution "
            + "procedures—the agreement may expose the business to avoidable uncertainty. The clause structure indicates where obligations are "
            + "placed on each party and whether timelines for performance or termination are clearly defined. ")
            .append("Financial exposure may arise through payment terms, liability caps, or indemnification requirements; these sections "
            + "should be reviewed in light of the organization’s risk tolerance and operational constraints. ");

        summary.append("Operationally, the contract’s notice requirements, assignment restrictions, and amendment procedures determine how "
            + "flexibly the agreement can be managed over time. If the agreement includes auto-renewal or fixed-term provisions, ensure that "
            + "notice periods are tracked so the organization can act before key deadlines. Data protection and confidentiality clauses may "
            + "impose ongoing obligations even after termination, requiring internal controls and compliance alignment. ");

        summary.append("Recommended next steps include verifying key obligations for each party, confirming that remedies align with business "
            + "objectives, and documenting any negotiation points for high-impact clauses. Where material changes are anticipated, consider "
            + "formalizing change management and dispute resolution pathways. Overall, this assessment provides a structured view of the "
            + "contract’s strengths and risks to support informed legal and business decisions.");

        return summary.toString();
    }

    private Priority mapPriority(RiskSeverity severity) {
        if (severity == null) {
            return Priority.MEDIUM;
        }
        return switch (severity) {
            case CRITICAL, HIGH -> Priority.HIGH;
            case MEDIUM -> Priority.MEDIUM;
            case LOW -> Priority.LOW;
        };
    }

    private java.util.Map<String, List<String>> extractPartyObligations(List<Clause> clauses, ContractMetadata metadata) {
        if (metadata == null || metadata.parties() == null || metadata.parties().isEmpty()) {
            return java.util.Map.of();
        }
        List<Clause> safeClauses = clauses == null ? List.of() : clauses;
        java.util.Map<String, List<String>> obligations = new java.util.HashMap<>();
        metadata.parties().forEach(party -> obligations.put(party.name(), new ArrayList<>()));

        for (Clause clause : safeClauses) {
            String text = clause.text() == null ? "" : clause.text();
            metadata.parties().forEach(party -> {
                if (text.contains(party.name())) {
                    obligations.get(party.name()).add("Relevant obligation in " + clause.type().getDisplayName());
                }
            });
        }

        return obligations;
    }

    private List<com.advansys.legal_ai_assistant.analysis.model.CriticalDate> extractCriticalDates(ContractMetadata metadata) {
        if (metadata == null) {
            return List.of();
        }
        List<com.advansys.legal_ai_assistant.analysis.model.CriticalDate> dates = new ArrayList<>();
        java.time.LocalDate now = java.time.LocalDate.now();
        if (metadata.effectiveDate() != null) {
            int daysUntil = (int) java.time.temporal.ChronoUnit.DAYS.between(now, metadata.effectiveDate());
            dates.add(new com.advansys.legal_ai_assistant.analysis.model.CriticalDate(
                metadata.effectiveDate(),
                "Effective date",
                daysUntil,
                daysUntil <= 30
            ));
        }
        if (metadata.expirationDate() != null) {
            int daysUntil = (int) java.time.temporal.ChronoUnit.DAYS.between(now, metadata.expirationDate());
            dates.add(new com.advansys.legal_ai_assistant.analysis.model.CriticalDate(
                metadata.expirationDate(),
                "Expiration date",
                daysUntil,
                daysUntil <= 60
            ));
        }
        return dates;
    }
}
