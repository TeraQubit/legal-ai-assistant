package com.advansys.legal_ai_assistant.memory;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for the memory management system.
 */
@Configuration
@ConfigurationProperties(prefix = "memory")
public class MemoryConfig {

    /**
     * Total maximum tokens for context window.
     */
    private int maxContextTokens = 8000;

    /**
     * Token budget allocation for short-term memory (conversation history).
     */
    private int shortTermTokenBudget = 3000;

    /**
     * Token budget allocation for session documents.
     */
    private int sessionDocumentTokenBudget = 2500;

    /**
     * Token budget allocation for episodic memory (summaries).
     */
    private int episodicTokenBudget = 1500;

    /**
     * Token budget allocation for long-term memory (knowledge base).
     */
    private int longTermTokenBudget = 1000;

    /**
     * Number of recent messages to keep in working memory.
     */
    private int workingMemoryWindowSize = 10;

    /**
     * Similarity threshold for session document retrieval.
     * Lowered from 0.7 to 0.3 for better recall.
     */
    private double sessionDocumentThreshold = 0.3;

    /**
     * Whether to include full document content when threshold is very low.
     * Helps when user explicitly references "this document".
     */
    private boolean enableDocumentFallback = true;

    /**
     * Number of messages before triggering conversation summarization.
     */
    private int summarizationThreshold = 20;

    /**
     * Whether episodic memory summarization is enabled.
     */
    private boolean summarizationEnabled = true;

    /**
     * Always include document headers (first chunk of each document) in context.
     * Ensures the LLM knows what documents are available even for follow-up questions.
     */
    private boolean alwaysIncludeDocumentHeaders = true;

    /**
     * Maximum tokens to reserve for document headers when alwaysIncludeDocumentHeaders is true.
     */
    private int documentHeaderTokenBudget = 500;

    // Getters and setters

    public int getMaxContextTokens() {
        return maxContextTokens;
    }

    public void setMaxContextTokens(int maxContextTokens) {
        this.maxContextTokens = maxContextTokens;
    }

    public int getShortTermTokenBudget() {
        return shortTermTokenBudget;
    }

    public void setShortTermTokenBudget(int shortTermTokenBudget) {
        this.shortTermTokenBudget = shortTermTokenBudget;
    }

    public int getSessionDocumentTokenBudget() {
        return sessionDocumentTokenBudget;
    }

    public void setSessionDocumentTokenBudget(int sessionDocumentTokenBudget) {
        this.sessionDocumentTokenBudget = sessionDocumentTokenBudget;
    }

    public int getEpisodicTokenBudget() {
        return episodicTokenBudget;
    }

    public void setEpisodicTokenBudget(int episodicTokenBudget) {
        this.episodicTokenBudget = episodicTokenBudget;
    }

    public int getLongTermTokenBudget() {
        return longTermTokenBudget;
    }

    public void setLongTermTokenBudget(int longTermTokenBudget) {
        this.longTermTokenBudget = longTermTokenBudget;
    }

    public int getWorkingMemoryWindowSize() {
        return workingMemoryWindowSize;
    }

    public void setWorkingMemoryWindowSize(int workingMemoryWindowSize) {
        this.workingMemoryWindowSize = workingMemoryWindowSize;
    }

    public double getSessionDocumentThreshold() {
        return sessionDocumentThreshold;
    }

    public void setSessionDocumentThreshold(double sessionDocumentThreshold) {
        this.sessionDocumentThreshold = sessionDocumentThreshold;
    }

    public boolean isEnableDocumentFallback() {
        return enableDocumentFallback;
    }

    public void setEnableDocumentFallback(boolean enableDocumentFallback) {
        this.enableDocumentFallback = enableDocumentFallback;
    }

    public int getSummarizationThreshold() {
        return summarizationThreshold;
    }

    public void setSummarizationThreshold(int summarizationThreshold) {
        this.summarizationThreshold = summarizationThreshold;
    }

    public boolean isSummarizationEnabled() {
        return summarizationEnabled;
    }

    public void setSummarizationEnabled(boolean summarizationEnabled) {
        this.summarizationEnabled = summarizationEnabled;
    }

    public boolean isAlwaysIncludeDocumentHeaders() {
        return alwaysIncludeDocumentHeaders;
    }

    public void setAlwaysIncludeDocumentHeaders(boolean alwaysIncludeDocumentHeaders) {
        this.alwaysIncludeDocumentHeaders = alwaysIncludeDocumentHeaders;
    }

    public int getDocumentHeaderTokenBudget() {
        return documentHeaderTokenBudget;
    }

    public void setDocumentHeaderTokenBudget(int documentHeaderTokenBudget) {
        this.documentHeaderTokenBudget = documentHeaderTokenBudget;
    }
}
