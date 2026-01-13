package com.advansys.legal_ai_assistant.memory;

import com.advansys.legal_ai_assistant.model.ChatMessage;
import com.advansys.legal_ai_assistant.repository.ChatMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Episodic memory provider that maintains conversation summaries.
 * Compresses old conversation history into summaries to manage context length.
 */
@Component
public class EpisodicMemoryProvider implements MemoryProvider {

    private static final Logger log = LoggerFactory.getLogger(EpisodicMemoryProvider.class);

    private static final String SUMMARIZATION_PROMPT = """
        Summarize the following conversation segment concisely. Focus on:
        1. Main topics discussed
        2. Key decisions or conclusions
        3. Important information shared
        4. Documents or laws referenced

        Keep the summary under 300 words. Be factual and precise.

        Conversation:
        %s

        Provide your summary in this format:
        SUMMARY: [Your summary here]
        KEY_TOPICS: [comma-separated list of main topics]
        DOCUMENTS: [comma-separated list of any documents/laws mentioned, or "none" if none]
        """;

    private final ChatMessageRepository chatMessageRepository;
    private final ChatModel chatModel;
    private final MemoryConfig config;

    // In-memory storage for conversation summaries per session
    private final ConcurrentHashMap<String, List<ConversationSummary>> sessionSummaries = new ConcurrentHashMap<>();

    // Track the last summarized message index per session
    private final ConcurrentHashMap<String, Integer> lastSummarizedIndex = new ConcurrentHashMap<>();

    public EpisodicMemoryProvider(
            ChatMessageRepository chatMessageRepository,
            ChatModel chatModel,
            MemoryConfig config) {
        this.chatMessageRepository = chatMessageRepository;
        this.chatModel = chatModel;
        this.config = config;
    }

    @Override
    public MemoryType getMemoryType() {
        return MemoryType.EPISODIC;
    }

