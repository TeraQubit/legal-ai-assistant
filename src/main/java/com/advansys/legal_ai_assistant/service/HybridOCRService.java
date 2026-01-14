package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Hybrid text extraction service that supports multiple extraction methods:
 * - Tika: Primary method for text-based documents
 * - Claude: AI-powered PDF to Markdown conversion for complex documents
 * - OpenAI: AI-powered PDF to Markdown conversion via image processing
 * - Gemini: AI-powered PDF to Markdown conversion with native PDF support
 */
@Service
public class HybridOCRService {

    private static final Logger log = LoggerFactory.getLogger(HybridOCRService.class);

    private static final String EXTRACTION_METHOD_TIKA = "tika";
    private static final String EXTRACTION_METHOD_CLAUDE = "claude";
    private static final String EXTRACTION_METHOD_OPENAI = "openai";
    private static final String EXTRACTION_METHOD_GEMINI = "gemini";

    private final DocumentParserService tikaParser;
    private final ClaudePDFExtractionService claudeExtractionService;
    private final OpenAIPDFExtractionService openAIExtractionService;
    private final GeminiPDFExtractionService geminiExtractionService;
    private final int minTextThreshold;
    private final ExtractionStrategy defaultStrategy;

    public HybridOCRService(
            DocumentParserService tikaParser,
            ClaudePDFExtractionService claudeExtractionService,
            OpenAIPDFExtractionService openAIExtractionService,
            GeminiPDFExtractionService geminiExtractionService,
            @Value("${extraction.min-text-threshold:50}") int minTextThreshold,
            @Value("${extraction.default-strategy:auto}") String defaultStrategy) {
        this.tikaParser = tikaParser;
        this.claudeExtractionService = claudeExtractionService;
        this.openAIExtractionService = openAIExtractionService;
        this.geminiExtractionService = geminiExtractionService;
        this.minTextThreshold = minTextThreshold;
        this.defaultStrategy = ExtractionStrategy.fromValue(defaultStrategy);

        log.info("HybridOCRService initialized with default strategy: {}", this.defaultStrategy);
    }

    /**
     * Extracts text from a document using a hybrid approach with the default strategy.
     */
    public ExtractionResult extractText(Resource resource, String contentType) {
        return extractText(resource, contentType, defaultStrategy);
    }

    /**
     * Extracts text from a document using the specified extraction strategy.
     */
    public ExtractionResult extractText(Resource resource, String contentType, ExtractionStrategy strategy) {
        log.info("========== HYBRID TEXT EXTRACTION STARTED ==========");
        log.info("File: {}", resource.getFilename());
        log.info("Content type: {}", contentType);
        log.info("Strategy: {}", strategy);

        boolean isPdf = isPdfFile(contentType, resource.getFilename());

        switch (strategy) {
            case CLAUDE:
                if (isPdf) {
                    return extractWithClaude(resource);
                }
                log.warn("Claude extraction only supports PDF files, falling back to Tika");
                return extractWithTika(resource);

            case TIKA:
                return extractWithTika(resource);

            case OPENAI:
                if (isPdf) {
                    return extractWithOpenAI(resource);
                }
                log.warn("OpenAI extraction only supports PDF files, falling back to Tika");
                return extractWithTika(resource);

            case GEMINI:
                if (isPdf) {
                    return extractWithGemini(resource);
                }
                log.warn("Gemini extraction only supports PDF files, falling back to Tika");
                return extractWithTika(resource);

            case AUTO:
            default:
                return extractWithAutoStrategy(resource, contentType, isPdf);
        }
    }

    private ExtractionResult extractWithClaude(Resource resource) {
        log.info("Using Claude for PDF to Markdown extraction...");

        if (!claudeExtractionService.isEnabled()) {
            log.warn("Claude PDF extraction is disabled");
            return new ExtractionResult(false, null, EXTRACTION_METHOD_CLAUDE, 0,
                "Claude PDF extraction is disabled");
        }

        ClaudePDFExtractionService.ExtractionResult claudeResult =
            claudeExtractionService.extractToMarkdown(resource);

        if (claudeResult.success() && claudeResult.hasContent()) {
            log.info("Claude extraction successful: {} characters", claudeResult.getContentLength());
            return new ExtractionResult(true, claudeResult.markdown(), EXTRACTION_METHOD_CLAUDE, 1, null);
        }

        log.warn("Claude extraction failed: {}", claudeResult.error());
        return new ExtractionResult(false, null, EXTRACTION_METHOD_CLAUDE, 0, claudeResult.error());
    }

