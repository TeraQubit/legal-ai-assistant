package com.advansys.legal_ai_assistant.dto;

public enum LanguageCode {
    EN("English", "en"),
    AR("العربية", "ar");

    private final String displayName;
    private final String localeTag;

    LanguageCode(String displayName, String localeTag) {
        this.displayName = displayName;
        this.localeTag = localeTag;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getLocaleTag() {
        return localeTag;
    }
}
