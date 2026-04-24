package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.dto.LanguageCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class LanguageDetectionService {

    private static final Logger log = LoggerFactory.getLogger(LanguageDetectionService.class);

    private static final int SAMPLE_LENGTH = 2000;

    public LanguageCode detect(String text) {
        if (text == null || text.isBlank()) {
            return LanguageCode.EN;
        }

        String sample = text.length() > SAMPLE_LENGTH ? text.substring(0, SAMPLE_LENGTH) : text;

        int arabicChars = 0;
        int latinChars = 0;
        int totalLetters = 0;

        for (int i = 0; i < sample.length(); i++) {
            char c = sample.charAt(i);
            if (Character.isLetter(c)) {
                totalLetters++;
                if (isArabicScript(c)) {
                    arabicChars++;
                } else if (isLatinScript(c)) {
                    latinChars++;
                }
            }
        }

        if (totalLetters == 0) {
            return LanguageCode.EN;
        }

        double arabicRatio = (double) arabicChars / totalLetters;

        log.debug("Language detection: {} total letters, {} Arabic ({}%), {} Latin",
            totalLetters, arabicChars, String.format("%.1f", arabicRatio * 100), latinChars);

        // If more than 30% Arabic script, classify as Arabic
        // (mixed documents with Arabic content should be treated as Arabic)
        if (arabicRatio > 0.30) {
            return LanguageCode.AR;
        }

        return LanguageCode.EN;
    }

    private boolean isArabicScript(char c) {
        return (c >= '\u0600' && c <= '\u06FF')   // Arabic
            || (c >= '\u0750' && c <= '\u077F')    // Arabic Supplement
            || (c >= '\uFB50' && c <= '\uFDFF')    // Arabic Presentation Forms-A
            || (c >= '\uFE70' && c <= '\uFEFF');   // Arabic Presentation Forms-B
    }

    private boolean isLatinScript(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
            || (c >= '\u00C0' && c <= '\u024F'); // Latin Extended
    }
}
