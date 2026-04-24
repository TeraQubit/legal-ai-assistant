package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.cache.CacheNames;
import com.advansys.legal_ai_assistant.cache.RedisCacheService;
import com.advansys.legal_ai_assistant.dto.BilingualSummaryResponse;
import com.advansys.legal_ai_assistant.dto.DocumentType;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.dto.MonetaryAmount;
import com.advansys.legal_ai_assistant.dto.NotableClause;
import com.advansys.legal_ai_assistant.dto.Party;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.prompt.BilingualSummaryPrompt;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.Optional;

@Service
public class BilingualSummaryService {

    private static final Logger log = LoggerFactory.getLogger(BilingualSummaryService.class);

    private final SessionDocumentStore documentStore;
    private final ChatModel chatModel;
    private final RedisCacheService cacheService;
    private final ObjectMapper objectMapper;

    public BilingualSummaryService(SessionDocumentStore documentStore,
                                   ChatModel chatModel,
                                   RedisCacheService cacheService,
                                   ObjectMapper objectMapper) {
        this.documentStore = documentStore;
        this.chatModel = chatModel;
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
    }

    public BilingualSummaryResponse generateSummary(String sessionId, String userId,
                                                     String documentId, LanguageCode outputLanguage) {
        SessionDocument document = documentStore.getDocument(sessionId, userId, documentId);
        if (document == null) {
            throw new DocumentNotFoundException("Document not found: " + documentId);
        }
        if (document.getStatus() != ProcessingStatus.COMPLETED) {
            throw new DocumentNotReadyException("Document is not ready for analysis. Current status: " + document.getStatus());
        }

        // Check cache
        String cacheKey = "summary:" + documentId + ":" + outputLanguage.name();
        Optional<BilingualSummaryResponse> cached = cacheService.get(
            CacheNames.ANALYSIS, cacheKey, BilingualSummaryResponse.class);
        if (cached.isPresent()) {
            log.info("Cache hit for summary {}:{}", documentId, outputLanguage);
            return cached.get();
        }

        log.info("Generating bilingual summary for document {} in {}", documentId, outputLanguage);

        // Build the prompt
        String systemPrompt = BilingualSummaryPrompt.forLanguage(outputLanguage);
        BeanOutputConverter<SummaryFields> converter = new BeanOutputConverter<>(SummaryFields.class);

        String userPrompt = """
            Analyze the following legal document and produce a structured summary.
            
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

        log.debug("Raw summary response: {}", response);

        SummaryFields fields = converter.convert(response);

        // Build the Markdown view
        String markdown = renderMarkdown(fields, outputLanguage, document.effectiveType());

        // Determine banner message
        String bannerMessage = null;
        if (document.effectiveType() == DocumentType.OTHER) {
            bannerMessage = (outputLanguage == LanguageCode.AR)
                ? "نوع المستند غير مدعوم — تم تطبيق التحليل بأفضل جهد ممكن"
                : "Unsupported document type — best-effort analysis applied";
        }

        BilingualSummaryResponse summaryResponse = new BilingualSummaryResponse(
            documentId,
            outputLanguage,
            document.effectiveType(),
            document.getClassificationConfidence() != null ? document.getClassificationConfidence() : 0.0,
            bannerMessage,
            fields.parties() != null ? fields.parties() : List.of(),
            fields.effectiveDate(),
            fields.terminationDate(),
            fields.termDescription(),
            fields.monetaryAmounts() != null ? fields.monetaryAmounts() : List.of(),
            fields.governingLaw(),
            fields.keyObligations() != null ? fields.keyObligations() : List.of(),
            fields.notableClauses() != null ? fields.notableClauses() : List.of(),
            markdown,
            fields.disclaimer() != null ? fields.disclaimer() : getDefaultDisclaimer(outputLanguage),
            Instant.now()
        );

        // Cache the result
        cacheService.put(CacheNames.ANALYSIS, cacheKey, summaryResponse);
        log.info("Summary cached for {}:{}", documentId, outputLanguage);

        return summaryResponse;
    }

    private String renderMarkdown(SummaryFields fields, LanguageCode lang, DocumentType docType) {
        StringBuilder md = new StringBuilder();

        if (lang == LanguageCode.AR) {
            md.append("# ملخص المستند\n\n");
        } else {
            md.append("# Document Summary\n\n");
        }

        // Parties
        if (fields.parties() != null && !fields.parties().isEmpty()) {
            md.append(lang == LanguageCode.AR ? "## الأطراف\n\n" : "## Parties\n\n");
            for (Party p : fields.parties()) {
                md.append("- **").append(p.name()).append("** — ").append(p.role()).append("\n");
            }
            md.append("\n");
        }

        // Dates
        if (fields.effectiveDate() != null) {
            md.append(lang == LanguageCode.AR ? "**تاريخ السريان:** " : "**Effective Date:** ");
            md.append(fields.effectiveDate()).append("\n\n");
        }
        if (fields.terminationDate() != null) {
            md.append(lang == LanguageCode.AR ? "**تاريخ الانتهاء:** " : "**Termination Date:** ");
            md.append(fields.terminationDate()).append("\n\n");
        }
        if (fields.termDescription() != null) {
            md.append(lang == LanguageCode.AR ? "**المدة:** " : "**Term:** ");
            md.append(fields.termDescription()).append("\n\n");
        }

        // Monetary amounts
        if (fields.monetaryAmounts() != null && !fields.monetaryAmounts().isEmpty()) {
            md.append(lang == LanguageCode.AR ? "## المبالغ المالية\n\n" : "## Monetary Amounts\n\n");
            for (MonetaryAmount m : fields.monetaryAmounts()) {
                md.append("- **").append(m.label()).append(":** ").append(m.amount());
                if (m.currency() != null) {
                    md.append(" ").append(m.currency());
                }
                md.append("\n");
            }
            md.append("\n");
        }

        // Governing law
        if (fields.governingLaw() != null) {
            md.append(lang == LanguageCode.AR ? "**القانون الحاكم:** " : "**Governing Law:** ");
            md.append(fields.governingLaw()).append("\n\n");
        }

        // Key obligations
        if (fields.keyObligations() != null && !fields.keyObligations().isEmpty()) {
            md.append(lang == LanguageCode.AR ? "## الالتزامات الرئيسية\n\n" : "## Key Obligations\n\n");
            for (int i = 0; i < fields.keyObligations().size(); i++) {
                md.append((i + 1)).append(". ").append(fields.keyObligations().get(i)).append("\n");
            }
            md.append("\n");
        }

        // Notable clauses
        if (fields.notableClauses() != null && !fields.notableClauses().isEmpty()) {
            md.append(lang == LanguageCode.AR ? "## البنود البارزة\n\n" : "## Notable Clauses\n\n");
            for (NotableClause c : fields.notableClauses()) {
                md.append("### ").append(c.title());
                if (c.sourceLocation() != null) {
                    md.append(" (").append(c.sourceLocation()).append(")");
                }
                md.append("\n\n").append(c.summary()).append("\n\n");
            }
        }

        // Disclaimer
        md.append("---\n\n");
        md.append("*").append(fields.disclaimer() != null ? fields.disclaimer() : getDefaultDisclaimer(lang)).append("*\n");

        return md.toString();
    }

    private String getDefaultDisclaimer(LanguageCode lang) {
        if (lang == LanguageCode.AR) {
            return "هذا الملخص تم إنشاؤه بواسطة الذكاء الاصطناعي لأغراض إعلامية فقط. "
                + "لا يشكل استشارة قانونية. يرجى استشارة محامٍ مؤهل للحصول على إرشادات قانونية خاصة بوضعك.";
        }
        return "This summary is generated by AI for informational purposes only. "
            + "It does not constitute legal advice. Please consult a qualified attorney for "
            + "legal guidance specific to your situation.";
    }

    // Internal record used by BeanOutputConverter to parse the LLM response
    public record SummaryFields(
        List<Party> parties,
        String effectiveDate,
        String terminationDate,
        String termDescription,
        List<MonetaryAmount> monetaryAmounts,
        String governingLaw,
        List<String> keyObligations,
        List<NotableClause> notableClauses,
        String disclaimer
    ) {}

    public static class DocumentNotFoundException extends RuntimeException {
        public DocumentNotFoundException(String message) {
            super(message);
        }
    }

    public static class DocumentNotReadyException extends RuntimeException {
        public DocumentNotReadyException(String message) {
            super(message);
        }
    }
}