    @Override
    public List<MemoryContext> retrieve(String sessionId, String query, int maxTokens) {
        log.debug("Retrieving episodic memory for session '{}', maxTokens: {}", sessionId, maxTokens);

        // Check if summarization is needed
        checkAndSummarize(sessionId);

        List<ConversationSummary> summaries = sessionSummaries.getOrDefault(sessionId, Collections.emptyList());

        if (summaries.isEmpty()) {
            return Collections.emptyList();
        }

        List<MemoryContext> contexts = new ArrayList<>();
        int tokenCount = 0;

        // Return summaries from most recent to oldest
        List<ConversationSummary> sortedSummaries = new ArrayList<>(summaries);
        sortedSummaries.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));

        for (ConversationSummary summary : sortedSummaries) {
            MemoryContext ctx = summary.toMemoryContext();

            if (tokenCount + ctx.getEstimatedTokens() > maxTokens) {
                break;
            }

            contexts.add(ctx);
            tokenCount += ctx.getEstimatedTokens();
        }

        log.debug("Retrieved {} episodic memories ({} tokens) for session '{}'",
            contexts.size(), tokenCount, sessionId);

        return contexts;
    }

    @Override
    public void store(String sessionId, MemoryContext context) {
        // Episodic memory is generated through summarization, not direct storage
        log.debug("Direct store not supported for episodic memory");
    }

    @Override
    public void clear(String sessionId) {
        sessionSummaries.remove(sessionId);
        lastSummarizedIndex.remove(sessionId);
        log.debug("Cleared episodic memory for session '{}'", sessionId);
    }

    @Override
    public int getTokenUsage(String sessionId) {
        List<ConversationSummary> summaries = sessionSummaries.getOrDefault(sessionId, Collections.emptyList());
        return summaries.stream()
            .mapToInt(s -> estimateTokens(s.getSummary()))
            .sum();
    }

    @Override
    public boolean hasContent(String sessionId) {
        return sessionSummaries.containsKey(sessionId) &&
            !sessionSummaries.get(sessionId).isEmpty();
    }

    /**
     * Checks if summarization is needed and performs it if necessary.
     */
    public void checkAndSummarize(String sessionId) {
        if (!config.isSummarizationEnabled()) {
            return;
        }

        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        int lastIndex = lastSummarizedIndex.getOrDefault(sessionId, -1);

        // Check if we have enough new messages to summarize
        int newMessageCount = messages.size() - lastIndex - 1;
        int windowSize = config.getWorkingMemoryWindowSize();

        // Only summarize if we have messages beyond the working window + threshold
        if (newMessageCount < windowSize + config.getSummarizationThreshold()) {
            return;
        }

        // Get messages to summarize (everything before the working window)
        int endIndex = messages.size() - windowSize;
        int startIndex = lastIndex + 1;

        if (startIndex >= endIndex) {
            return;
        }

        log.info("Summarizing messages {} to {} for session '{}'", startIndex, endIndex - 1, sessionId);

        List<ChatMessage> toSummarize = messages.subList(startIndex, endIndex);
        summarizeMessages(sessionId, toSummarize, startIndex, endIndex - 1);

        lastSummarizedIndex.put(sessionId, endIndex - 1);
    }

    /**
     * Summarizes a segment of conversation messages.
     */
    private void summarizeMessages(String sessionId, List<ChatMessage> messages, int startIndex, int endIndex) {
        if (messages.isEmpty()) {
            return;
        }

        // Format messages for summarization
        StringBuilder conversationText = new StringBuilder();
        for (ChatMessage msg : messages) {
            String role = msg.getMessageType().equals("USER") ? "User" : "Assistant";
            conversationText.append(role).append(": ").append(msg.getContent()).append("\n\n");
        }

        try {
            // Generate summary using LLM
            String prompt = String.format(SUMMARIZATION_PROMPT, conversationText.toString());
            String response = chatModel.call(new Prompt(prompt)).getResult().getOutput().getText();

            // Parse the response
            ConversationSummary summary = parseSummaryResponse(
                sessionId, response, messages.size(), startIndex, endIndex);

            if (summary != null) {
                sessionSummaries.computeIfAbsent(sessionId, k -> new ArrayList<>()).add(summary);
                log.info("Created summary for session '{}': {} messages summarized",
                    sessionId, messages.size());
            }
        } catch (Exception e) {
            log.error("Failed to generate summary for session '{}': {}", sessionId, e.getMessage());
            // Create a simple fallback summary
            createFallbackSummary(sessionId, messages, startIndex, endIndex);
        }
    }

    /**
     * Parses the LLM response to extract summary components.
     */
    private ConversationSummary parseSummaryResponse(
            String sessionId, String response, int messageCount, int startIndex, int endIndex) {

        String summary = extractSection(response, "SUMMARY:");
        String topicsStr = extractSection(response, "KEY_TOPICS:");
        String docsStr = extractSection(response, "DOCUMENTS:");

        if (summary.isEmpty()) {
            // Fallback: use the whole response as summary
            summary = response.length() > 1000 ? response.substring(0, 1000) : response;
        }

        List<String> topics = parseCommaSeparated(topicsStr);
        List<String> documents = parseCommaSeparated(docsStr);

        if (documents.size() == 1 && documents.get(0).equalsIgnoreCase("none")) {
            documents = Collections.emptyList();
        }

        return new ConversationSummary(
            UUID.randomUUID().toString(),
            sessionId,
            summary,
            topics,
            documents,
            messageCount,
            startIndex,
            endIndex
        );
    }

    /**
     * Creates a simple fallback summary when LLM summarization fails.
     */
    private void createFallbackSummary(String sessionId, List<ChatMessage> messages, int startIndex, int endIndex) {
        StringBuilder summary = new StringBuilder();
        summary.append("Conversation segment with ").append(messages.size()).append(" messages. ");

        // Extract key words from user messages
        Set<String> keywords = new HashSet<>();
        for (ChatMessage msg : messages) {
            if (msg.getMessageType().equals("USER")) {
                // Simple keyword extraction
                String[] words = msg.getContent().toLowerCase().split("\\W+");
                for (String word : words) {
                    if (word.length() > 4 && !isStopWord(word)) {
                        keywords.add(word);
                        if (keywords.size() >= 10) break;
                    }
                }
            }
        }

        if (!keywords.isEmpty()) {
            summary.append("Topics discussed: ").append(String.join(", ", keywords));
        }

        ConversationSummary fallbackSummary = new ConversationSummary(
            UUID.randomUUID().toString(),
            sessionId,
            summary.toString(),
            new ArrayList<>(keywords),
            Collections.emptyList(),
            messages.size(),
            startIndex,
            endIndex
        );

        sessionSummaries.computeIfAbsent(sessionId, k -> new ArrayList<>()).add(fallbackSummary);
    }

    private String extractSection(String text, String marker) {
        int start = text.indexOf(marker);
        if (start == -1) return "";

        start += marker.length();
        int end = text.indexOf("\n", start);
        if (end == -1) end = text.length();

        return text.substring(start, end).trim();
    }

    private List<String> parseCommaSeparated(String text) {
        if (text == null || text.isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(text.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toList());
    }

    private boolean isStopWord(String word) {
        Set<String> stopWords = Set.of(
            "the", "and", "for", "are", "but", "not", "you", "all",
            "can", "has", "her", "was", "one", "our", "out", "what",
            "with", "have", "this", "from", "they", "will", "would",
            "there", "their", "about", "which", "could", "other"
        );
        return stopWords.contains(word.toLowerCase());
    }

    private int estimateTokens(String text) {
        return text != null ? text.length() / 4 : 0;
    }

    /**
     * Gets all summaries for a session.
     */
    public List<ConversationSummary> getSummaries(String sessionId) {
        return new ArrayList<>(sessionSummaries.getOrDefault(sessionId, Collections.emptyList()));
    }

    /**
     * Manually triggers summarization for a session.
     */
    public void forceSummarize(String sessionId) {
        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        int lastIndex = lastSummarizedIndex.getOrDefault(sessionId, -1);
        int windowSize = config.getWorkingMemoryWindowSize();

        int endIndex = messages.size() - windowSize;
        int startIndex = lastIndex + 1;

        if (startIndex < endIndex) {
            List<ChatMessage> toSummarize = messages.subList(startIndex, endIndex);
            summarizeMessages(sessionId, toSummarize, startIndex, endIndex - 1);
            lastSummarizedIndex.put(sessionId, endIndex - 1);
        }
    }
}
