package com.advansys.legal_ai_assistant.dto;

public record DocumentClassification(
    LanguageCode detectedLanguage,
    DocumentType detectedType,
    double confidence,
    boolean userOverridable,
    String banner
) {
    public static DocumentClassification of(LanguageCode language, DocumentType type, double confidence) {
        String banner = (type == DocumentType.OTHER)
            ? "Unsupported document type — best-effort analysis applied"
            : null;
        return new DocumentClassification(language, type, confidence, true, banner);
    }

    public static DocumentClassification ofArabic(LanguageCode language, DocumentType type, double confidence) {
        String banner = (type == DocumentType.OTHER)
            ? "نوع المستند غير مدعوم — تم تطبيق التحليل بأفضل جهد ممكن"
            : null;
        return new DocumentClassification(language, type, confidence, true, banner);
    }
}
