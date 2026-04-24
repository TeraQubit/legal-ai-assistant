package com.advansys.legal_ai_assistant.dto;

import java.util.List;

public record QAMetadata(
    LanguageCode questionLanguage,
    LanguageCode answerLanguage,
    List<String> citedPassages,
    Double confidence,
    String declinedReason
) {
}
