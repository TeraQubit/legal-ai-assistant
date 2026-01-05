package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ChunkingService {

    private static final Logger log = LoggerFactory.getLogger(ChunkingService.class);

    private final int chunkSize;
    private final int chunkOverlap;
    private final int minChunkSize;

    public ChunkingService(
            @Value("${rag.chunking.size:1000}") int chunkSize,
            @Value("${rag.chunking.overlap:200}") int chunkOverlap,
            @Value("${rag.chunking.min-size:100}") int minChunkSize) {
        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
        this.minChunkSize = minChunkSize;
    }

    public List<Document> chunkDocuments(List<Document> documents, Map<String, Object> metadata) {
        TokenTextSplitter splitter = new TokenTextSplitter(
            chunkSize,
            minChunkSize,
            chunkOverlap,
            10000,
            true
        );

        List<Document> allChunks = new ArrayList<>();

        for (Document doc : documents) {
            List<Document> chunks = splitter.split(doc);

            for (int i = 0; i < chunks.size(); i++) {
                Document chunk = chunks.get(i);
                Map<String, Object> chunkMetadata = new HashMap<>(metadata);
                chunkMetadata.put("chunk_index", i);
                chunkMetadata.put("total_chunks", chunks.size());
                chunkMetadata.putAll(chunk.getMetadata());

                allChunks.add(new Document(chunk.getText(), chunkMetadata));
            }
        }

        log.info("Created {} chunks from {} documents (chunkSize={}, overlap={})",
            allChunks.size(), documents.size(), chunkSize, chunkOverlap);
        return allChunks;
    }
}
