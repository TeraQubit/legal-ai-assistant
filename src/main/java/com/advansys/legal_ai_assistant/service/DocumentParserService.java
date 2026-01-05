package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DocumentParserService {

    private static final Logger log = LoggerFactory.getLogger(DocumentParserService.class);

    private static final Set<String> SUPPORTED_TYPES = Set.of(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "text/plain"
    );

    public boolean isSupported(String contentType) {
        return SUPPORTED_TYPES.contains(contentType);
    }

    public List<Document> parseDocument(Resource resource) {
        log.info("Parsing document: {}", resource.getFilename());

        TikaDocumentReader reader = new TikaDocumentReader(resource);
        List<Document> documents = reader.get();

        log.info("Extracted {} document segments from {}", documents.size(), resource.getFilename());
        return documents;
    }

    public String extractText(Resource resource) {
        List<Document> documents = parseDocument(resource);
        return documents.stream()
            .map(Document::getText)
            .collect(Collectors.joining("\n\n"));
    }
}
