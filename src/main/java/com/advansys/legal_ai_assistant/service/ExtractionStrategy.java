package com.advansys.legal_ai_assistant.service;

/**
 * Defines the available strategies for extracting text from documents.
 */
public enum ExtractionStrategy {
    /**
     * Use Apache Tika for text extraction.
     * Best for: Text-based PDFs, DOCX, DOC, TXT files.
     * Fast and efficient for documents with embedded text.
     */
    TIKA("tika"),

    /**
     * Use Claude AI for PDF to Markdown conversion.
     * Best for: Complex documents, legal documents, documents with tables.
     * Produces well-structured markdown output.
     * Requires Anthropic API key.
     */
    CLAUDE("claude"),

    /**
     * Use OpenAI GPT-4o for PDF to Markdown conversion.
     * Best for: Complex documents, legal documents, documents with tables.
     * Converts PDF pages to images and uses vision capabilities.
     * Requires OpenAI API key.
     */
    OPENAI("openai"),

    /**
     * Use Google Gemini for PDF to Markdown conversion.
     * Best for: Complex documents, legal documents, documents with tables.
     * Supports native PDF processing.
     * Requires Google Cloud/Vertex AI credentials.
     */
    GEMINI("gemini"),

    /**
     * Automatic selection based on document characteristics.
     * - First tries Tika
     * - Falls back to AI extraction for complex documents
     */
    AUTO("auto");

    private final String value;

    ExtractionStrategy(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static ExtractionStrategy fromValue(String value) {
        for (ExtractionStrategy strategy : values()) {
            if (strategy.value.equalsIgnoreCase(value)) {
                return strategy;
            }
        }
        return AUTO;
    }
}
