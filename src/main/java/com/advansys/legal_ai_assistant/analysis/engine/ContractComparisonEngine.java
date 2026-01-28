package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.ChangeSignificance;
import com.advansys.legal_ai_assistant.analysis.model.ClauseType;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonResult;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonSummary;
import com.advansys.legal_ai_assistant.analysis.model.DifferenceType;
import com.advansys.legal_ai_assistant.analysis.model.DocumentDifference;
import com.advansys.legal_ai_assistant.analysis.model.RiskImpact;
import com.github.difflib.DiffUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import com.github.difflib.patch.AbstractDelta;
import com.github.difflib.patch.Patch;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Compares two contract versions and produces structured differences.
 */
@Component
public class ContractComparisonEngine {

    private static final Logger log = LoggerFactory.getLogger(ContractComparisonEngine.class);

    private final ChatClient chatClient;

    public ContractComparisonEngine(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public ComparisonResult compare(String documentAText, String documentBText) {
        log.debug("Comparing documents for differences");
        List<String> aLines = normalize(documentAText);
        List<String> bLines = normalize(documentBText);

        Patch<String> patch = DiffUtils.diff(aLines, bLines);
        List<DocumentDifference> differences = new ArrayList<>();

        for (AbstractDelta<String> delta : patch.getDeltas()) {
            switch (delta.getType()) {
                case INSERT -> differences.addAll(buildDifferences(delta, DifferenceType.ADDITION));
                case DELETE -> differences.addAll(buildDifferences(delta, DifferenceType.DELETION));
                case CHANGE -> differences.addAll(buildDifferences(delta, DifferenceType.MODIFICATION));
                default -> {
                }
            }
        }

        ComparisonSummary summary = buildSummary(differences);
        return new ComparisonResult(differences, summary, Instant.now());
    }

    private List<String> normalize(String text) {
        if (text == null) {
            return List.of();
        }
        return text.lines()
            .map(String::trim)
            .filter(line -> !line.isBlank())
            .collect(Collectors.toList());
    }

    private List<DocumentDifference> buildDifferences(AbstractDelta<String> delta, DifferenceType type) {
        List<DocumentDifference> differences = new ArrayList<>();
        List<String> sourceLines = delta.getSource().getLines();
        List<String> targetLines = delta.getTarget().getLines();

        int sourcePos = delta.getSource().getPosition();
        int targetPos = delta.getTarget().getPosition();

        int max = Math.max(sourceLines.size(), targetLines.size());
        for (int i = 0; i < max; i++) {
            String original = i < sourceLines.size() ? sourceLines.get(i) : null;
            String modified = i < targetLines.size() ? targetLines.get(i) : null;
            String content = modified != null ? modified : original;
            ClauseType clauseType = detectClauseType(content);
            ImpactAssessment assessment = assessImpact(type, original, modified);
            RiskImpact impact = assessment.riskImpact();
            ChangeSignificance significance = classifySignificance(content);

            differences.add(new DocumentDifference(
                UUID.randomUUID(),
                original == null ? null : sourcePos + i + 1,
                modified == null ? null : targetPos + i + 1,
                type,
                original,
                modified,
                clauseType,
                impact,
                assessment.explanation(),
                significance
            ));
        }
        return differences;
    }

    private ImpactAssessment assessImpact(DifferenceType type, String original, String modified) {
        try {
            ImpactAssessment assessment = chatClient.prompt()
                .user(buildImpactPrompt(type, original, modified))
                .call()
                .entity(new ParameterizedTypeReference<ImpactAssessment>() {});
            if (assessment != null && assessment.riskImpact() != null) {
                return assessment;
            }
        } catch (Exception ex) {
            log.debug("LLM impact assessment fallback: {}", ex.getMessage());
        }
        RiskImpact fallback = classifyImpact(type, modified != null ? modified : original);
        String explanation = fallback == RiskImpact.UNFAVORABLE ? "Potential adverse change" : "No significant risk impact";
        return new ImpactAssessment(fallback, explanation);
    }

    private String buildImpactPrompt(DifferenceType type, String original, String modified) {
        return """
            Assess the risk impact of the following contract change.
            Return JSON with:
            - riskImpact: FAVORABLE, UNFAVORABLE, or NEUTRAL
            - explanation: short sentence

            Change type: %s
            Original text: %s
            Modified text: %s
            """.formatted(type, original, modified);
    }

    private record ImpactAssessment(RiskImpact riskImpact, String explanation) {
    }

    private ClauseType detectClauseType(String content) {
        if (content == null) {
            return null;
        }
        String lower = content.toLowerCase(Locale.ENGLISH);
        for (ClauseType type : ClauseType.values()) {
            if (lower.contains(type.getDisplayName().toLowerCase(Locale.ENGLISH))) {
                return type;
            }
        }
        return null;
    }

    private RiskImpact classifyImpact(DifferenceType type, String content) {
        if (type == DifferenceType.DELETION) {
            return RiskImpact.UNFAVORABLE;
        }
        if (type == DifferenceType.ADDITION) {
            return RiskImpact.NEUTRAL;
        }
        if (content != null && content.toLowerCase(Locale.ENGLISH).contains("shall")) {
            return RiskImpact.UNFAVORABLE;
        }
        return RiskImpact.NEUTRAL;
    }

    private ChangeSignificance classifySignificance(String content) {
        if (content == null) {
            return ChangeSignificance.COSMETIC;
        }
        String lower = content.toLowerCase(Locale.ENGLISH);
        if (content.length() > 120 || lower.contains("shall") || lower.contains("must")) {
            return ChangeSignificance.MAJOR;
        }
        if (content.length() > 60) {
            return ChangeSignificance.MINOR;
        }
        return ChangeSignificance.COSMETIC;
    }

    private ComparisonSummary buildSummary(List<DocumentDifference> differences) {
        int additions = (int) differences.stream().filter(diff -> diff.type() == DifferenceType.ADDITION).count();
        int deletions = (int) differences.stream().filter(diff -> diff.type() == DifferenceType.DELETION).count();
        int modifications = (int) differences.stream().filter(diff -> diff.type() == DifferenceType.MODIFICATION).count();
        int favorable = (int) differences.stream().filter(diff -> diff.riskImpact() == RiskImpact.FAVORABLE).count();
        int unfavorable = (int) differences.stream().filter(diff -> diff.riskImpact() == RiskImpact.UNFAVORABLE).count();
        int neutral = (int) differences.stream().filter(diff -> diff.riskImpact() == RiskImpact.NEUTRAL).count();
        int major = (int) differences.stream().filter(diff -> diff.significance() == ChangeSignificance.MAJOR).count();
        int minor = (int) differences.stream().filter(diff -> diff.significance() == ChangeSignificance.MINOR).count();
        int cosmetic = (int) differences.stream().filter(diff -> diff.significance() == ChangeSignificance.COSMETIC).count();

        List<ClauseType> affectedTypes = differences.stream()
            .map(DocumentDifference::affectedClauseType)
            .filter(type -> type != null)
            .distinct()
            .collect(Collectors.toList());

        String assessment = "Detected " + differences.size() + " changes";

        return new ComparisonSummary(
            differences.size(),
            additions,
            deletions,
            modifications,
            favorable,
            unfavorable,
            neutral,
            major,
            minor,
            cosmetic,
            affectedTypes,
            assessment
        );
    }
}
