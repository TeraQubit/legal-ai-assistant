package com.advansys.legal_ai_assistant.agent;

public enum AgentType {
    LEGAL_RESEARCH("legal_research", "Legal Research Agent",
        "Specializes in searching case law, statutes, regulations, and legal precedents"),
    CONTRACT_ANALYSIS("contract_analysis", "Contract Analysis Agent",
        "Specializes in reviewing, analyzing, and identifying issues in contracts and agreements"),
    DOCUMENT_DRAFTING("document_drafting", "Document Drafting Agent",
        "Specializes in drafting legal documents, letters, and formal correspondence"),
    GENERAL_LEGAL("general_legal", "General Legal Assistant",
        "Handles general legal questions, explanations, and guidance"),
    DOCUMENT_RISK_ANALYSIS("document_risk_analysis", "Document Risk Analysis Agent",
        "Specializes in detecting and reporting risks in legal documents"),
    BILINGUAL_SUMMARY("bilingual_summary", "Bilingual Summary Agent",
        "Generates structured bilingual summaries of legal documents in English or Arabic"),
    ORCHESTRATOR("orchestrator", "Orchestrator Agent",
        "Coordinates complex tasks that require multiple specialized agents");

    private final String id;
    private final String displayName;
    private final String description;

    AgentType(String id, String displayName, String description) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}