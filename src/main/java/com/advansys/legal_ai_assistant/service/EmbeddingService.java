package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    private final VectorStore vectorStore;

    public EmbeddingService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public void storeDocuments(List<Document> documents) {
        log.info("Storing {} documents in vector store", documents.size());
        vectorStore.add(documents);
        log.info("Successfully stored {} documents", documents.size());
    }

    public List<Document> searchSimilar(String query, int topK, double similarityThreshold) {
        log.debug("Searching for similar documents: query='{}', topK={}",
            truncate(query, 50), topK);

        SearchRequest searchRequest = SearchRequest.builder()
            .query(query)
            .topK(topK)
            .similarityThreshold(similarityThreshold)
            .build();

        List<Document> results = vectorStore.similaritySearch(searchRequest);

        log.debug("Found {} similar documents", results.size());
        return results;
    }

    public void deleteByDocumentId(String documentId) {
        log.info("Deleting vectors for document: {}", documentId);

        FilterExpressionBuilder builder = new FilterExpressionBuilder();
        vectorStore.delete(builder.eq("document_id", documentId).build());
    }

    private String truncate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
