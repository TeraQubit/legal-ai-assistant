package com.advansys.legal_ai_assistant.workflow;

/**
 * Result of a scope classification check performed by {@link RoutingWorkflow#checkScope(String)}.
 *
 * @param inScope   {@code true} when the query falls within supported business/employment topics
 * @param category  One of {@code "BUSINESS"}, {@code "EMPLOYMENT"}, or {@code "OUT_OF_SCOPE"}
 * @param topicHint Human-readable hint describing the detected topic (used in decline messages)
 */
public record ScopeResult(boolean inScope, String category, String topicHint) {

    /** Convenience factory for an in-scope result. */
    public static ScopeResult inScope(String category, String topicHint) {
        return new ScopeResult(true, category, topicHint);
    }

    /** Convenience factory for an out-of-scope result. */
    public static ScopeResult outOfScope(String topicHint) {
        return new ScopeResult(false, "OUT_OF_SCOPE", topicHint);
    }
}
