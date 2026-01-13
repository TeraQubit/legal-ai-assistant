package com.advansys.legal_ai_assistant.memory;

/**
 * Defines the different types of memory in the system.
 * Each type serves a specific purpose in context management.
 */
public enum MemoryType {
    /**
     * Short-term/Working memory - immediate conversation context.
     * Contains recent messages and actively referenced documents.
     * High priority, but limited capacity.
     */
    SHORT_TERM("Short-Term", 1),

    /**
     * Episodic memory - summarized conversation history.
     * Contains compressed representations of past interactions.
     * Medium priority, enables long-running context.
     */
    EPISODIC("Episodic", 2),

    /**
     * Long-term memory - persistent knowledge base.
     * Contains legal documents and user preferences.
     * Lower priority but provides deep domain knowledge.
     */
    LONG_TERM("Long-Term", 3),

    /**
     * Session document memory - user-uploaded documents.
     * Contains documents uploaded during the current session.
     * High priority when user references uploaded content.
     */
    SESSION_DOCUMENT("Session Document", 1);

    private final String displayName;
    private final int defaultPriority;

    MemoryType(String displayName, int defaultPriority) {
        this.displayName = displayName;
        this.defaultPriority = defaultPriority;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getDefaultPriority() {
        return defaultPriority;
    }
}
