package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class RAGRetrievalService {

    private static final Logger log = LoggerFactory.getLogger(RAGRetrievalService.class);

    private final EmbeddingService embeddingService;
    private final int topK;
    private final double similarityThreshold;

    public RAGRetrievalService(
            EmbeddingService embeddingService,
            @Value("${rag.retrieval.top-k:5}") int topK,
            @Value("${rag.retrieval.similarity-threshold:0.7}") double similarityThreshold) {
        this.embeddingService = embeddingService;
        this.topK = topK;
        this.similarityThreshold = similarityThreshold;
    }

    public String retrieveContext(String query) {
        List<Document> relevantDocs = embeddingService.searchSimilar(
            query, topK, similarityThreshold);

        if (relevantDocs.isEmpty()) {
            log.debug("No relevant documents found for query");
            return null;
        }

        StringBuilder context = new StringBuilder();
        context.append("=== RELEVANT LEGAL DOCUMENTS ===\n\n");

        for (int i = 0; i < relevantDocs.size(); i++) {
            Document doc = relevantDocs.get(i);
            Map<String, Object> metadata = doc.getMetadata();

            context.append(String.format("--- Source %d: %s ---\n",
                i + 1,
                metadata.getOrDefault("title", "Unknown")));
            context.append(String.format("Document Type: %s\n",
                metadata.getOrDefault("document_type", "Unknown")));
            context.append(String.format("Content:\n%s\n\n", doc.getText()));
        }

        context.append("=== END OF RELEVANT DOCUMENTS ===\n");

        log.info("Retrieved {} relevant document chunks for query", relevantDocs.size());
        return context.toString();
    }

    public List<Document> retrieveDocuments(String query) {
        return embeddingService.searchSimilar(query, topK, similarityThreshold);
    }
}
