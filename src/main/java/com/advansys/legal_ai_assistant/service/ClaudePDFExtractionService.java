package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * Service for extracting text from PDFs using Claude's vision capabilities.
 * Converts PDF documents to well-structured markdown format.
 */
@Service
public class ClaudePDFExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ClaudePDFExtractionService.class);

    private static final String EXTRACTION_PROMPT = """
        You are a document conversion specialist. Please convert this PDF document to clean, well-structured Markdown format.

        Instructions:
        1. Preserve the document structure (headings, paragraphs, lists, tables)
        2. Use appropriate Markdown syntax:
           - # for main titles, ## for sections, ### for subsections
           - **bold** for emphasis
           - - or * for bullet lists
           - 1. 2. 3. for numbered lists
           - | for tables
        3. Preserve all text content accurately - do not summarize or omit anything
        4. If there are articles, laws, or numbered sections, preserve their numbering
        5. For Arabic text, preserve it as-is
        6. If there are images with text, extract the text content
        7. Maintain the logical reading order of the document

        Output ONLY the markdown content, no explanations or meta-commentary.
        """;

    private final AnthropicChatModel anthropicChatModel;
    private final boolean enabled;
    private final String model;
    private final int maxTokens;

    public ClaudePDFExtractionService(
            AnthropicChatModel anthropicChatModel,
            @Value("${claude.pdf-extraction.enabled:true}") boolean enabled,
            @Value("${claude.pdf-extraction.model:claude-sonnet-4-20250514}") String model,
            @Value("${claude.pdf-extraction.max-tokens:8192}") int maxTokens) {
        this.anthropicChatModel = anthropicChatModel;
        this.enabled = enabled;
        this.model = model;
        this.maxTokens = maxTokens;

        log.info("ClaudePDFExtractionService initialized - enabled: {}, model: {}", enabled, model);
    }

    /**
     * Extracts text from a PDF and converts it to markdown format using Claude.
     *
     * @param resource The PDF file resource
     * @return ExtractionResult containing the markdown content
     */
    public ExtractionResult extractToMarkdown(Resource resource) {
        log.info("========== CLAUDE PDF EXTRACTION STARTED ==========");
        log.info("File: {}", resource.getFilename());

        if (!enabled) {
            log.info("Claude PDF extraction is disabled");
            return new ExtractionResult(false, null, "Claude PDF extraction is disabled");
        }

        try {
            // Read PDF file as bytes
            byte[] pdfBytes = resource.getInputStream().readAllBytes();
            log.info("PDF file size: {} bytes ({} KB)", pdfBytes.length, pdfBytes.length / 1024);

            // Check file size (Claude has limits)
            if (pdfBytes.length > 32 * 1024 * 1024) { // 32MB limit
                log.warn("PDF file too large for Claude processing: {} bytes", pdfBytes.length);
                return new ExtractionResult(false, null, "PDF file too large (max 32MB)");
            }

            // Create media object with PDF content - use the Resource directly
            Media pdfMedia = Media.builder()
                .mimeType(new MimeType("application", "pdf"))
                .data(resource)
                .build();

            // Create user message with PDF and extraction prompt using builder
            UserMessage userMessage = UserMessage.builder()
                .text(EXTRACTION_PROMPT)
                .media(pdfMedia)
                .build();

            // Configure Claude options
            AnthropicChatOptions options = AnthropicChatOptions.builder()
                .model(model)
                .maxTokens(maxTokens)
                .build();

            Prompt prompt = new Prompt(List.of(userMessage), options);

            log.info("Sending PDF to Claude ({}) for extraction...", model);
            long startTime = System.currentTimeMillis();

            // Call Claude API
            String markdownContent = anthropicChatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText();

            long duration = System.currentTimeMillis() - startTime;
            log.info("Claude extraction completed in {}ms", duration);
            log.info("Extracted markdown length: {} characters", markdownContent.length());

            // Log preview of extracted content
            log.info("========== CLAUDE EXTRACTED MARKDOWN PREVIEW (START) ==========");
            if (markdownContent.length() <= 2000) {
                log.info("Full markdown:\n{}", markdownContent);
            } else {
                log.info("Markdown (first 1000 chars):\n{}", markdownContent.substring(0, 1000));
                log.info("... [truncated, {} total chars] ...", markdownContent.length());
            }
            log.info("========== CLAUDE EXTRACTED MARKDOWN PREVIEW (END) ==========");

            log.info("========== CLAUDE PDF EXTRACTION COMPLETE ==========");
            return new ExtractionResult(true, markdownContent, null);

        } catch (IOException e) {
            log.error("Failed to read PDF file: {}", e.getMessage());
            return new ExtractionResult(false, null, "Failed to read PDF file: " + e.getMessage());
        } catch (Exception e) {
            log.error("Claude PDF extraction failed: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            log.error("Stack trace:", e);
            return new ExtractionResult(false, null, "Claude extraction failed: " + e.getMessage());
        }
    }

    /**
     * Checks if Claude PDF extraction is enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Result of PDF extraction operation.
     */
    public record ExtractionResult(
        boolean success,
        String markdown,
        String error
    ) {
        public boolean hasContent() {
            return markdown != null && !markdown.isBlank();
        }

        public int getContentLength() {
            return markdown != null ? markdown.length() : 0;
        }
    }
}