    private ExtractionResult extractWithOpenAI(Resource resource) {
        log.info("Using OpenAI for PDF to Markdown extraction...");

        if (!openAIExtractionService.isEnabled()) {
            log.warn("OpenAI PDF extraction is disabled");
            return new ExtractionResult(false, null, EXTRACTION_METHOD_OPENAI, 0,
                "OpenAI PDF extraction is disabled");
        }

        OpenAIPDFExtractionService.ExtractionResult openAIResult =
            openAIExtractionService.extractToMarkdown(resource);

        if (openAIResult.success() && openAIResult.hasContent()) {
            log.info("OpenAI extraction successful: {} characters", openAIResult.getContentLength());
            return new ExtractionResult(true, openAIResult.markdown(), EXTRACTION_METHOD_OPENAI, 1, null);
        }

        log.warn("OpenAI extraction failed: {}", openAIResult.error());
        return new ExtractionResult(false, null, EXTRACTION_METHOD_OPENAI, 0, openAIResult.error());
    }

    private ExtractionResult extractWithGemini(Resource resource) {
        log.info("Using Gemini for PDF to Markdown extraction...");

        if (!geminiExtractionService.isEnabled()) {
            log.warn("Gemini PDF extraction is disabled");
            return new ExtractionResult(false, null, EXTRACTION_METHOD_GEMINI, 0,
                "Gemini PDF extraction is disabled");
        }

        GeminiPDFExtractionService.ExtractionResult geminiResult =
            geminiExtractionService.extractToMarkdown(resource);

        if (geminiResult.success() && geminiResult.hasContent()) {
            log.info("Gemini extraction successful: {} characters", geminiResult.getContentLength());
            return new ExtractionResult(true, geminiResult.markdown(), EXTRACTION_METHOD_GEMINI, 1, null);
        }

        log.warn("Gemini extraction failed: {}", geminiResult.error());
        return new ExtractionResult(false, null, EXTRACTION_METHOD_GEMINI, 0, geminiResult.error());
    }

    private ExtractionResult extractWithTika(Resource resource) {
        log.info("Using Tika for text extraction...");
        long startTime = System.currentTimeMillis();

        try {
            List<Document> documents = tikaParser.parseDocument(resource);
            int pageCount = documents.size();
            String text = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));

            long duration = System.currentTimeMillis() - startTime;
            log.info("Tika extraction completed in {}ms: {} characters from {} pages",
                duration, text.length(), pageCount);

            logTextPreview("TIKA", text);

            return new ExtractionResult(true, text, EXTRACTION_METHOD_TIKA, pageCount, null);
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("Tika extraction failed after {}ms: {}", duration, e.getMessage());
            return new ExtractionResult(false, null, EXTRACTION_METHOD_TIKA, 0, e.getMessage());
        }
    }

    private ExtractionResult extractWithAutoStrategy(Resource resource, String contentType, boolean isPdf) {
        log.info("Using AUTO strategy for extraction...");

        // Try Tika first
        ExtractionResult tikaResult = extractWithTika(resource);

        if (tikaResult.success()) {
            if (!isPdf || !isTextExtractionPoor(tikaResult.text(), tikaResult.pageCount())) {
                log.info("Tika extraction quality is good, using Tika result");
                return tikaResult;
            }
            log.info("Tika extraction quality is poor, trying AI extraction...");
        }

        // For PDFs with poor Tika extraction, try Gemini (or other AI services)
        if (isPdf && geminiExtractionService.isEnabled()) {
            ExtractionResult geminiResult = extractWithGemini(resource);
            if (geminiResult.success()) {
                return geminiResult;
            }
        }

        // Return Tika result if it had any success
        if (tikaResult.success() && tikaResult.text() != null) {
            log.info("Falling back to Tika result (best available)");
            return tikaResult;
        }

        log.error("All extraction methods failed");
        return new ExtractionResult(false, null, null, 0, "All extraction methods failed");
    }

    private void logTextPreview(String method, String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        log.info("========== {} EXTRACTED TEXT PREVIEW (START) ==========", method);
        if (text.length() <= 2000) {
            log.info("Full text:\n{}", text);
        } else {
            log.info("Text (first 1000 chars):\n{}", text.substring(0, 1000));
            log.info("... [truncated, {} total chars] ...", text.length());
        }
        log.info("========== {} EXTRACTED TEXT PREVIEW (END) ==========", method);
    }

    private boolean isTextExtractionPoor(String text, int pageCount) {
        if (text == null || text.isBlank()) {
            return true;
        }

        int totalChars = text.trim().length();
        int pages = Math.max(1, pageCount);
        int charsPerPage = totalChars / pages;

        boolean isPoor = charsPerPage < minTextThreshold;
        log.info("Text quality: {} chars/page (threshold: {}), quality: {}",
            charsPerPage, minTextThreshold, isPoor ? "POOR" : "GOOD");

        return isPoor;
    }

    private boolean isPdfFile(String contentType, String filename) {
        if ("application/pdf".equals(contentType)) {
            return true;
        }
        return filename != null && filename.toLowerCase().endsWith(".pdf");
    }

    public record ExtractionResult(
        boolean success,
        String text,
        String extractionMethod,
        int pageCount,
        String error
    ) {
        public boolean hasText() {
            return text != null && !text.isBlank();
        }

        public int getTextLength() {
            return text != null ? text.length() : 0;
        }
    }
}
