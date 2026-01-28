package com.advansys.legal_ai_assistant.analysis.model;

/**
 * Supported clause types for extraction and scoring.
 */
public enum ClauseType {
    TERMINATION("Termination", RiskCategory.BUSINESS_CONTINUITY, 15),
    LIABILITY("Liability", RiskCategory.FINANCIAL, 25),
    INDEMNITY("Indemnity", RiskCategory.FINANCIAL, 25),
    CONFIDENTIALITY("Confidentiality", RiskCategory.INFORMATION, 10),
    PAYMENT_TERMS("Payment Terms", RiskCategory.FINANCIAL, 15),
    GOVERNING_LAW("Governing Law", RiskCategory.LEGAL, 15),
    DISPUTE_RESOLUTION("Dispute Resolution", RiskCategory.LEGAL, 15),
    FORCE_MAJEURE("Force Majeure", RiskCategory.BUSINESS_CONTINUITY, 10),
    ASSIGNMENT("Assignment", RiskCategory.OPERATIONAL, 10),
    WARRANTY("Warranty", RiskCategory.QUALITY, 15),
    INTELLECTUAL_PROPERTY("Intellectual Property", RiskCategory.INFORMATION, 20),
    NON_COMPETE("Non-Compete", RiskCategory.OPERATIONAL, 15),
    NON_SOLICITATION("Non-Solicitation", RiskCategory.OPERATIONAL, 10),
    DATA_PROTECTION("Data Protection", RiskCategory.COMPLIANCE, 20),
    INSURANCE("Insurance", RiskCategory.FINANCIAL, 15),
    REPRESENTATIONS("Representations & Warranties", RiskCategory.QUALITY, 15),
    NOTICE("Notice", RiskCategory.OPERATIONAL, 5),
    AMENDMENT("Amendment", RiskCategory.OPERATIONAL, 5),
    ENTIRE_AGREEMENT("Entire Agreement", RiskCategory.LEGAL, 5),
    SEVERABILITY("Severability", RiskCategory.LEGAL, 5);

    private final String displayName;
    private final RiskCategory riskCategory;
    private final int baseRiskWeight;

    ClauseType(String displayName, RiskCategory riskCategory, int baseRiskWeight) {
        this.displayName = displayName;
        this.riskCategory = riskCategory;
        this.baseRiskWeight = baseRiskWeight;
    }

    public String getDisplayName() {
        return displayName;
    }

    public RiskCategory getRiskCategory() {
        return riskCategory;
    }

    public int getBaseRiskWeight() {
        return baseRiskWeight;
    }
}
