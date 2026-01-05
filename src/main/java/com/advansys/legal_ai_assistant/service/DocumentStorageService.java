package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class DocumentStorageService {

    private static final Logger log = LoggerFactory.getLogger(DocumentStorageService.class);

    private final Path storageLocation;

    public DocumentStorageService(
            @Value("${legal.documents.storage-path:./uploads/legal-documents}") String storagePath) {
        this.storageLocation = Paths.get(storagePath).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(storageLocation);
            log.info("Document storage initialized at: {}", storageLocation);
        } catch (IOException e) {
            throw new RuntimeException("Could not create document storage directory", e);
        }
    }

    public String storeFile(MultipartFile file) throws IOException {
        String originalFileName = StringUtils.cleanPath(file.getOriginalFilename());
        String fileName = UUID.randomUUID() + "_" + originalFileName;

        Path targetLocation = storageLocation.resolve(fileName);
        Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);

        log.info("Stored file: {} as {}", originalFileName, fileName);
        return fileName;
    }

    public Resource loadFileAsResource(String fileName) {
        try {
            Path filePath = storageLocation.resolve(fileName).normalize();
            Resource resource = new UrlResource(filePath.toUri());

            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new RuntimeException("File not found: " + fileName);
            }
        } catch (MalformedURLException e) {
            throw new RuntimeException("File not found: " + fileName, e);
        }
    }

    public void deleteFile(String fileName) throws IOException {
        Path filePath = storageLocation.resolve(fileName).normalize();
        Files.deleteIfExists(filePath);
        log.info("Deleted file: {}", fileName);
    }

    public Path getFilePath(String fileName) {
        return storageLocation.resolve(fileName).normalize();
    }
}
