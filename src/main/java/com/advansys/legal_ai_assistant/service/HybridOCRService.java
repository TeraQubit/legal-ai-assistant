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
 * - PaddleOCR: Fallback for scanned/image-based PDFs
 * - Claude: AI-powered PDF to Markdown conversion for complex documents
 */
@Service
public class HybridOCRService {

    private static final Logger log = LoggerFactory.getLogger(HybridOCRService.class);

    private static final String EXTRACTION_METHOD_TIKA = "tika";
    private static final String EXTRACTION_METHOD_PADDLEOCR = "paddleocr";
    private static final String EXTRACTION_METHOD_CLAUDE = "claude";

    private final DocumentParserService tikaParser;
    private final PaddleOCRClient paddleOCRClient;
    private final ClaudePDFExtractionService claudeExtractionService;
    private final int minTextThreshold;
    private final ExtractionStrategy defaultStrategy;

    public HybridOCRService(
            DocumentParserService tikaParser,
            PaddleOCRClient paddleOCRClient,
            ClaudePDFExtractionService claudeExtractionService,
            @Value("${paddleocr.min-text-threshold:50}") int minTextThreshold,
            @Value("${extraction.default-strategy:auto}") String defaultStrategy) {
        this.tikaParser = tikaParser;
        this.paddleOCRClient = paddleOCRClient;
        this.claudeExtractionService = claudeExtractionService;
        this.minTextThreshold = minTextThreshold;
        this.defaultStrategy = ExtractionStrategy.fromValue(defaultStrategy);

        log.info("HybridOCRService initialized with default strategy: {}", this.defaultStrategy);
    }

    /**
     * Extracts text from a document using a hybrid approach with the default strategy.
     *
     * @param resource The file resource to process
     * @param contentType The MIME type of the file
     * @return ExtractionResult containing extracted text and metadata
     */
    public ExtractionResult extractText(Resource resource, String contentType) {
        return extractText(resource, contentType, defaultStrategy);
    }

    /**
     * Extracts text from a document using the specified extraction strategy.
     *
     * Strategies:
     * - CLAUDE: Uses Claude AI for PDF to Markdown conversion (best quality)
     * - TIKA: Uses Apache Tika (fast, for text-based documents)
     * - PADDLE_OCR: Uses PaddleOCR (for scanned documents)
     * - AUTO: Tries Tika first, falls back to PaddleOCR for poor extractions
     *
     * @param resource The file resource to process
     * @param contentType The MIME type of the file
     * @param strategy The extraction strategy to use
     * @return ExtractionResult containing extracted text and metadata
     */
    public ExtractionResult extractText(Resource resource, String contentType, ExtractionStrategy strategy) {
        log.info("========== HYBRID TEXT EXTRACTION STARTED ==========");
        log.info("File: {}", resource.getFilename());
        log.info("Content type: {}", contentType);
        log.info("Strategy: {}", strategy);

        boolean isPdf = isPdfFile(contentType, resource.getFilename());

        // Handle specific strategy requests
        switch (strategy) {
            case CLAUDE:
                if (isPdf) {
                    return extractWithClaude(resource);
                }
                log.warn("Claude extraction only supports PDF files, falling back to Tika");
                return extractWithTika(resource);

            case TIKA:
                return extractWithTika(resource);

            case PADDLE_OCR:
                if (isPdf) {
                    ExtractionResult ocrResult = attemptOcr(resource, contentType);
                    if (ocrResult != null && ocrResult.success()) {
                        return ocrResult;
                    }
                }
                log.warn("PaddleOCR extraction failed or not applicable, falling back to Tika");
                return extractWithTika(resource);

            case AUTO:
            default:
                return extractWithAutoStrategy(resource, contentType, isPdf);
        }
    }

    /**
     * Extracts text using Claude AI (PDF to Markdown conversion).
     */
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

    /**
     * Extracts text using Apache Tika.
     */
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

