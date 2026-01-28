package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.Clause;
import com.advansys.legal_ai_assistant.analysis.model.ClauseRisk;
import com.advansys.legal_ai_assistant.analysis.model.ClauseType;
import com.advansys.legal_ai_assistant.analysis.model.RiskAssessment;
import com.advansys.legal_ai_assistant.analysis.model.RiskItem;
import com.advansys.legal_ai_assistant.analysis.model.RiskSeverity;
import com.advansys.legal_ai_assistant.config.ContractAnalysisConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Calculates risk scores for clauses and overall contract risk.
 */
@Component
public class RiskScoringEngine {

    private static final Logger log = LoggerFactory.getLogger(RiskScoringEngine.class);

    private final ContractAnalysisConfig config;
    private final ChatClient chatClient;

    public RiskScoringEngine(ContractAnalysisConfig config, ChatClient.Builder chatClientBuilder) {
        this.config = config;
        this.chatClient = chatClientBuilder.build();
    }

    public RiskAssessment scoreRisks(List<Clause> clauses, String contractText) {
        List<Clause> safeClauses = clauses == null ? List.of() : clauses;
        log.debug("Scoring risks for {} clauses", safeClauses.size());
        List<ClauseRisk> clauseRisks = new ArrayList<>();
        List<RiskItem> items = new ArrayList<>();
        Set<ClauseType> presentTypes = new HashSet<>();

        for (Clause clause : safeClauses) {
            ClauseType type = clause.type();
            presentTypes.add(type);
            int baseWeight = getBaseWeight(type);
            RiskFactorResult factorResult = assessRiskFactors(clause, contractText);
            double multiplier = factorResult.multiplier();
            int score = (int) Math.min(100, Math.round(baseWeight * 4 * multiplier));
            RiskSeverity severity = RiskSeverity.fromScore(score);
            List<String> riskFactors = new ArrayList<>(factorResult.factors());
            riskFactors.add("Base weight " + baseWeight);
            if (factorResult.explanation() != null && !factorResult.explanation().isBlank()) {
                riskFactors.add(factorResult.explanation());
            }
            ClauseRisk clauseRisk = new ClauseRisk(
                clause.id(),
                type,
                score,
                severity,
                riskFactors
            );
            clauseRisks.add(clauseRisk);
            if (severity == RiskSeverity.CRITICAL || severity == RiskSeverity.HIGH) {
                items.add(new RiskItem(
                    type.getDisplayName() + " risk",
                    "Elevated risk detected for " + type.getDisplayName(),
                    severity,
                    "Review and negotiate " + type.getDisplayName() + " terms"
                ));
            }
        }

        int overallScore = clauseRisks.isEmpty() ? 0 : (int) Math.round(
            clauseRisks.stream().mapToInt(ClauseRisk::riskScore).average().orElse(0));
        RiskSeverity overallSeverity = RiskSeverity.fromScore(overallScore);

        List<String> missingProtections = new ArrayList<>();
        for (ClauseType type : ClauseType.values()) {
            if (!presentTypes.contains(type)) {
                missingProtections.add(type.getDisplayName());
            }
        }

        String summary = "Overall risk score: " + overallScore + " (" + overallSeverity + ")";

        List<ClauseRisk> sortedRisks = clauseRisks.stream()
            .sorted(Comparator.comparingInt(ClauseRisk::riskScore).reversed())
            .collect(Collectors.toList());

        return new RiskAssessment(overallScore, overallSeverity, sortedRisks, items, missingProtections, summary);
    }

    private RiskFactorResult assessRiskFactors(Clause clause, String contractText) {
        if (clause == null || clause.text() == null) {
            return new RiskFactorResult(1.0, List.of(), "");
        }
        try {
            RiskFactorResult result = chatClient.prompt()
                .user(buildPrompt(clause, contractText))
                .call()
                .entity(new ParameterizedTypeReference<RiskFactorResult>() {});
            if (result == null) {
                return new RiskFactorResult(1.0, List.of(), "");
            }
            double bounded = Math.max(0.5, Math.min(2.0, result.multiplier()));
            return new RiskFactorResult(bounded, result.factors() == null ? List.of() : result.factors(), result.explanation());
        } catch (Exception ex) {
            log.debug("Risk factor assessment fallback: {}", ex.getMessage());
            return new RiskFactorResult(1.0, List.of(), "");
        }
    }

    private String buildPrompt(Clause clause, String contractText) {
        String context = contractText == null ? "" : contractText;
        if (context.length() > 2000) {
            context = context.substring(0, 2000);
        }
        return """
            Assess the risk factors for the following clause in context of the contract.
            Return JSON with:
            - multiplier: number between 0.5 and 2.0
            - factors: array of short strings
            - explanation: short sentence

            Clause type: %s
            Clause text: %s
                Contract excerpt: %s
                """.formatted(clause.type(), clause.text(), context);
    }

    private record RiskFactorResult(double multiplier, List<String> factors, String explanation) {
    }

    private int getBaseWeight(ClauseType type) {
        return switch (type) {
            case LIABILITY -> config.getRisk().getLiabilityWeight();
            case INDEMNITY -> config.getRisk().getIndemnityWeight();
            case TERMINATION -> config.getRisk().getTerminationWeight();
            default -> type.getBaseRiskWeight();
        };
    }
}
