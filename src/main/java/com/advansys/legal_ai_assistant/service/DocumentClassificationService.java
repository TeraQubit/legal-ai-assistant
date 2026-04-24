package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.dto.DocumentClassification;
import com.advansys.legal_ai_assistant.dto.DocumentType;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class DocumentClassificationService {

    private static final Logger log = LoggerFactory.getLogger(DocumentClassificationService.class);

    private static final Map<DocumentType, List<Pattern>> EN_KEYWORDS = Map.of(
        DocumentType.INVESTMENT, List.of(
            Pattern.compile("(?i)\\binvestment\\b"), Pattern.compile("(?i)\\bshareholder\\b"),
            Pattern.compile("(?i)\\bequity\\b"), Pattern.compile("(?i)\\bdividend\\b"),
            Pattern.compile("(?i)\\bcapital\\s+contribution\\b"), Pattern.compile("(?i)\\bsecurities\\b")
        ),
        DocumentType.CONTRACT, List.of(
            Pattern.compile("(?i)\\bcontract\\b"), Pattern.compile("(?i)\\bagreement\\b"),
            Pattern.compile("(?i)\\bterms\\s+and\\s+conditions\\b"), Pattern.compile("(?i)\\bparties\\b"),
            Pattern.compile("(?i)\\bobligation\\b"), Pattern.compile("(?i)\\bservice\\s+agreement\\b")
        ),
        DocumentType.NDA, List.of(
            Pattern.compile("(?i)\\bnon-disclosure\\b"), Pattern.compile("(?i)\\bconfidential(?:ity)?\\b"),
            Pattern.compile("(?i)\\bNDA\\b"), Pattern.compile("(?i)\\btrade\\s+secret\\b"),
            Pattern.compile("(?i)\\bproprietary\\s+information\\b")
        )
    );

    private static final Map<DocumentType, List<Pattern>> AR_KEYWORDS = Map.of(
        DocumentType.INVESTMENT, List.of(
            Pattern.compile("استثمار"), Pattern.compile("مساهم"),
            Pattern.compile("حقوق\\s*ملكية"), Pattern.compile("أرباح"),
            Pattern.compile("رأس\\s*المال"), Pattern.compile("أوراق\\s*مالية")
        ),
        DocumentType.CONTRACT, List.of(
            Pattern.compile("عقد"), Pattern.compile("اتفاقية"),
            Pattern.compile("الشروط\\s*والأحكام"), Pattern.compile("الأطراف"),
            Pattern.compile("التزام"), Pattern.compile("اتفاقية\\s*خدمة")
        ),
        DocumentType.NDA, List.of(
            Pattern.compile("عدم\\s*إفشاء"), Pattern.compile("سري"),
            Pattern.compile("معلومات\\s*سرية"), Pattern.compile("أسرار\\s*تجارية")
        )
    );

    private final ChatModel chatModel;
    private final double llmFallbackThreshold;

    public DocumentClassificationService(
            ChatModel chatModel,
            @Value("${bilingual.classification.llm-fallback-threshold:0.6}") double llmFallbackThreshold) {
        this.chatModel = chatModel;
        this.llmFallbackThreshold = llmFallbackThreshold;
    }

    public DocumentClassification classify(String text, LanguageCode language) {
        if (text == null || text.isBlank()) {
            return DocumentClassification.of(language, DocumentType.OTHER, 0.0);
        }

        String sample = text.length() > 3000 ? text.substring(0, 3000) : text;

        // Keyword-based classification
        KeywordResult keywordResult = keywordClassify(sample);

        if (keywordResult.confidence >= llmFallbackThreshold) {
            log.info("Keyword classification: {} with confidence {}", keywordResult.type, keywordResult.confidence);
            return DocumentClassification.of(language, keywordResult.type, keywordResult.confidence);
        }

        // LLM fallback for low-confidence keyword matches
        log.info("Keyword confidence {} below threshold {}, using LLM fallback",
            keywordResult.confidence, llmFallbackThreshold);
        return llmClassify(sample, language);
    }

    private KeywordResult keywordClassify(String text) {
        DocumentType bestType = DocumentType.OTHER;
        int bestCount = 0;
        int totalMatches = 0;

        for (var entry : EN_KEYWORDS.entrySet()) {
            int count = countMatches(text, entry.getValue());
            totalMatches += count;
            if (count > bestCount) {
                bestCount = count;
                bestType = entry.getKey();
            }
        }
        for (var entry : AR_KEYWORDS.entrySet()) {
            int count = countMatches(text, entry.getValue());
            totalMatches += count;
            if (count > bestCount) {
                bestCount = count;
                bestType = entry.getKey();
            }
        }

        if (bestCount == 0) {
            return new KeywordResult(DocumentType.OTHER, 0.0);
        }

        double confidence = Math.min(1.0, bestCount * 0.2);
        return new KeywordResult(bestType, confidence);
    }

    private int countMatches(String text, List<Pattern> patterns) {
        int count = 0;
        for (Pattern p : patterns) {
            if (p.matcher(text).find()) {
                count++;
            }
        }
        return count;
    }

    private DocumentClassification llmClassify(String sample, LanguageCode language) {
        try {
            String systemPrompt = """
                Classify the following legal document into exactly one of these types:
                INVESTMENT, CONTRACT, NDA, OTHER
                
                Respond with EXACTLY one line in this format:
                TYPE|CONFIDENCE
                
                Where TYPE is one of: INVESTMENT, CONTRACT, NDA, OTHER
                And CONFIDENCE is a decimal between 0.0 and 1.0.
                
                Examples:
                CONTRACT|0.85
                NDA|0.92
                OTHER|0.40
                """;

            Prompt prompt = new Prompt(List.of(
                new SystemMessage(systemPrompt),
                new UserMessage("Document text:\n" + sample)
            ));

            String response = chatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText()
                .trim();

            log.debug("LLM classification response: {}", response);

            String[] parts = response.split("\\|", 2);
            DocumentType type = parseType(parts[0].trim());
            double confidence = parts.length > 1 ? Double.parseDouble(parts[1].trim()) : 0.5;
            confidence = Math.max(0.0, Math.min(1.0, confidence));

            return DocumentClassification.of(language, type, confidence);
        } catch (Exception e) {
            log.error("LLM classification failed: {}", e.getMessage());
            return DocumentClassification.of(language, DocumentType.OTHER, 0.0);
        }
    }

    private DocumentType parseType(String raw) {
        try {
            return DocumentType.valueOf(raw.toUpperCase().replaceAll("[^A-Z_]", ""));
        } catch (IllegalArgumentException e) {
            return DocumentType.OTHER;
        }
    }

    private record KeywordResult(DocumentType type, double confidence) {}
}
