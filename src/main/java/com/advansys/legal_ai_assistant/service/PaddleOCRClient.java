package com.advansys.legal_ai_assistant.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * HTTP client for PaddleOCR Docker container REST API.
 * Provides OCR capabilities for PDF and image files.
 */
@Service
public class PaddleOCRClient {

    private static final Logger log = LoggerFactory.getLogger(PaddleOCRClient.class);

    private final String paddleOcrUrl;
    private final int timeout;
    private final boolean enabled;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public PaddleOCRClient(
            @Value("${paddleocr.url:http://localhost:8866}") String paddleOcrUrl,
            @Value("${paddleocr.timeout:60000}") int timeout,
            @Value("${paddleocr.enabled:true}") boolean enabled) {
        this.paddleOcrUrl = paddleOcrUrl;
        this.timeout = timeout;
        this.enabled = enabled;
        this.restTemplate = createRestTemplate(timeout);
        this.objectMapper = new ObjectMapper();
    }

    private RestTemplate createRestTemplate(int timeout) {
        RestTemplate template = new RestTemplate();
        // Configure timeouts using SimpleClientHttpRequestFactory
        org.springframework.http.client.SimpleClientHttpRequestFactory factory =
            new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeout));
        factory.setReadTimeout(Duration.ofMillis(timeout));
        template.setRequestFactory(factory);
        return template;
    }

    /**
     * Performs OCR on the given resource (PDF or image file).
     *
     * @param resource The file resource to process
     * @param contentType The MIME type of the file
     * @return OCRResult containing extracted text or error information
     */
    public OCRResult performOCR(Resource resource, String contentType) {
        log.info("========== PADDLEOCR REQUEST STARTED ==========");
        log.info("File: {}", resource.getFilename());
        log.info("Content type: {}", contentType);
        log.info("OCR service URL: {}", paddleOcrUrl);
        log.info("Timeout: {}ms", timeout);

        if (!enabled) {
            log.warn("PaddleOCR is disabled in configuration");
            log.info("========== PADDLEOCR REQUEST SKIPPED (DISABLED) ==========");
            return new OCRResult(false, null, 0, 0.0, "PaddleOCR is disabled");
        }

        try {
            log.info("Preparing multipart request for PaddleOCR...");

            // Prepare multipart request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", resource);

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

            // Send request
            log.info("Sending POST request to: {}/ocr", paddleOcrUrl);
            long startTime = System.currentTimeMillis();

            ResponseEntity<String> response = restTemplate.postForEntity(
                paddleOcrUrl + "/ocr",
                requestEntity,
                String.class
            );

            long duration = System.currentTimeMillis() - startTime;
            log.info("Received response from PaddleOCR in {}ms", duration);
            log.info("Response status code: {}", response.getStatusCode());
            log.debug("Response body length: {} characters",
                response.getBody() != null ? response.getBody().length() : 0);

            // Parse response
            OCRResult result = parseOCRResponse(response);

            if (result.success()) {
                log.info("========== PADDLEOCR REQUEST SUCCESSFUL ==========");
            } else {
                log.warn("========== PADDLEOCR REQUEST FAILED ==========");
                log.warn("Error: {}", result.error());
            }

            return result;

        } catch (RestClientException e) {
            log.error("Failed to connect to PaddleOCR service at {}: {} - {}",
                paddleOcrUrl, e.getClass().getSimpleName(), e.getMessage());
            log.info("========== PADDLEOCR REQUEST FAILED (CONNECTION) ==========");
            return new OCRResult(false, null, 0, 0.0, "Failed to connect to OCR service: " + e.getMessage());
        } catch (Exception e) {
            log.error("Error during OCR processing: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            log.error("Stack trace:", e);
            log.info("========== PADDLEOCR REQUEST FAILED (ERROR) ==========");
            return new OCRResult(false, null, 0, 0.0, "OCR processing error: " + e.getMessage());
        }
    }

    private OCRResult parseOCRResponse(ResponseEntity<String> response) {
        log.debug("Parsing OCR response...");
        try {
            JsonNode json = objectMapper.readTree(response.getBody());
            log.debug("JSON response parsed successfully");

            boolean success = json.has("success") && json.get("success").asBoolean();
            log.debug("Response success field: {}", success);

            if (!success || response.getStatusCode().isError()) {
                String error = json.has("error") ? json.get("error").asText() : "Unknown error";
                log.warn("OCR response indicates failure: {}", error);
                return new OCRResult(false, null, 0, 0.0, error);
            }

            String text = json.has("text") ? json.get("text").asText() : "";
            int pages = json.has("pages") ? json.get("pages").asInt() : 1;
            double confidence = json.has("confidence") ? json.get("confidence").asDouble() : 0.0;

            log.info("OCR parsing completed:");
            log.info("  - Pages processed: {}", pages);
            log.info("  - Characters extracted: {}", text.length());
            log.info("  - Confidence score: {}", confidence);

            // Log the OCR extracted text
            if (text.length() > 0) {
                log.info("========== OCR EXTRACTED TEXT PREVIEW (START) ==========");
                if (text.length() <= 2000) {
                    log.info("OCR full text:\n{}", text);
                } else {
                    log.info("OCR text (first 1000 chars):\n{}", text.substring(0, 1000));
                    log.info("... [OCR text truncated, {} total chars] ...", text.length());
                }
                log.info("========== OCR EXTRACTED TEXT PREVIEW (END) ==========");
            } else {
                log.warn("OCR returned empty text");
            }

            return new OCRResult(true, text, pages, confidence, null);

        } catch (Exception e) {
            log.error("Failed to parse OCR response: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            log.debug("Raw response body: {}", response.getBody());
            return new OCRResult(false, null, 0, 0.0, "Failed to parse OCR response: " + e.getMessage());
        }
    }

    /**
     * Checks if the PaddleOCR service is available.
     *
     * @return true if the service is healthy and responding
     */
    public boolean isAvailable() {
        log.debug("Checking PaddleOCR service availability...");

        if (!enabled) {
            log.debug("PaddleOCR is disabled, returning unavailable");
            return false;
        }

        try {
            log.debug("Sending health check request to: {}/health", paddleOcrUrl);
            long startTime = System.currentTimeMillis();

            ResponseEntity<String> response = restTemplate.getForEntity(
                paddleOcrUrl + "/health",
                String.class
            );

            long duration = System.currentTimeMillis() - startTime;
            boolean isHealthy = response.getStatusCode().is2xxSuccessful();

            log.info("PaddleOCR health check completed in {}ms: status={}, healthy={}",
                duration, response.getStatusCode(), isHealthy);

            return isHealthy;
        } catch (Exception e) {
            log.warn("PaddleOCR health check failed: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            return false;
        }
    }

    /**
     * Returns whether PaddleOCR is enabled in configuration.
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Returns the configured PaddleOCR URL.
     */
    public String getPaddleOcrUrl() {
        return paddleOcrUrl;
    }

    /**
     * Result of an OCR operation.
     */
    public record OCRResult(
        boolean success,
        String text,
        int pages,
        double confidence,
        String error
    ) {
        public boolean hasText() {
            return text != null && !text.isBlank();
        }

        public int getTextLength() {
            return text != null ? text.length() : 0;
        }
    }
}
