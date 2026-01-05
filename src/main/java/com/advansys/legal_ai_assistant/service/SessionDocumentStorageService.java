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
import java.util.stream.Stream;

/**
 * Storage service for session-scoped documents.
 * Files are organized in subdirectories by session ID for easy cleanup.
 */
@Service
public class SessionDocumentStorageService {

    private static final Logger log = LoggerFactory.getLogger(SessionDocumentStorageService.class);

    private final Path storageLocation;

    public SessionDocumentStorageService(
            @Value("${legal.session-documents.storage-path:./uploads/session-documents}") String storagePath) {
        this.storageLocation = Paths.get(storagePath).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(storageLocation);
            log.info("Session document storage initialized at: {}", storageLocation);
        } catch (IOException e) {
            throw new RuntimeException("Could not create session document storage directory", e);
        }
    }

    /**
     * Stores a file in a session-specific subdirectory.
     *
     * @param sessionId The session ID
     * @param file The file to store
     * @return The stored file name (UUID prefixed)
     */
    public String storeFile(String sessionId, MultipartFile file) throws IOException {
        Path sessionPath = getSessionPath(sessionId);
        Files.createDirectories(sessionPath);

        String originalFileName = StringUtils.cleanPath(file.getOriginalFilename());
        String fileName = UUID.randomUUID() + "_" + originalFileName;

        Path targetLocation = sessionPath.resolve(fileName);
        Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);

        log.info("Stored session file: {} as {} for session '{}'", originalFileName, fileName, sessionId);
        return fileName;
    }

    /**
     * Loads a file as a Resource.
     */
    public Resource loadFile(String sessionId, String fileName) {
        try {
            Path filePath = getSessionPath(sessionId).resolve(fileName).normalize();
            Resource resource = new UrlResource(filePath.toUri());

            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new RuntimeException("Session file not found: " + fileName);
            }
        } catch (MalformedURLException e) {
            throw new RuntimeException("Session file not found: " + fileName, e);
        }
    }

    /**
     * Deletes a specific file from a session.
     */
    public void deleteFile(String sessionId, String fileName) throws IOException {
        Path filePath = getSessionPath(sessionId).resolve(fileName).normalize();
        Files.deleteIfExists(filePath);
        log.debug("Deleted session file: {} from session '{}'", fileName, sessionId);
    }

    /**
     * Deletes all files for a session and removes the session directory.
     */
    public void deleteSessionFiles(String sessionId) throws IOException {
        Path sessionPath = getSessionPath(sessionId);
        if (Files.exists(sessionPath)) {
            try (Stream<Path> files = Files.walk(sessionPath)) {
                files.sorted((a, b) -> -a.compareTo(b)) // Delete files before directories
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException e) {
                            log.warn("Failed to delete: {}", path, e);
                        }
                    });
            }
            log.info("Deleted all files for session '{}'", sessionId);
        }
    }

    /**
     * Gets the file path for a session file.
     */
    public Path getFilePath(String sessionId, String fileName) {
        return getSessionPath(sessionId).resolve(fileName).normalize();
    }

    /**
     * Gets the session-specific storage path.
     */
    public Path getSessionPath(String sessionId) {
        return storageLocation.resolve(sessionId).normalize();
    }

    /**
     * Checks if a session has any stored files.
     */
    public boolean hasFiles(String sessionId) {
        Path sessionPath = getSessionPath(sessionId);
        if (!Files.exists(sessionPath)) {
            return false;
        }
        try (Stream<Path> files = Files.list(sessionPath)) {
            return files.findAny().isPresent();
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Gets the total size of files for a session.
     */
    public long getSessionFilesSize(String sessionId) throws IOException {
        Path sessionPath = getSessionPath(sessionId);
        if (!Files.exists(sessionPath)) {
            return 0;
        }
        try (Stream<Path> files = Files.walk(sessionPath)) {
            return files.filter(Files::isRegularFile)
                .mapToLong(path -> {
                    try {
                        return Files.size(path);
                    } catch (IOException e) {
                        return 0;
                    }
                })
                .sum();
        }
    }

    /**
     * Gets the base storage location.
     */
    public Path getStorageLocation() {
        return storageLocation;
    }
}
