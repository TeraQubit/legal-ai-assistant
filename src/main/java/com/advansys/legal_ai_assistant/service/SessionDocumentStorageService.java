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
        log.info("========== STORING FILE TO DISK ==========");
        log.info("Session ID: {}", sessionId);
        log.info("Original file name: {}", file.getOriginalFilename());
        log.info("Content type: {}", file.getContentType());
        log.info("File size: {} bytes ({} KB)", file.getSize(), file.getSize() / 1024);

        Path sessionPath = getSessionPath(sessionId);
        log.debug("Session storage path: {}", sessionPath);

        Files.createDirectories(sessionPath);
        log.debug("Session directory created/verified");

        String originalFileName = StringUtils.cleanPath(file.getOriginalFilename());
        String fileName = UUID.randomUUID() + "_" + originalFileName;
        log.debug("Generated unique file name: {}", fileName);

        Path targetLocation = sessionPath.resolve(fileName);
        log.debug("Target file path: {}", targetLocation);

        long startTime = System.currentTimeMillis();
        Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
        long duration = System.currentTimeMillis() - startTime;

        log.info("File stored successfully:");
        log.info("  - Original name: {}", originalFileName);
        log.info("  - Stored name: {}", fileName);
        log.info("  - Session: {}", sessionId);
        log.info("  - Path: {}", targetLocation);
        log.info("  - Write time: {}ms", duration);
        log.info("==========================================");

        return fileName;
    }

    /**
     * Loads a file as a Resource.
     */
    public Resource loadFile(String sessionId, String fileName) {
        log.debug("Loading file from storage: session='{}', file='{}'", sessionId, fileName);
        try {
            Path filePath = getSessionPath(sessionId).resolve(fileName).normalize();
            log.debug("Resolved file path: {}", filePath);

            Resource resource = new UrlResource(filePath.toUri());

            if (resource.exists() && resource.isReadable()) {
                log.debug("File loaded successfully: {} (exists={}, readable={})",
                    fileName, resource.exists(), resource.isReadable());
                return resource;
            } else {
                log.error("Session file not found or not readable: {} (exists={}, readable={})",
                    fileName, resource.exists(), resource.isReadable());
                throw new RuntimeException("Session file not found: " + fileName);
            }
        } catch (MalformedURLException e) {
            log.error("Malformed URL for session file: {} - {}", fileName, e.getMessage());
            throw new RuntimeException("Session file not found: " + fileName, e);
        }
    }

    /**
     * Deletes a specific file from a session.
     */
    public void deleteFile(String sessionId, String fileName) throws IOException {
        log.info("Deleting file from storage: session='{}', file='{}'", sessionId, fileName);
        Path filePath = getSessionPath(sessionId).resolve(fileName).normalize();
        log.debug("File path to delete: {}", filePath);

        boolean existed = Files.exists(filePath);
        Files.deleteIfExists(filePath);

        if (existed) {
            log.info("File deleted successfully: {}", fileName);
        } else {
            log.debug("File did not exist (already deleted): {}", fileName);
        }
    }

    /**
     * Deletes all files for a session and removes the session directory.
     */
    public void deleteSessionFiles(String sessionId) throws IOException {
        log.info("========== DELETING SESSION FILES ==========");
        log.info("Session ID: {}", sessionId);

        Path sessionPath = getSessionPath(sessionId);
        log.debug("Session path: {}", sessionPath);

        if (Files.exists(sessionPath)) {
            int[] fileCount = {0};
            int[] dirCount = {0};

            try (Stream<Path> files = Files.walk(sessionPath)) {
                files.sorted((a, b) -> -a.compareTo(b)) // Delete files before directories
                    .forEach(path -> {
                        try {
                            boolean isDir = Files.isDirectory(path);
                            Files.deleteIfExists(path);
                            if (isDir) {
                                dirCount[0]++;
                            } else {
                                fileCount[0]++;
                            }
                            log.debug("Deleted: {} ({})", path, isDir ? "directory" : "file");
                        } catch (IOException e) {
                            log.warn("Failed to delete: {} - {}", path, e.getMessage());
                        }
                    });
            }
            log.info("Session files deleted: {} files, {} directories", fileCount[0], dirCount[0]);
        } else {
            log.debug("Session path does not exist, nothing to delete");
        }
        log.info("=============================================");
    }

    /**
     * Gets the file path for a session file.
     */
    public Path getFilePath(String sessionId, String fileName) {
        Path path = getSessionPath(sessionId).resolve(fileName).normalize();
        log.debug("Resolved file path for session='{}', file='{}': {}", sessionId, fileName, path);
        return path;
    }

    /**
     * Gets the session-specific storage path.
     */
    public Path getSessionPath(String sessionId) {
        Path path = storageLocation.resolve(sessionId).normalize();
        log.trace("Session path for '{}': {}", sessionId, path);
        return path;
    }

    /**
     * Checks if a session has any stored files.
     */
    public boolean hasFiles(String sessionId) {
        log.debug("Checking if session '{}' has stored files", sessionId);
        Path sessionPath = getSessionPath(sessionId);

        if (!Files.exists(sessionPath)) {
            log.debug("Session path does not exist: {}", sessionPath);
            return false;
        }

        try (Stream<Path> files = Files.list(sessionPath)) {
            boolean hasFiles = files.findAny().isPresent();
            log.debug("Session '{}' has files: {}", sessionId, hasFiles);
            return hasFiles;
        } catch (IOException e) {
            log.warn("Error checking for files in session '{}': {}", sessionId, e.getMessage());
            return false;
        }
    }

    /**
     * Gets the total size of files for a session.
     */
    public long getSessionFilesSize(String sessionId) throws IOException {
        log.debug("Calculating total file size for session '{}'", sessionId);
        Path sessionPath = getSessionPath(sessionId);

        if (!Files.exists(sessionPath)) {
            log.debug("Session path does not exist, returning 0 bytes");
            return 0;
        }

        try (Stream<Path> files = Files.walk(sessionPath)) {
            long totalSize = files.filter(Files::isRegularFile)
                .mapToLong(path -> {
                    try {
                        return Files.size(path);
                    } catch (IOException e) {
                        log.warn("Error getting size for file {}: {}", path, e.getMessage());
                        return 0;
                    }
                })
                .sum();
            log.info("Total file size for session '{}': {} bytes ({} KB)",
                sessionId, totalSize, totalSize / 1024);
            return totalSize;
        }
    }

    /**
     * Gets the base storage location.
     */
    public Path getStorageLocation() {
        log.trace("Storage location: {}", storageLocation);
        return storageLocation;
    }

    /**
     * Saves markdown content to a file in the session directory.
     *
     * @param sessionId The session ID
     * @param originalFileName The original PDF file name
     * @param markdownContent The markdown content to save
     * @return The saved markdown file name
     */
    public String saveMarkdownFile(String sessionId, String originalFileName, String markdownContent) throws IOException {
        log.info("========== SAVING MARKDOWN FILE ==========");
        log.info("Session ID: {}", sessionId);
        log.info("Original file name: {}", originalFileName);
        log.info("Markdown content length: {} characters", markdownContent.length());

        Path sessionPath = getSessionPath(sessionId);
        Files.createDirectories(sessionPath);

        // Generate markdown file name from original file name
        String baseName = originalFileName;
        int dotIndex = originalFileName.lastIndexOf('.');
        if (dotIndex > 0) {
            baseName = originalFileName.substring(0, dotIndex);
        }
        String markdownFileName = UUID.randomUUID() + "_" + baseName + ".md";

        Path markdownPath = sessionPath.resolve(markdownFileName);
        log.debug("Markdown file path: {}", markdownPath);

        long startTime = System.currentTimeMillis();
        Files.writeString(markdownPath, markdownContent);
        long duration = System.currentTimeMillis() - startTime;

        log.info("Markdown file saved successfully:");
        log.info("  - File name: {}", markdownFileName);
        log.info("  - Path: {}", markdownPath);
        log.info("  - Size: {} bytes", markdownContent.length());
        log.info("  - Write time: {}ms", duration);
        log.info("==========================================");

        return markdownFileName;
    }

    /**
     * Loads markdown content from a file.
     *
     * @param sessionId The session ID
     * @param markdownFileName The markdown file name
     * @return The markdown content
     */
    public String loadMarkdownFile(String sessionId, String markdownFileName) throws IOException {
        Path markdownPath = getSessionPath(sessionId).resolve(markdownFileName).normalize();
        log.debug("Loading markdown file: {}", markdownPath);

        if (!Files.exists(markdownPath)) {
            log.error("Markdown file not found: {}", markdownPath);
            throw new IOException("Markdown file not found: " + markdownFileName);
        }

        return Files.readString(markdownPath);
    }
}
