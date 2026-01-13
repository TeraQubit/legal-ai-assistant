package com.advansys.legal_ai_assistant.memory;

import java.util.List;

/**
 * Interface for memory providers.
 * Each memory type (short-term, episodic, long-term) implements this interface
 * to provide context retrieval capabilities.
 */
public interface MemoryProvider {

    /**
     * Returns the type of memory this provider manages.
     */
    MemoryType getMemoryType();

    /**
     * Retrieves relevant context for the given query.
     *
     * @param sessionId The session identifier
     * @param query The user query to find relevant context for
     * @param maxTokens Maximum number of tokens to return
     * @return List of memory contexts ordered by relevance
     */
    List<MemoryContext> retrieve(String sessionId, String query, int maxTokens);

    /**
     * Stores context in this memory.
     *
     * @param sessionId The session identifier
     * @param context The context to store
     */
    void store(String sessionId, MemoryContext context);

    /**
     * Clears all memory for a session.
     *
     * @param sessionId The session identifier
     */
    void clear(String sessionId);

    /**
     * Returns the current token usage for a session.
     *
     * @param sessionId The session identifier
     * @return Estimated tokens used by this memory for the session
     */
    int getTokenUsage(String sessionId);

    /**
     * Checks if this memory has any content for the session.
     *
     * @param sessionId The session identifier
     * @return true if memory has content for this session
     */
    boolean hasContent(String sessionId);
}
