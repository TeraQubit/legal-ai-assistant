package com.advansys.legal_ai_assistant.model;

public enum DocumentType {
    INVESTMENT_LAW("Investment Law"),
    REGULATION("Regulation"),
    ROYAL_DECREE("Royal Decree"),
    MINISTERIAL_DECISION("Ministerial Decision"),
    GUIDELINE("Guideline"),
    OTHER("Other");

    private final String displayName;

    DocumentType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
