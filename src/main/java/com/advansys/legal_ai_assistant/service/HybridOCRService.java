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
 * Hybrid text extraction service that uses Tika as primary method
 * and falls back to PaddleOCR for scanned/image-based PDFs.
 */
@Service
public class HybridOCRService {

    private static final Logger log = LoggerFactory.getLogger(HybridOCRService.class);

    private static final String EXTRACTION_METHOD_TIKA = "tika";
    private static final String EXTRACTION_METHOD_PADDLEOCR = "paddleocr";

    private final DocumentParserService tikaParser;
    private final PaddleOCRClient paddleOCRClient;
    private final int minTextThreshold;

    public HybridOCRService(
            DocumentParserService tikaParser,
            PaddleOCRClient paddleOCRClient,
            @Value("${paddleocr.min-text-threshold:50}") int minTextThreshold) {
        this.tikaParser = tikaParser;
        this.paddleOCRClient = paddleOCRClient;
        this.minTextThreshold = minTextThreshold;
    }

    /**
     * Extracts text from a document using a hybrid approach.
     *
     * For PDF files:
     * 1. First tries Tika for text extraction
     * 2. If Tika extracts insufficient text (below threshold per page), falls back to PaddleOCR
     *
     * For other file types (DOCX, TXT):
     * Uses Tika only (OCR not applicable)
     *
     * @param resource The file resource to process
     * @param contentType The MIME type of the file
     * @return ExtractionResult containing extracted text and metadata
     */
    public ExtractionResult extractText(Resource resource, String contentType) {
        log.info("========== HYBRID TEXT EXTRACTION STARTED ==========");
        log.info("File: {}", resource.getFilename());
        log.info("Content type: {}", contentType);

        String tikaText = null;
        int pageCount = 1;
        boolean tikaFailed = false;

        // Step 1: Try Tika extraction
        log.info("Step 1: Attempting Tika text extraction...");
        long tikaStartTime = System.currentTimeMillis();
        try {
            List<Document> documents = tikaParser.parseDocument(resource);
            pageCount = documents.size();
            tikaText = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));

            long tikaDuration = System.currentTimeMillis() - tikaStartTime;
            log.info("Tika extraction completed in {}ms", tikaDuration);
            log.info("Tika result: {} characters extracted from {} pages",
                tikaText.length(), pageCount);
            log.debug("Characters per page: {}", pageCount > 0 ? tikaText.length() / pageCount : 0);

            // Log extracted text preview
            if (tikaText.length() > 0) {
                log.info("========== TIKA EXTRACTED TEXT PREVIEW (START) ==========");
                if (tikaText.length() <= 2000) {
                    log.info("Tika full text:\n{}", tikaText);
                } else {
                    log.info("Tika text (first 1000 chars):\n{}",
                        tikaText.substring(0, 1000));
                    log.info("... [Tika text truncated, {} total chars] ...", tikaText.length());
                }
                log.info("========== TIKA EXTRACTED TEXT PREVIEW (END) ==========");
            }

        } catch (Exception e) {
            long tikaDuration = System.currentTimeMillis() - tikaStartTime;
            log.warn("Tika parsing failed for {} after {}ms: {} - {}",
                resource.getFilename(), tikaDuration, e.getClass().getSimpleName(), e.getMessage());
            tikaFailed = true;
        }

        // Step 2: Check if OCR is needed (only for PDFs)
        boolean isPdf = isPdfFile(contentType, resource.getFilename());
        log.debug("Is PDF file: {}", isPdf);

        boolean needsOcr = tikaFailed || (isPdf && isTextExtractionPoor(tikaText, pageCount));
        log.info("OCR needed: {} (Tika failed: {}, poor extraction: {})",
            needsOcr, tikaFailed, isPdf && isTextExtractionPoor(tikaText, pageCount));

        if (needsOcr && isPdf) {
            log.info("Step 2: Text extraction insufficient, attempting PaddleOCR...");

            ExtractionResult ocrResult = attemptOcr(resource, contentType);
            if (ocrResult != null && ocrResult.success()) {
                log.info("========== OCR EXTRACTED TEXT PREVIEW (START) ==========");
                if (ocrResult.text().length() <= 2000) {
                    log.info("OCR full text:\n{}", ocrResult.text());
                } else {
                    log.info("OCR text (first 1000 chars):\n{}",
                        ocrResult.text().substring(0, 1000));
                    log.info("... [OCR text truncated, {} total chars] ...", ocrResult.text().length());
                }
                log.info("========== OCR EXTRACTED TEXT PREVIEW (END) ==========");
                log.info("========== HYBRID TEXT EXTRACTION COMPLETE (OCR) ==========");
                return ocrResult;
            }

            // OCR failed, fall back to Tika result if available
            if (!tikaFailed && tikaText != null) {
                log.info("OCR failed, falling back to Tika result for: {}", resource.getFilename());
                log.info("========== HYBRID TEXT EXTRACTION COMPLETE (TIKA FALLBACK) ==========");
                return new ExtractionResult(true, tikaText, EXTRACTION_METHOD_TIKA, pageCount, null);
            }

            // Both methods failed
            String error = "Both Tika and OCR failed to extract text";
            if (ocrResult != null && ocrResult.error() != null) {
                error += ": " + ocrResult.error();
            }
            log.error("Text extraction failed completely: {}", error);
            log.info("========== HYBRID TEXT EXTRACTION FAILED ==========");
            return new ExtractionResult(false, null, null, 0, error);
        }

        // Step 3: Return Tika result
        if (tikaText != null) {
            log.info("Using Tika extraction result (OCR not needed)");
            log.info("========== HYBRID TEXT EXTRACTION COMPLETE (TIKA) ==========");
            return new ExtractionResult(true, tikaText, EXTRACTION_METHOD_TIKA, pageCount, null);
        }

        log.error("Failed to extract text from document - no extraction method succeeded");
        log.info("========== HYBRID TEXT EXTRACTION FAILED ==========");
        return new ExtractionResult(false, null, null, 0, "Failed to extract text from document");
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
