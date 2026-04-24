package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.agent.impl.DocumentRiskAnalysisAgent;
import com.advansys.legal_ai_assistant.cache.CacheNames;
import com.advansys.legal_ai_assistant.cache.RedisCacheService;
import com.advansys.legal_ai_assistant.dto.DocumentType;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.dto.OverallAssessment;
import com.advansys.legal_ai_assistant.dto.RiskFinding;
import com.advansys.legal_ai_assistant.dto.RiskReportResponse;
import com.advansys.legal_ai_assistant.dto.Severity;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class BilingualRiskReportService {

    private static final Logger log = LoggerFactory.getLogger(BilingualRiskReportService.class);

    private final SessionDocumentStore documentStore;
    private final DocumentRiskAnalysisAgent riskAgent;
    private final ChatModel chatModel;
    private final RedisCacheService cacheService;

    public BilingualRiskReportService(SessionDocumentStore documentStore,
                                      DocumentRiskAnalysisAgent riskAgent,
                                      ChatModel chatModel,
                                      RedisCacheService cacheService) {
        this.documentStore = documentStore;
        this.riskAgent = riskAgent;
        this.chatModel = chatModel;
        this.cacheService = cacheService;
    }

    public RiskReportResponse generateRiskReport(String sessionId, String userId,
                                                  String documentId, LanguageCode outputLanguage) {
        SessionDocument document = documentStore.getDocument(sessionId, userId, documentId);
        if (document == null) {
            throw new BilingualSummaryService.DocumentNotFoundException("Document not found: " + documentId);
        }
        if (document.getStatus() != ProcessingStatus.COMPLETED) {
            throw new BilingualSummaryService.DocumentNotReadyException(
                "Document is not ready for analysis. Current status: " + document.getStatus());
        }

        String cacheKey = "risks:" + documentId + ":" + outputLanguage.name();
        Optional<RiskReportResponse> cached = cacheService.get(
            CacheNames.ANALYSIS, cacheKey, RiskReportResponse.class);
        if (cached.isPresent()) {
            log.info("Cache hit for risk report {}:{}", documentId, outputLanguage);
            return cached.get();
        }

        log.info("Generating bilingual risk report for document {} in {}", documentId, outputLanguage);

        DocumentType docType = document.effectiveType();
        String systemPrompt = riskAgent.getBilingualRiskPrompt(outputLanguage, docType);
        BeanOutputConverter<RiskFields> converter = new BeanOutputConverter<>(RiskFields.class);

        String userPrompt = """
            Analyze the following legal document for risks.
            
            Document content:
            ---
            %s
            ---
            
            %s
            """.formatted(document.getExtractedText(), converter.getFormat());

        Prompt prompt = new Prompt(List.of(
            new SystemMessage(systemPrompt),
            new UserMessage(userPrompt)
        ));

        String response = chatModel.call(prompt)
            .getResult()
            .getOutput()
            .getText();

        log.debug("Raw risk response: {}", response);

        RiskFields fields = converter.convert(response);
        List<RiskFinding> findings = fields.findings() != null ? fields.findings() : List.of();

        Map<String, Integer> counts = RiskReportResponse.computeCounts(findings);
        OverallAssessment assessment = RiskReportResponse.deriveAssessment(findings);

        String markdown = renderMarkdown(findings, assessment, outputLanguage, docType);

        String disclaimer = (outputLanguage == LanguageCode.AR)
            ? "**إخلاء المسؤولية**: هذا التحليل للأغراض المعلوماتية فقط ولا يشكل استشارة قانونية."
            : "**Disclaimer**: This risk analysis is for informational purposes only and does not constitute legal advice.";

        RiskReportResponse report = new RiskReportResponse(
            documentId, outputLanguage, docType, findings, counts, assessment,
            assessmentExplanation(assessment, counts, outputLanguage),
            markdown, disclaimer, Instant.now()
        );

        cacheService.put(CacheNames.ANALYSIS, cacheKey, report);
        log.info("Risk report cached for {}:{}", documentId, outputLanguage);

        return report;
    }

    private String assessmentExplanation(OverallAssessment assessment, Map<String, Integer> counts,
                                          LanguageCode lang) {
        if (lang == LanguageCode.AR) {
            return switch (assessment) {
                case HIGH_RISK -> "تم تحديد %d مخاطر عالية الخطورة تتطلب اهتمامًا فوريًا".formatted(counts.get("high"));
                case MEDIUM_RISK -> "تم تحديد %d مخاطر متوسطة تتطلب المراجعة".formatted(counts.get("medium"));
                case LOW_RISK -> "لم يتم تحديد مخاطر كبيرة";
            };
        }
        return switch (assessment) {
            case HIGH_RISK -> "%d high-severity risks identified requiring immediate attention".formatted(counts.get("high"));
            case MEDIUM_RISK -> "%d medium-severity risks identified requiring review".formatted(counts.get("medium"));
            case LOW_RISK -> "No significant risks identified";
        };
    }

    private String renderMarkdown(List<RiskFinding> findings, OverallAssessment assessment,
                                   LanguageCode lang, DocumentType docType) {
        StringBuilder md = new StringBuilder();
        boolean ar = lang == LanguageCode.AR;

        md.append(ar ? "# تقرير تحليل المخاطر\n\n" : "# Risk Analysis Report\n\n");

        String badge = switch (assessment) {
            case HIGH_RISK -> ar ? "🔴 **خطورة عالية**" : "🔴 **High Risk**";
            case MEDIUM_RISK -> ar ? "🟡 **خطورة متوسطة**" : "🟡 **Medium Risk**";
            case LOW_RISK -> ar ? "🟢 **خطورة منخفضة**" : "🟢 **Low Risk**";
        };
        md.append(ar ? "**التقييم العام:** " : "**Overall Assessment:** ").append(badge).append("\n\n");

        if (findings.isEmpty()) {
            md.append(ar ? "لم يتم العثور على مخاطر قانونية.\n" : "No legal risks found.\n");
            return md.toString();
        }

        for (RiskFinding f : findings) {
            String severityLabel = switch (f.severity()) {
                case HIGH -> ar ? "عالي" : "HIGH";
                case MEDIUM -> ar ? "متوسط" : "MEDIUM";
                case LOW -> ar ? "منخفض" : "LOW";
            };
            md.append("## ").append(f.id()).append(": ").append(f.title()).append("\n\n");
            md.append(ar ? "**الخطورة:** " : "**Severity:** ").append(severityLabel).append("\n\n");
            md.append(ar ? "**الفئة:** " : "**Category:** ").append(f.category()).append("\n\n");

            if (f.quotedSourcePassage() != null && !f.quotedSourcePassage().isBlank()) {
                md.append("> ").append(f.quotedSourcePassage().replace("\n", "\n> ")).append("\n\n");
            }
            if (f.sourceLocation() != null) {
                md.append(ar ? "**الموقع:** " : "**Source:** ").append(f.sourceLocation()).append("\n\n");
            }
            md.append(f.explanation()).append("\n\n");

            if (f.mitigation() != null && !f.mitigation().isBlank()) {
                md.append(ar ? "**التخفيف:** " : "**Mitigation:** ").append(f.mitigation()).append("\n\n");
            }
            md.append("---\n\n");
        }

        return md.toString();
    }

    public record RiskFields(List<RiskFinding> findings) {
    }
}
