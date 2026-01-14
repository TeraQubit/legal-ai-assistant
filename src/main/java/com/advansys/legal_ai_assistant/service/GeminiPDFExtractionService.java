package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;

import java.io.IOException;
import java.util.List;

/**
 * Service for extracting text from PDFs using Google Gemini's vision capabilities.
 * Converts PDF documents to well-structured markdown format.
 */
@Service
public class GeminiPDFExtractionService {

    private static final Logger log = LoggerFactory.getLogger(GeminiPDFExtractionService.class);

    private static final String EXTRACTION_PROMPT = """
        You are a legal document conversion specialist. Convert this PDF document to a complete, well-structured Markdown file.

        CRITICAL REQUIREMENTS:
        1. Extract the COMPLETE content of the PDF - every single word, paragraph, article, and section
        2. Do NOT summarize, skip, or omit any content
        3. Preserve the EXACT text as it appears in the document

        FORMATTING RULES:
        1. Document Structure:
           - # for document title
           - ## for main sections/chapters
           - ### for articles (e.g., ### المادة الأولى or ### Article 1)
           - #### for subsections
        
        2. Text Formatting:
           - **bold** for emphasized text
           - Preserve original paragraph breaks
           - Keep numbered lists as: 1. 2. 3.
           - Keep bullet points as: - or *
        
        3. Tables:
           - Use proper Markdown table syntax with | and ---
           - Preserve all table content exactly
        
        4. Special Content:
           - For Arabic text: preserve it exactly as-is with proper RTL rendering
           - For legal articles: preserve exact numbering (المادة 1، المادة 2، etc.)
           - For dates and numbers: preserve exact format
           - For signatures and stamps: note their presence as [Signature] or [Stamp]

        5. Page Handling:
           - Do NOT add page numbers or page breaks
           - Merge content smoothly across pages
           - Maintain logical flow of the document

        OUTPUT: Return ONLY the complete Markdown content. No explanations, no meta-commentary, no summaries.
        """;

    private final GoogleGenAiChatModel geminiChatModel;
    private final boolean enabled;
    private final String model;
    private final int maxTokens;

    public GeminiPDFExtractionService(
            GoogleGenAiChatModel geminiChatModel,
            @Value("${gemini.pdf-extraction.enabled:true}") boolean enabled,
            @Value("${gemini.pdf-extraction.model:gemini-1.5-pro}") String model,
            @Value("${gemini.pdf-extraction.max-tokens:8192}") int maxTokens) {
        this.geminiChatModel = geminiChatModel;
        this.enabled = enabled;
        this.model = model;
        this.maxTokens = maxTokens;

        log.info("GeminiPDFExtractionService initialized - enabled: {}, model: {}", enabled, model);
    }

    /**
     * Extracts text from a PDF and converts it to markdown format using Gemini.
     *
     * @param resource The PDF file resource
     * @return ExtractionResult containing the markdown content
     */
    public ExtractionResult extractToMarkdown(Resource resource) {
        log.info("========== GEMINI PDF EXTRACTION STARTED ==========");
        log.info("File: {}", resource.getFilename());

        if (!enabled) {
            log.info("Gemini PDF extraction is disabled");
            return new ExtractionResult(false, null, "Gemini PDF extraction is disabled");
        }

        try {
            // Read PDF file as bytes
            byte[] pdfBytes = resource.getInputStream().readAllBytes();
            log.info("PDF file size: {} bytes ({} KB)", pdfBytes.length, pdfBytes.length / 1024);

            // Check file size (Gemini has limits - approximately 20MB for inline data)
            if (pdfBytes.length > 20 * 1024 * 1024) { // 20MB limit
                log.warn("PDF file too large for Gemini processing: {} bytes", pdfBytes.length);
                return new ExtractionResult(false, null, "PDF file too large (max 20MB for Gemini)");
            }

            // Create media object with PDF content - use the Resource directly
            Media pdfMedia = Media.builder()
                .mimeType(new MimeType("application", "pdf"))
                .data(resource)
                .build();

            // Create user message with PDF and extraction prompt
            UserMessage userMessage = UserMessage.builder()
                .text(EXTRACTION_PROMPT)
                .media(pdfMedia)
                .build();

            // Configure Gemini options
            GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
                .model(model)
                .maxOutputTokens(maxTokens)
                .build();

            Prompt prompt = new Prompt(List.of(userMessage), options);

            log.info("Sending PDF to Gemini ({}) for extraction...", model);
            long startTime = System.currentTimeMillis();

            // Call Gemini API
            String markdownContent = geminiChatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText();

            long duration = System.currentTimeMillis() - startTime;
            log.info("Gemini extraction completed in {}ms", duration);
            log.info("Extracted markdown length: {} characters", markdownContent.length());

            // Log preview of extracted content
            log.info("========== GEMINI EXTRACTED MARKDOWN PREVIEW (START) ==========");
            if (markdownContent.length() <= 2000) {
                log.info("Full markdown:\n{}", markdownContent);
            } else {
                log.info("Markdown (first 1000 chars):\n{}", markdownContent.substring(0, 1000));
                log.info("... [truncated, {} total chars] ...", markdownContent.length());
            }
            log.info("========== GEMINI EXTRACTED MARKDOWN PREVIEW (END) ==========");

            log.info("========== GEMINI PDF EXTRACTION COMPLETE ==========");
            return new ExtractionResult(true, markdownContent, null);

        } catch (IOException e) {
            log.error("Failed to read PDF file: {}", e.getMessage());
            return new ExtractionResult(false, null, "Failed to read PDF file: " + e.getMessage());
        } catch (Exception e) {
            log.error("Gemini PDF extraction failed: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            log.error("Stack trace:", e);
            return new ExtractionResult(false, null, "Gemini extraction failed: " + e.getMessage());
        }
    }

    /**
     * Checks if Gemini PDF extraction is enabled.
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
