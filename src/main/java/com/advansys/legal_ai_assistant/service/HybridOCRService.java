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
        log.info("Starting text extraction for file: {}, type: {}", resource.getFilename(), contentType);

        String tikaText = null;
        int pageCount = 1;
        boolean tikaFailed = false;

        // Step 1: Try Tika extraction
        try {
            List<Document> documents = tikaParser.parseDocument(resource);
            pageCount = documents.size();
            tikaText = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));

            log.debug("Tika extracted {} characters from {} pages",
                tikaText.length(), pageCount);

        } catch (Exception e) {
            log.warn("Tika parsing failed for {}: {}", resource.getFilename(), e.getMessage());
            tikaFailed = true;
        }

        // Step 2: Check if OCR is needed (only for PDFs)
        boolean isPdf = isPdfFile(contentType, resource.getFilename());
        boolean needsOcr = tikaFailed || (isPdf && isTextExtractionPoor(tikaText, pageCount));

        if (needsOcr && isPdf) {
            log.info("Text extraction insufficient, attempting OCR for: {}", resource.getFilename());

            ExtractionResult ocrResult = attemptOcr(resource, contentType);
            if (ocrResult != null && ocrResult.success()) {
                return ocrResult;
            }

            // OCR failed, fall back to Tika result if available
            if (!tikaFailed && tikaText != null) {
                log.info("OCR failed, using Tika result for: {}", resource.getFilename());
                return new ExtractionResult(true, tikaText, EXTRACTION_METHOD_TIKA, pageCount, null);
            }

            // Both methods failed
            String error = "Both Tika and OCR failed to extract text";
            if (ocrResult != null && ocrResult.error() != null) {
                error += ": " + ocrResult.error();
            }
            return new ExtractionResult(false, null, null, 0, error);
        }

        // Step 3: Return Tika result
        if (tikaText != null) {
            return new ExtractionResult(true, tikaText, EXTRACTION_METHOD_TIKA, pageCount, null);
        }

        return new ExtractionResult(false, null, null, 0, "Failed to extract text from document");
    }

    private ExtractionResult attemptOcr(Resource resource, String contentType) {
        if (!paddleOCRClient.isEnabled()) {
            log.debug("PaddleOCR is disabled");
            return null;
        }

        if (!paddleOCRClient.isAvailable()) {
            log.warn("PaddleOCR service is not available");
            return null;
        }

        try {
            PaddleOCRClient.OCRResult ocrResult = paddleOCRClient.performOCR(resource, contentType);

            if (ocrResult.success() && ocrResult.hasText()) {
                log.info("OCR successful: {} pages, {} characters, confidence: {}",
                    ocrResult.pages(), ocrResult.getTextLength(), ocrResult.confidence());
                return new ExtractionResult(
                    true,
                    ocrResult.text(),
                    EXTRACTION_METHOD_PADDLEOCR,
                    ocrResult.pages(),
                    null
                );
            } else {
                log.warn("OCR returned no text: {}", ocrResult.error());
                return new ExtractionResult(false, null, EXTRACTION_METHOD_PADDLEOCR, 0, ocrResult.error());
            }
        } catch (Exception e) {
            log.error("OCR processing error: {}", e.getMessage());
            return new ExtractionResult(false, null, EXTRACTION_METHOD_PADDLEOCR, 0, e.getMessage());
        }
    }

    /**
     * Checks if the text extraction from Tika is poor (likely a scanned document).
     */
    private boolean isTextExtractionPoor(String text, int pageCount) {
        if (text == null || text.isBlank()) {
            return true;
        }

        // Calculate characters per page
        int totalChars = text.trim().length();
        int pages = Math.max(1, pageCount);
        int charsPerPage = totalChars / pages;

        boolean isPoor = charsPerPage < minTextThreshold;

        if (isPoor) {
            log.debug("Text extraction poor: {} chars across {} pages ({} chars/page, threshold: {})",
                totalChars, pages, charsPerPage, minTextThreshold);
        }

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
