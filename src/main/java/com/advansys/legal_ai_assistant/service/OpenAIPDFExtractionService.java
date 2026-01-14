package com.advansys.legal_ai_assistant.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for extracting text from PDFs using OpenAI's vision capabilities (GPT-4o).
 * Converts PDF pages to images and uses GPT-4o to extract text to markdown format.
 */
@Service
public class OpenAIPDFExtractionService {

    private static final Logger log = LoggerFactory.getLogger(OpenAIPDFExtractionService.class);

    private static final String EXTRACTION_PROMPT = """
        You are a document conversion specialist. Please convert this PDF page to clean, well-structured Markdown format.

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

    private static final String MULTI_PAGE_PROMPT = """
        You are a document conversion specialist. These images represent pages from a single PDF document.
        Please convert ALL pages to a single, coherent, well-structured Markdown document.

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
        7. Maintain the logical reading order across all pages
        8. DO NOT add page separators or page numbers in the output

        Output ONLY the markdown content, no explanations or meta-commentary.
        """;

    private final OpenAiChatModel openAiChatModel;
    private final boolean enabled;
    private final String model;
    private final int maxTokens;
    private final int dpi;
    private final int maxPagesPerRequest;

    public OpenAIPDFExtractionService(
            OpenAiChatModel openAiChatModel,
            @Value("${openai.pdf-extraction.enabled:true}") boolean enabled,
            @Value("${openai.pdf-extraction.model:gpt-4o}") String model,
            @Value("${openai.pdf-extraction.max-tokens:8192}") int maxTokens,
            @Value("${openai.pdf-extraction.dpi:150}") int dpi,
            @Value("${openai.pdf-extraction.max-pages-per-request:10}") int maxPagesPerRequest) {
        this.openAiChatModel = openAiChatModel;
        this.enabled = enabled;
        this.model = model;
        this.maxTokens = maxTokens;
        this.dpi = dpi;
        this.maxPagesPerRequest = maxPagesPerRequest;

        log.info("OpenAIPDFExtractionService initialized - enabled: {}, model: {}, dpi: {}", enabled, model, dpi);
    }

    /**
     * Extracts text from a PDF and converts it to markdown format using OpenAI GPT-4o.
     *
     * @param resource The PDF file resource
     * @return ExtractionResult containing the markdown content
     */
    public ExtractionResult extractToMarkdown(Resource resource) {
        log.info("========== OPENAI PDF EXTRACTION STARTED ==========");
        log.info("File: {}", resource.getFilename());

        if (!enabled) {
            log.info("OpenAI PDF extraction is disabled");
            return new ExtractionResult(false, null, "OpenAI PDF extraction is disabled");
        }

        try {
            // Load PDF and convert to images
            byte[] pdfBytes = resource.getInputStream().readAllBytes();
            log.info("PDF file size: {} bytes ({} KB)", pdfBytes.length, pdfBytes.length / 1024);

            // Check file size
            if (pdfBytes.length > 50 * 1024 * 1024) { // 50MB limit
                log.warn("PDF file too large for processing: {} bytes", pdfBytes.length);
                return new ExtractionResult(false, null, "PDF file too large (max 50MB)");
            }

            List<byte[]> pageImages = convertPdfToImages(pdfBytes);
            log.info("Converted PDF to {} page images", pageImages.size());

            if (pageImages.isEmpty()) {
                return new ExtractionResult(false, null, "Failed to convert PDF to images");
            }

            // Process pages in batches
            StringBuilder fullMarkdown = new StringBuilder();
            int totalPages = pageImages.size();
            int processedPages = 0;

            while (processedPages < totalPages) {
                int batchEnd = Math.min(processedPages + maxPagesPerRequest, totalPages);
                List<byte[]> batch = pageImages.subList(processedPages, batchEnd);

                log.info("Processing pages {}-{} of {}", processedPages + 1, batchEnd, totalPages);

                String batchMarkdown = extractFromImages(batch, processedPages + 1, batchEnd, totalPages);

                if (batchMarkdown != null && !batchMarkdown.isBlank()) {
                    if (fullMarkdown.length() > 0) {
                        fullMarkdown.append("\n\n");
                    }
                    fullMarkdown.append(batchMarkdown);
                }

                processedPages = batchEnd;
            }

            String markdownContent = fullMarkdown.toString();
            log.info("OpenAI extraction completed");
            log.info("Extracted markdown length: {} characters", markdownContent.length());

            // Log preview of extracted content
            log.info("========== OPENAI EXTRACTED MARKDOWN PREVIEW (START) ==========");
            if (markdownContent.length() <= 2000) {
                log.info("Full markdown:\n{}", markdownContent);
            } else {
                log.info("Markdown (first 1000 chars):\n{}", markdownContent.substring(0, 1000));
                log.info("... [truncated, {} total chars] ...", markdownContent.length());
            }
            log.info("========== OPENAI EXTRACTED MARKDOWN PREVIEW (END) ==========");

            log.info("========== OPENAI PDF EXTRACTION COMPLETE ==========");
            return new ExtractionResult(true, markdownContent, null);

        } catch (IOException e) {
            log.error("Failed to read PDF file: {}", e.getMessage());
            return new ExtractionResult(false, null, "Failed to read PDF file: " + e.getMessage());
        } catch (Exception e) {
            log.error("OpenAI PDF extraction failed: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            log.error("Stack trace:", e);
            return new ExtractionResult(false, null, "OpenAI extraction failed: " + e.getMessage());
        }
    }

    /**
     * Converts PDF pages to PNG images.
     */
    private List<byte[]> convertPdfToImages(byte[] pdfBytes) throws IOException {
        List<byte[]> images = new ArrayList<>();

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            PDFRenderer renderer = new PDFRenderer(document);
            int pageCount = document.getNumberOfPages();

            log.info("Converting {} PDF pages to images at {} DPI", pageCount, dpi);

            for (int i = 0; i < pageCount; i++) {
                BufferedImage image = renderer.renderImageWithDPI(i, dpi, ImageType.RGB);

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(image, "PNG", baos);
                images.add(baos.toByteArray());

                log.debug("Converted page {} to image ({} bytes)", i + 1, baos.size());
            }
        }

        return images;
    }

    /**
     * Extracts text from a batch of page images using OpenAI GPT-4o.
     */
    private String extractFromImages(List<byte[]> pageImages, int startPage, int endPage, int totalPages) {
        try {
            // Build media list for all pages in batch
            List<Media> mediaList = new ArrayList<>();
            for (byte[] imageBytes : pageImages) {
                Media imageMedia = Media.builder()
                    .mimeType(new MimeType("image", "png"))
                    .data(imageBytes)
                    .build();
                mediaList.add(imageMedia);
            }

            // Choose prompt based on number of pages
            String prompt = pageImages.size() == 1 ? EXTRACTION_PROMPT : MULTI_PAGE_PROMPT;

            // Create user message with images
            UserMessage userMessage = UserMessage.builder()
                .text(prompt)
                .media(mediaList)
                .build();

            // Configure OpenAI options
            OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .maxTokens(maxTokens)
                .build();

            Prompt chatPrompt = new Prompt(List.of(userMessage), options);

            log.info("Sending {} page image(s) to OpenAI ({}) for extraction...", pageImages.size(), model);
            long startTime = System.currentTimeMillis();

            // Call OpenAI API
            String markdownContent = openAiChatModel.call(chatPrompt)
                .getResult()
                .getOutput()
                .getText();

            long duration = System.currentTimeMillis() - startTime;
            log.info("OpenAI extraction for pages {}-{} completed in {}ms ({} chars)",
                startPage, endPage, duration, markdownContent.length());

            return markdownContent;

        } catch (Exception e) {
            log.error("Failed to extract text from pages {}-{}: {}", startPage, endPage, e.getMessage());
            return null;
        }
    }

    /**
     * Checks if OpenAI PDF extraction is enabled.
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