    /**
     * Extracts text using AUTO strategy (Tika first, then PaddleOCR if needed).
     */
    private ExtractionResult extractWithAutoStrategy(Resource resource, String contentType, boolean isPdf) {
        log.info("Using AUTO strategy for extraction...");

        // Step 1: Try Tika
        ExtractionResult tikaResult = extractWithTika(resource);

        if (tikaResult.success()) {
            // Check if extraction quality is good enough
            if (!isPdf || !isTextExtractionPoor(tikaResult.text(), tikaResult.pageCount())) {
                log.info("Tika extraction quality is good, using Tika result");
                return tikaResult;
            }
            log.info("Tika extraction quality is poor, trying alternatives...");
        }

        // Step 2: For PDFs with poor Tika extraction, try PaddleOCR
        if (isPdf) {
            ExtractionResult ocrResult = attemptOcr(resource, contentType);
            if (ocrResult != null && ocrResult.success()) {
                log.info("PaddleOCR extraction successful");
                return ocrResult;
            }
        }

        // Step 3: Return Tika result if it had any success
        if (tikaResult.success() && tikaResult.text() != null) {
            log.info("Falling back to Tika result (best available)");
            return tikaResult;
        }

        log.error("All extraction methods failed");
        return new ExtractionResult(false, null, null, 0, "All extraction methods failed");
    }

    /**
     * Logs a preview of extracted text.
     */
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

    private ExtractionResult attemptOcr(Resource resource, String contentType) {
        log.info("Checking PaddleOCR availability...");

        if (!paddleOCRClient.isEnabled()) {
            log.info("PaddleOCR is disabled in configuration");
            return null;
        }
        log.debug("PaddleOCR is enabled");

        if (!paddleOCRClient.isAvailable()) {
            log.warn("PaddleOCR service is not available (health check failed)");
            return null;
        }
        log.info("PaddleOCR service is available");

        try {
            log.info("Sending document to PaddleOCR for processing...");
            long ocrStartTime = System.currentTimeMillis();

            PaddleOCRClient.OCRResult ocrResult = paddleOCRClient.performOCR(resource, contentType);

            long ocrDuration = System.currentTimeMillis() - ocrStartTime;
            log.info("PaddleOCR processing completed in {}ms", ocrDuration);

            if (ocrResult.success() && ocrResult.hasText()) {
                log.info("OCR extraction successful:");
                log.info("  - Pages: {}", ocrResult.pages());
                log.info("  - Characters: {}", ocrResult.getTextLength());
                log.info("  - Confidence: {}", ocrResult.confidence());
                log.info("  - Processing time: {}ms", ocrDuration);

                return new ExtractionResult(
                    true,
                    ocrResult.text(),
                    EXTRACTION_METHOD_PADDLEOCR,
                    ocrResult.pages(),
                    null
                );
            } else {
                log.warn("OCR returned no text. Success: {}, Has text: {}, Error: {}",
                    ocrResult.success(), ocrResult.hasText(), ocrResult.error());
                return new ExtractionResult(false, null, EXTRACTION_METHOD_PADDLEOCR, 0, ocrResult.error());
            }
        } catch (Exception e) {
            log.error("OCR processing error: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            return new ExtractionResult(false, null, EXTRACTION_METHOD_PADDLEOCR, 0, e.getMessage());
        }
    }

    /**
     * Checks if the text extraction from Tika is poor (likely a scanned document).
     */
    private boolean isTextExtractionPoor(String text, int pageCount) {
        log.debug("Evaluating text extraction quality...");

        if (text == null || text.isBlank()) {
            log.info("Text extraction quality: POOR (no text or blank text)");
            return true;
        }

        // Calculate characters per page
        int totalChars = text.trim().length();
        int pages = Math.max(1, pageCount);
        int charsPerPage = totalChars / pages;

        boolean isPoor = charsPerPage < minTextThreshold;

        log.info("Text extraction quality analysis:");
        log.info("  - Total characters: {}", totalChars);
        log.info("  - Page count: {}", pages);
        log.info("  - Characters per page: {}", charsPerPage);
        log.info("  - Threshold: {} chars/page", minTextThreshold);
        log.info("  - Quality: {}", isPoor ? "POOR (below threshold, OCR recommended)" : "GOOD (above threshold)");

        return isPoor;
    }

    /**
     * Checks if the file is a PDF based on content type and filename.
     */
    private boolean isPdfFile(String contentType, String filename) {
        if ("application/pdf".equals(contentType)) {
            return true;
        }
        if (filename != null && filename.toLowerCase().endsWith(".pdf")) {
            return true;
        }
        return false;
    }

    /**
     * Result of text extraction operation.
     */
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
